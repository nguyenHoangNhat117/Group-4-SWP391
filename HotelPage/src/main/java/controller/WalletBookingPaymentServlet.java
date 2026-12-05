package controller;

import com.fasterxml.jackson.databind.JsonNode;
import dao.BookingDAO;
import dao.WalletBookingPaymentDAO;
import dao.WalletBookingPaymentDAO.Checkout;
import dao.WalletTopUpDAO;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.sql.SQLException;
import java.time.Instant;
import model.Booking;
import model.Customer;
import model.User;
import model.WalletTopUp;
import util.*;

@WebServlet("/wallet/booking-payment")
public class WalletBookingPaymentServlet extends HttpServlet {
    private final WalletBookingPaymentDAO payments = new WalletBookingPaymentDAO();
    private final WalletTopUpDAO topUps = new WalletTopUpDAO();
    private final WalletTopUpService service = new WalletTopUpService();

    private PayOSCheckoutStore store() {
        String base = System.getProperty("catalina.base", System.getProperty("user.home"));
        return new PayOSCheckoutStore(Path.of(base, "luxe-payos-checkouts",
                "app" + getServletContext().getContextPath().replace('/', '_')));
    }

    private Customer customer(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        HttpSession session = req.getSession(false);
        User user = session == null ? null : (User) session.getAttribute("loggedUser");
        Customer customer = session == null ? null : (Customer) session.getAttribute("customer");
        if (user == null) { resp.sendRedirect(req.getContextPath() + "/login"); return null; }
        if (!"customer".equalsIgnoreCase(user.getRole()) || customer == null) { resp.sendError(403); return null; }
        return customer;
    }

    private int id(HttpServletRequest req, String name) {
        int id = Integer.parseInt(req.getParameter(name));
        if (id <= 0) throw new IllegalArgumentException("Invalid ID");
        return id;
    }

