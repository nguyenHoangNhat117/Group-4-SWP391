package controller;

import dao.WalletDAO;
import dao.WalletTopUpDAO;
import db.DBContext;
import model.User;
import model.WalletTopUp;
import util.AuthSupport;
import util.AuthRateLimiter;
import util.OnlinePaymentConfig;
import util.WalletTopUpService;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

@WebServlet("/wallet/top-up")
public class WalletTopUpServlet extends HttpServlet {
    private final WalletTopUpDAO dao = new WalletTopUpDAO();
    private final WalletTopUpService service = new WalletTopUpService();
    private static final long MIN_AMOUNT = 2000, MAX_AMOUNT = 50_000_000;
    private static final String FORM_KEY = "walletTopUpFormKey";

    private Integer customer(HttpServletRequest req, HttpServletResponse resp) throws SQLException, IOException {
        HttpSession session = req.getSession(false);
        User user = session == null ? null : (User) session.getAttribute("loggedUser");
        if (user == null) { resp.sendRedirect(req.getContextPath() + "/login"); return null; }
        if (!"customer".equalsIgnoreCase(user.getRole())) { resp.sendError(403); return null; }
        try (Connection c = new DBContext().getConnection()) {
            Integer id = new WalletDAO().findCustomerId(c, user.getId());
            if (id == null) resp.sendError(403);
            return id;
        }
    }

    private String browserBaseUrl(HttpServletRequest req) {
        String host = req.getServerName();
        String scheme = req.getScheme();
        if (("localhost".equalsIgnoreCase(host) || "127.0.0.1".equals(host))
                && ("http".equals(scheme) || "https".equals(scheme))) {
            int port = req.getServerPort();
            boolean defaultPort = ("http".equals(scheme) && port == 80)
                    || ("https".equals(scheme) && port == 443);
            return scheme + "://" + host + (defaultPort ? "" : ":" + port)
                    + req.getContextPath();
        }
        return OnlinePaymentConfig.publicBaseUrl();
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        AuthSupport.noStore(resp);
        boolean cancelReturn = "cancel".equals(req.getParameter("walletReturn"))
                || "true".equalsIgnoreCase(req.getParameter("cancel"));
        try {
            Integer customerId = customer(req, resp);
            if (customerId == null) return;
            if (cancelReturn) {
                // Browser parameters are not proof of cancellation. Verify the
                // customer's own order through PayOS before changing its status.
                String id = req.getParameter("topUpId");
                if (id != null) {
                    WalletTopUp topUp = dao.findForCustomer(Integer.parseInt(id), customerId);
                    if (topUp == null) { resp.sendError(404); return; }
                    if (OnlinePaymentConfig.payosConfigured() && "pending".equals(topUp.getStatus())
                            && AuthRateLimiter.allow("wallet-cancel-check:" + customerId, 15, 60_000)) {
                        try { service.reconcile(topUp.getOrderCode()); }
                        catch (InterruptedException ex) { Thread.currentThread().interrupt(); }
                        catch (Exception ex) { log("Wallet cancellation awaiting verification: " + topUp.getOrderCode(), ex); }
                    }
                }
                resp.sendRedirect(req.getContextPath() + "/wallet");
                return;
            }
            boolean configured = OnlinePaymentConfig.payosConfigured() && OnlinePaymentConfig.callbacksConfigured();
            req.setAttribute("paymentConfigured", configured);
            String id = req.getParameter("topUpId");
            if (id == null) {
                String key = UUID.randomUUID().toString();
                req.getSession().setAttribute(FORM_KEY, key);
                req.setAttribute("formKey", key);
                req.setAttribute("csrfToken", AuthSupport.token(req.getSession()));
            } else {
                int topUpId = Integer.parseInt(id);
                WalletTopUp topUp = dao.findForCustomer(topUpId, customerId);
                if (topUp == null) { resp.sendError(404); return; }
                req.setAttribute("csrfToken", AuthSupport.token(req.getSession()));
                if (configured && !"paid".equals(topUp.getStatus())
                        && AuthRateLimiter.allow("wallet-check:" + customerId, 15, 60_000)) {
                    try { service.reconcileForResume(topUp.getOrderCode()); }
                    catch (InterruptedException ex) { Thread.currentThread().interrupt(); }
                    catch (Exception ex) {
                        log("Top-up awaiting verification: " + topUp.getOrderCode(), ex);
                        req.setAttribute("notice", "Chưa xác minh được giao dịch. Vui lòng kiểm tra lại sau; không chuyển tiền lần nữa nếu đã thanh toán.");
                    }
                    topUp = dao.findForCustomer(topUpId, customerId);
                }
                if ("pending".equals(topUp.getStatus())) {
                    if (!topUp.getExpiredAt().isAfter(java.time.Instant.now())) {
                        req.setAttribute("notice", "Đã hết 30 phút. Không thể tiếp tục thanh toán. Hệ thống đang đối soát với PayOS.");
                    } else if (topUp.isLinkUnavailable()) {
                        req.setAttribute("notice", "Liên kết cũ không còn hiệu lực. Hệ thống đang xác minh trạng thái với PayOS.");
                    }
                }
                req.setAttribute("topUp", topUp);
                req.setAttribute("expiresEpochMs", topUp.getExpiredAt().toEpochMilli());
                if ("1".equals(req.getParameter("retryError")) && "pending".equals(topUp.getStatus())
                        && topUp.getExpiredAt().isAfter(java.time.Instant.now())) {
                    req.setAttribute("notice", "Chưa xác minh được QR. Vui lòng thử lại sau; nếu đã chuyển tiền, không thanh toán thêm.");
                }
                req.setAttribute("canPay", configured && topUp.isPayable());
                req.setAttribute("expiresText", DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss")
                        .withZone(ZoneId.of("Asia/Ho_Chi_Minh")).format(topUp.getExpiredAt()));
            }
            req.getRequestDispatcher("/WEB-INF/wallet/top-up.jsp").forward(req, resp);
        } catch (NumberFormatException ex) { resp.sendError(400, "Invalid top-up ID"); }
        catch (SQLException ex) { log("Wallet top-up unavailable", ex); resp.sendError(503); }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        AuthSupport.noStore(resp);
        req.setCharacterEncoding("UTF-8");
        try {
            Integer customerId = customer(req, resp);
            if (customerId == null || !AuthSupport.checkCsrf(req, resp)) return;
            if (!OnlinePaymentConfig.payosConfigured() || !OnlinePaymentConfig.callbacksConfigured()) {
                resp.sendError(503, "PayOS configuration is missing"); return;
            }
            if ("resume".equals(req.getParameter("action"))) {
                int topUpId;
                try { topUpId = Integer.parseInt(req.getParameter("topUpId")); }
                catch (NumberFormatException ex) { resp.sendError(400); return; }
                WalletTopUp topUp = dao.findForCustomer(topUpId, customerId);
                if (topUp == null) { resp.sendError(404); return; }
                if (!AuthRateLimiter.allow("wallet-resume:" + customerId, 10, 60_000)) { resp.sendError(429); return; }
                int destinationId = topUpId;
                String retryError = "";
                try {
                    WalletTopUp next = service.prepareResume(topUpId, customerId);
                    if (next != null) {
                        destinationId = next.getTopUpId();
                        WalletTopUp saved = dao.findForCustomer(destinationId, customerId);
                        if (saved != null && saved.isPayable() && WalletTopUpService.safeCheckout(saved.getCheckoutUrl())) {
                            resp.sendRedirect(saved.getCheckoutUrl()); return;
                        }
                    }
                } catch (InterruptedException ex) { Thread.currentThread().interrupt(); retryError = "&retryError=1"; }
                catch (Exception ex) { log("Wallet resume not confirmed: " + destinationId, ex); retryError = "&retryError=1"; }
                resp.sendRedirect(req.getContextPath() + "/wallet/top-up?topUpId=" + destinationId + retryError);
                return;
            }
            String raw = req.getParameter("amount");
            if (raw == null || !raw.matches("[0-9]{1,8}")) { resp.sendError(400, "Invalid amount"); return; }
            long amount = Long.parseLong(raw);
            if (amount < MIN_AMOUNT || amount > MAX_AMOUNT) { resp.sendError(400, "Invalid amount"); return; }
            HttpSession session = req.getSession(false);
            synchronized (session) {
                String key = req.getParameter("formKey");
                if (key == null || !key.equals(session.getAttribute(FORM_KEY))) {
                    resp.sendRedirect(req.getContextPath() + "/wallet"); return;
                }
                session.removeAttribute(FORM_KEY);
            }
            if (!AuthRateLimiter.allow("wallet-create:" + customerId, 5, 60_000)) { resp.sendError(429); return; }
            WalletTopUp topUp = dao.create(customerId, amount);
            try {
                service.createLink(topUp, browserBaseUrl(req));
                WalletTopUp saved = dao.findForCustomer(topUp.getTopUpId(), customerId);
                if (saved != null && saved.isPayable() && WalletTopUpService.safeCheckout(saved.getCheckoutUrl())) {
                    resp.sendRedirect(saved.getCheckoutUrl()); return;
                }
            } catch (InterruptedException ex) { Thread.currentThread().interrupt(); }
            catch (Exception ex) {
                log("Top-up checkout not confirmed: " + topUp.getOrderCode(), ex);
            }
            resp.sendRedirect(req.getContextPath() + "/wallet/top-up?topUpId=" + topUp.getTopUpId());
        } catch (SQLException ex) { log("Cannot create top-up", ex); resp.sendError(503); }
    }
}