    private String path(Checkout row) {
        return "/wallet/booking-payment?bookingId=" + row.bookingId + "&paymentId=" + row.paymentId;
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException, ServletException {
        AuthSupport.noStore(resp);
        req.setCharacterEncoding("UTF-8");
        Customer customer = customer(req, resp);
        if (customer == null || !AuthSupport.checkCsrf(req, resp)) return;
        try {
            int bookingId = id(req, "bookingId");
            Booking booking = new BookingDAO().getBookingById(bookingId);
            if (booking == null || !new BookingDAO().isBookingOwnedByCustomer(bookingId, customer.getCustomerID())) {
                resp.sendError(403); return;
            }
            boolean confirmation = req.getDispatcherType() == jakarta.servlet.DispatcherType.FORWARD
                    && "confirm".equals(req.getParameter("action"));
            if (confirmation && !"pending".equals(booking.getStatus())) {
                resp.sendRedirect(req.getContextPath() + "/history?view=bookings"); return;
            }
            Integer percent = booking.getOnlinePaymentPercent();
            if (percent == null && req.getParameter("payment-percent") != null) percent = Integer.valueOf(req.getParameter("payment-percent"));
            if (percent != null && percent != 50 && percent != 100 && percent != 10 && percent != 20) {
                resp.sendError(400); return;
            }
            if (new dao.PaymentDAO().findPendingPayOSPayment(bookingId, customer.getCustomerID()) != null) {
                resp.sendRedirect(req.getContextPath() + "/payment?bookingId=" + bookingId); return;
            }
            if (!confirmation && req.getParameter("wallet-paid") == null) { resp.sendError(400); return; }
            BigDecimal quoted = confirmation ? BigDecimal.ZERO : new BigDecimal(req.getParameter("wallet-paid"));
            if (quoted.signum() < 0) { resp.sendError(400); return; }
            Checkout row = payments.start(bookingId, customer.getCustomerID(), percent, req.getParameter("discount-code"), quoted);
            if (row.isPaid()) {
                resp.sendRedirect(req.getContextPath() + path(row)); return;
            }
            if (row.isOpen() && row.topUpId != null && OnlinePaymentConfig.payosConfigured()
                    && OnlinePaymentConfig.callbacksConfigured()) {
                WalletTopUp topUp = topUps.findForCustomer(row.topUpId, customer.getCustomerID());
                if (topUp != null && topUp.getCheckoutUrl() == null
                        && AuthRateLimiter.allow("booking-wallet-link:" + row.paymentId, 3, 60_000)) {
                    try {
                        String returnUrl = OnlinePaymentConfig.publicBaseUrl() + path(row);
                        JsonNode data = service.createLink(topUp, returnUrl, returnUrl + "&cancel=true");
                        store().save(topUp.getOrderCode(), data, returnUrl, topUp.getExpiredAt());
                    } catch (InterruptedException ex) { Thread.currentThread().interrupt(); }
                    catch (Exception ex) { log("Booking top-up checkout awaiting verification", ex); }
                }
            }
            resp.sendRedirect(req.getContextPath() + path(row));
        } catch (IllegalArgumentException ex) { resp.sendError(400); }
        catch (SQLException ex) {
            log("Wallet booking payment unavailable", ex);
            resp.sendError(409, "Không thể thanh toán. Vui lòng tải lại booking và kiểm tra trạng thái.");
        }
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException, ServletException {
        AuthSupport.noStore(resp);
        Customer customer = customer(req, resp);
        if (customer == null) return;
        try {
            int bookingId = id(req, "bookingId");
            Integer paymentId = req.getParameter("paymentId") == null ? null : id(req, "paymentId");
            Checkout row = payments.find(bookingId, customer.getCustomerID(), paymentId);
            if (row == null || (paymentId != null && row.paymentId == 0)) { resp.sendError(404); return; }
            if (paymentId == null && row.isOpen() && row.topUpId != null) {
                resp.sendRedirect(req.getContextPath() + path(row)); return;
            }
            WalletTopUp topUp = row.topUpId == null ? null : topUps.findForCustomer(row.topUpId, customer.getCustomerID());
            if (paymentId == null && !row.isOpen()) topUp = null;
            if (topUp != null && !"paid".equals(topUp.getStatus()) && OnlinePaymentConfig.payosConfigured()
                    && AuthRateLimiter.allow("booking-wallet-check:" + row.paymentId, 10, 60_000)) {
                try { service.reconcile(topUp.getOrderCode()); }
                catch (InterruptedException ex) { Thread.currentThread().interrupt(); }
                catch (Exception ex) { log("Booking wallet top-up awaiting verification", ex); }
                row = payments.find(bookingId, customer.getCustomerID(), paymentId);
                topUp = topUps.findForCustomer(row.topUpId, customer.getCustomerID());
            }
            if (topUp != null && "paid".equals(topUp.getStatus())) {
                row = payments.find(bookingId, customer.getCustomerID(), paymentId);
            }
            // Without a payment ID this is a new request to pay the outstanding balance.
            boolean complete = row.paid.compareTo(row.total) >= 0 || (paymentId != null && row.isPaid());
            String state = complete ? "paid" : "cancelled".equals(row.bookingStatus) ? "cancelled"
                    : paymentId != null && !row.isOpen() ? "expired"
                    : topUp != null && "paid".equals(topUp.getStatus()) ? "credited"
                    : topUp != null && "failed".equals(topUp.getStatus()) ? "failed" : "pending";
            if ("qr-status".equals(req.getParameter("view"))) {
                if (complete) req.getSession().setAttribute("onlinePaymentNotice", "payment-success");
                resp.setContentType("text/plain;charset=UTF-8"); resp.getWriter().write(state); return;
            }
            if (complete && paymentId == null) {
                req.getSession().setAttribute("onlinePaymentNotice", "payment-success");
                resp.sendRedirect(req.getContextPath() + "/history?view=bookings&message=payment-success"); return;
            }
            if (complete) req.getSession().setAttribute("onlinePaymentNotice", "payment-success");
            req.setAttribute("checkout", row);
            req.setAttribute("paymentState", state);
            req.setAttribute("topUp", topUp);
            req.setAttribute("checkoutStarted", paymentId != null || (row.isOpen() && topUp != null));
            req.setAttribute("walletCsrf", AuthSupport.token(req.getSession()));
            req.setAttribute("walletDue", row.isOpen() ? row.amount : row.total.subtract(row.paid).max(BigDecimal.ZERO));
            BigDecimal due = row.isOpen() ? row.amount : row.total.subtract(row.paid).max(BigDecimal.ZERO);
            req.setAttribute("walletShortfall", due.subtract(row.balance).max(BigDecimal.ZERO));
            req.setAttribute("canConfirm", ("pending".equals(row.bookingStatus) || "confirmed".equals(row.bookingStatus))
                    && (paymentId == null || ("failed".equals(state) && row.isOpen())
                    || ("credited".equals(state) && row.isOpen())
                    || ("expired".equals(state) && "confirmed".equals(row.bookingStatus))));
            req.setAttribute("walletPageUrl", req.getContextPath() + (row.paymentId == 0 ? "/wallet/booking-payment?bookingId=" + bookingId : path(row)));
            req.setAttribute("paymentConfigured", OnlinePaymentConfig.payosConfigured() && OnlinePaymentConfig.callbacksConfigured());
            if (topUp != null) {
                req.setAttribute("expiresEpochMs", topUp.getExpiredAt().toEpochMilli());
                req.setAttribute("walletAfterPayment", row.balance.add(BigDecimal.valueOf(topUp.getAmount())).subtract(due).max(BigDecimal.ZERO));
                req.setAttribute("walletExpiryText", java.time.format.DateTimeFormatter.ofPattern("HH:mm · dd/MM/yyyy")
                        .withZone(java.time.ZoneId.of("Asia/Ho_Chi_Minh")).format(topUp.getExpiredAt()));
                try {
                    JsonNode saved = store().load(topUp.getOrderCode(), Instant.now());
                    if (saved != null && saved.path("data").path("amount").asLong(-1) == topUp.getAmount()
                            && saved.path("data").path("paymentLinkId").asText().equals(topUp.getPaymentLinkId())) {
                        req.setAttribute("walletQrPayload", saved.path("data").path("qrCode").asText());
                        JsonNode details = saved.path("data");
                        req.setAttribute("walletBankBin", details.path("bin").asText());
                        req.setAttribute("walletAccountNumber", details.path("accountNumber").asText());
                        req.setAttribute("walletAccountName", details.path("accountName").asText());
                        req.setAttribute("walletTransferDescription", details.path("description").asText());
                    }
                } catch (IOException ex) { log("Cannot load wallet QR", ex); }
            }
            synchronized (req.getSession()) {
                req.setAttribute("confirmedOnlineRequestKey", req.getSession().getAttribute("confirmedOnlineRequestKey"));
                req.getSession().removeAttribute("confirmedOnlineRequestKey");
            }
            req.getRequestDispatcher("/WEB-INF/pay/wallet-booking-payment.jsp").forward(req, resp);
        } catch (IllegalArgumentException ex) { resp.sendError(400); }
        catch (SQLException ex) { log("Wallet booking checkout unavailable", ex); resp.sendError(503); }
    }
}
