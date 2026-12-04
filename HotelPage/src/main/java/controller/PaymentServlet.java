package controller;

import com.fasterxml.jackson.databind.JsonNode;
import dao.BookingDAO;
import dao.CustomerDAO;
import dao.DiscountDAO;
import dao.OnlinePayOSDAO;
import dao.OnlinePayOSDAO.State;
import dao.PaymentDAO;
import jakarta.servlet.DispatcherType;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;

import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.sql.SQLException;
import java.time.Instant;

import model.Booking;
import model.Customer;
import model.Payment;
import model.User;
import util.OnlinePaymentConfig;
import util.OnlinePaymentGateway;
import util.OnlinePayOSService;
import util.PayOSCheckoutStore;

@WebServlet(
        name = "PaymentServlet",
        urlPatterns = {"/payment"}
)
public class PaymentServlet
        extends HttpServlet {

    private static final long serialVersionUID = 1L;
    private static final long QR_CREATION_GRACE_SECONDS = 30;

    private PayOSCheckoutStore checkoutStore() {
        String serverDirectory = System.getProperty("catalina.base", System.getProperty("user.home"));
        String appDirectory = getServletContext().getContextPath().replace('/', '_');
        return new PayOSCheckoutStore(Path.of(serverDirectory, "luxe-payos-checkouts", "app" + appDirectory));
    }

    private void showOnlineQr(HttpServletRequest request, HttpServletResponse response, Customer customer,
            Booking booking) throws ServletException, IOException {
        response.setHeader("Cache-Control", "no-store");
        boolean statusOnly = "qr-status".equals(request.getParameter("view"));
        String state = "unavailable";
        long deadline = 0;
        String checkoutUrl = null;
        String returnUrl = OnlinePaymentConfig.callbacksConfigured()
                ? OnlinePaymentConfig.publicBaseUrl() + qrPath(booking.getId()) : "";
        BigDecimal amount = null;
        try {
            PaymentDAO payments = new PaymentDAO();
            Instant checkedAt = Instant.now();
            long seconds = payments.getOnlineHoldSeconds(booking.getId(), customer.getCustomerID());
            deadline = checkedAt.plusSeconds(seconds).toEpochMilli();
            Payment payment = payments.findPendingPayOSPayment(booking.getId(), customer.getCustomerID());
            OnlinePayOSDAO onlinePayments = new OnlinePayOSDAO();
            if ("cancelled".equals(booking.getStatus()) && onlinePayments.hasGatewayRefund(booking.getId())) {
                state = "refunded";
            } else if ("cancelled".equals(booking.getStatus()) && payment == null) {
                state = "Expired pending booking".equals(booking.getCancellationReason()) ? "expired" : "cancelled";
            } else if (payment != null && OnlinePaymentConfig.payosConfigured()) {
                amount = payment.getAmount();
                long orderCode = payments.getPayOSOrderCode(payment.getId());
                long expectedAmount = amount.longValueExact();
                JsonNode saved = loadOnlineCheckout(orderCode, expectedAmount);
                String savedLinkId = saved == null ? null : saved.path("data").path("paymentLinkId").asText();
                JsonNode order = null;
                try {
                    order = OnlinePaymentGateway.getPayOSOrder(orderCode, expectedAmount, savedLinkId);
                } catch (OnlinePaymentGateway.PayOSOrderMismatchException ex) {
                    throw ex;
                } catch (IOException ex) {
                    // A newly created link can be returned by POST before it is visible to a status lookup.
                    long now = Instant.now().getEpochSecond();
                    long savedAt = saved == null ? 0 : saved.path("savedAt").asLong();
                    if (statusOnly || seconds == 0 || saved == null
                            || savedAt > now || savedAt < now - QR_CREATION_GRACE_SECONDS) {
                        throw ex;
                    }
                }
                String status = order == null ? "PENDING" : order.path("status").asText();
                String linkId = order == null ? savedLinkId : order.path("id").asText();
                State reconciled = State.CHECKING;
                if (order != null && ("PAID".equals(status) || "CANCELLED".equals(status)
                        || "EXPIRED".equals(status) || order.path("amountPaid").asLong(0) > 0)) {
                    OnlinePayOSDAO.Order stored = onlinePayments.find(orderCode);
                    if (stored != null) {
                        reconciled = new OnlinePayOSService().reconcile(stored, order, 0);
                    }
                }
                if (reconciled == State.PAID) {
                    if (statusOnly) {
                        writeQrStatus(response, "paid");
                    } else {
                        request.getSession(false).setAttribute("onlinePaymentNotice", "payment-success");
                        response.sendRedirect(request.getContextPath() + "/history?view=bookings");
                    }
                    return;
                }
                if (reconciled == State.REFUNDED) {
                    state = "refunded";
                } else if ("CANCELLED".equals(status)) {
                    state = "cancelled";
                } else if (order != null && order.path("amountPaid").asLong(0) > 0) {
                    state = "checking";
                } else if ("EXPIRED".equals(status) || Instant.now().toEpochMilli() >= deadline) {
                    state = "expired";
                } else if ("PENDING".equals(status) && linkId.matches("[a-fA-F0-9]{32}")) {
                    checkoutUrl = "https://pay.payos.vn/web/" + linkId;
                    if (!statusOnly && linkId.equals(savedLinkId)) {
                        JsonNode details = saved.path("data");
                        checkoutUrl = details.path("checkoutUrl").asText();
                        returnUrl = saved.path("returnUrl").asText(returnUrl);
                        request.setAttribute("qrPayload", details.path("qrCode").asText());
                        request.setAttribute("qrBankBin", details.path("bin").asText());
                        request.setAttribute("qrAccountNumber", details.path("accountNumber").asText());
                        request.setAttribute("qrAccountName", details.path("accountName").asText());
                        request.setAttribute("qrDescription", details.path("description").asText());
                    }
                    state = "pending";
                } else if ("PROCESSING".equals(status)) {
                    state = "checking";
                }
            } else if ("confirmed".equals(booking.getStatus())) {
                if (statusOnly) {
                    writeQrStatus(response, "paid");
                    return;
                }
                response.sendRedirect(request.getContextPath() + "/history?view=bookings");
                return;
            } else if (seconds == 0) {
                state = "expired";
            } else if (!OnlinePaymentConfig.payosConfigured() || !OnlinePaymentConfig.callbacksConfigured()) {
                state = "not-configured";
            } else if (payment == null) {
                state = "missing";
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        } catch (SQLException | IOException | ArithmeticException ex) {
            log("Unable to look up payOS checkout for booking " + booking.getId(), ex);
        }
        if ("unavailable".equals(state) && deadline > 0 && Instant.now().toEpochMilli() >= deadline) {
            state = "expired";
        }
        if ("payment-failed".equals(request.getParameter("error"))) {
            state = "payment-failed";
        }
        if (statusOnly) {
            writeQrStatus(response, state);
            return;
        }
        request.setAttribute("qrBookingId", booking.getId());
        request.setAttribute("qrRequestKey", booking.getOnlineRequestKey());
        request.setAttribute("qrState", state);
        request.setAttribute("qrCheckoutUrl", checkoutUrl);
        request.setAttribute("qrReturnUrl", returnUrl);
        request.setAttribute("qrAmount", amount);
        request.setAttribute("qrSeconds", Math.max(0, (deadline - Instant.now().toEpochMilli() + 999) / 1000));
        request.getRequestDispatcher("/WEB-INF/pay/embedded-checkout.jsp").forward(request, response);
    }

    private JsonNode loadOnlineCheckout(long orderCode, long expectedAmount) {
        try {
            JsonNode saved = checkoutStore().load(orderCode, Instant.now());
            if (saved != null) {
                JsonNode details = saved.path("data");
                if (details.path("paymentLinkId").asText().matches("[a-fA-F0-9]{32}")
                        && expectedAmount == details.path("amount").asLong(-1)
                        && isPayOSCheckoutUrl(details.path("checkoutUrl").asText())) {
                    return saved;
                }
            }
        } catch (IOException ex) {
            log("Unable to read saved payOS checkout " + orderCode, ex);
        }
        return null;
    }

    private static void writeQrStatus(HttpServletResponse response, String state) throws IOException {
        response.setContentType("text/plain;charset=UTF-8");
        response.getWriter().write(state);
    }

    private void startOnlineQr(HttpServletRequest request, HttpServletResponse response, PaymentDAO payments,
            Customer customer, Booking booking, String voucher, Integer percent) throws ServletException, IOException {
        if (!OnlinePaymentConfig.callbacksConfigured() || !OnlinePaymentConfig.payosConfigured()) {
            if ("GET".equalsIgnoreCase(request.getMethod())) {
                showOnlineQr(request, response, customer, booking);
                return;
            }
            response.sendRedirect(request.getContextPath() + "/payment?bookingId=" + booking.getId()
                    + "&error=online-not-configured");
            return;
        }
        if (percent == null || (percent != 50 && percent != 100)) {
            if ("GET".equalsIgnoreCase(request.getMethod())) {
                showOnlineQr(request, response, customer, booking);
                return;
            }
            response.sendRedirect(request.getContextPath() + "/payment?bookingId=" + booking.getId()
                    + "&error=invalid-payment-percent");
            return;
        }
        long paymentId = -1;
        try {
            int customerId = customer.getCustomerID();
            Payment existing = payments.findPendingPayOSPayment(booking.getId(), customerId);
            Instant checkedAt = Instant.now();
            long seconds = payments.getOnlineHoldSeconds(booking.getId(), customerId);
            if (seconds > 0) {
                paymentId = existing == null ? payments.createPendingOnlinePayment(booking.getId(), customerId,
                        "bank_transfer", voucher, percent) : existing.getId();
                long amount = payments.getPaymentAmountById(paymentId).longValueExact();
                long orderCode = payments.getPayOSOrderCode(paymentId);
                if ((existing != null && hasPayOSLink(orderCode, amount, checkedAt))
                        || !new OnlinePayOSDAO().claimLinkCreation(paymentId)) {
                    if ("GET".equalsIgnoreCase(request.getMethod())) {
                        showOnlineQr(request, response, customer, booking);
                        return;
                    }
                    response.sendRedirect(request.getContextPath() + qrPath(booking.getId()));
                    return;
                }
                String returnUrl = OnlinePaymentConfig.publicBaseUrl() + qrPath(booking.getId());
                Instant expiresAt = checkedAt.plusSeconds(seconds);
                JsonNode details = OnlinePaymentGateway.createEmbeddedPayOSLink(paymentId, orderCode,
                        amount, returnUrl, expiresAt.getEpochSecond());
                String checkoutUrl = details.path("checkoutUrl").asText();
                if ("PENDING".equals(details.path("status").asText())
                        && orderCode == details.path("orderCode").asLong(-1)
                        && amount == details.path("amount").asLong(-1)
                        && details.path("paymentLinkId").asText().matches("[a-fA-F0-9]{32}")
                        && isPayOSCheckoutUrl(checkoutUrl)) {
                    PayOSCheckoutStore store = checkoutStore();
                    store.save(orderCode, details, returnUrl, expiresAt);
                    store.removeExpired(Instant.now());
                }
            }
        } catch (OnlinePaymentGateway.PayOSLinkRejectedException ex) {
            // The same order may already exist after a timeout or a retry from another node.
            log("payOS checkout creation requires lookup; booking=" + booking.getId(), ex);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        } catch (Exception ex) {
            // A timeout can leave a valid provider link. Keep the same order code for lookup.
            log("Unable to start payOS checkout for booking " + booking.getId(), ex);
        }
        if ("GET".equalsIgnoreCase(request.getMethod())) {
            showOnlineQr(request, response, customer, booking);
            return;
        }
        response.sendRedirect(request.getContextPath() + qrPath(booking.getId()));
    }

    private boolean hasPayOSLink(long orderCode, long amount, Instant now) throws InterruptedException {
        try {
            if (checkoutStore().load(orderCode, now) != null) {
                return true;
            }
        } catch (IOException ex) {
            log("Unable to read saved payOS checkout " + orderCode, ex);
        }
        try {
            OnlinePaymentGateway.getPayOSOrder(orderCode, amount);
            return true;
        } catch (IOException ex) {
            return false;
        }
    }

    private static String qrPath(int bookingId) {
        return "/payment?bookingId=" + bookingId;
    }

    private static boolean isPayOSCheckoutUrl(String url) {
        return url.startsWith("https://pay.payos.vn/") || url.startsWith("https://next.pay.payos.vn/");
    }

    /*
     * =========================================================
     * GET PAYMENT PAGE
     * =========================================================
     */
    @Override
    protected void doGet(
            HttpServletRequest request,
            HttpServletResponse response)
            throws ServletException, IOException {

        HttpSession session
                = request.getSession(false);

        if (session == null
                || !(session.getAttribute("loggedUser") instanceof User)) {

            response.sendRedirect(
                    request.getContextPath()
                    + "/login"
            );

            return;
        }

        User user
                = (User) session.getAttribute(
                        "loggedUser"
                );

        Customer customer
                = (Customer) session.getAttribute(
                        "customer"
                );

        // Older sessions can retain the authenticated user without the
        // customer profile. Restore it here so payment does not bounce
        // between /payment and /login for an already signed-in customer.
        if (customer == null && "customer".equalsIgnoreCase(user.getRole())) {
            customer = new CustomerDAO().getCustomerByUserID(user.getId());
            if (customer != null) {
                session.setAttribute("customer", customer);
            }
        }

        if (customer == null) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }

        /*
         * UC10 belongs to Customer.
         */
        if (!"customer".equalsIgnoreCase(
                user.getRole())) {

            response.sendError(
                    HttpServletResponse.SC_FORBIDDEN
            );

            return;
        }

        Integer bookingId
                = parseBookingId(
                        request.getParameter(
                                "bookingId"
                        )
                );

        if (bookingId == null) {

            response.sendRedirect(
                    request.getContextPath()
                    + "/history?view=bookings"
                    + "&message=invalid-booking"
            );

            return;
        }

        BookingDAO bookingDAO
                = new BookingDAO();

        /*
         * Customer may pay only their own booking.
         */
        if (!bookingDAO
                .isBookingOwnedByCustomer(
                        bookingId,
                        customer.getCustomerID()
                )) {

            response.sendError(
                    HttpServletResponse.SC_FORBIDDEN
            );

            return;
        }

        Booking booking
                = bookingDAO.getBookingById(
                        bookingId
                );

        if (booking == null) {

            response.sendRedirect(
                    request.getContextPath()
                    + "/history?view=bookings"
                    + "&message=booking-not-found"
            );

            return;
        }

        if (booking.isOnlineDepositPolicy()) {
            if (!"qr-status".equals(request.getParameter("view")) && "pending".equalsIgnoreCase(booking.getStatus())
                    && request.getParameter("error") == null
                    && OnlinePaymentConfig.callbacksConfigured()
                    && OnlinePaymentConfig.payosConfigured()) {
                startOnlineQr(request, response, new PaymentDAO(), customer, booking, null,
                        booking.getOnlinePaymentPercent() == null ? 100 : booking.getOnlinePaymentPercent());
                return;
            }
            showOnlineQr(request, response, customer, booking);
            return;
        }

        /*
         * Any non-cancelled booking with a remaining balance can be paid.
         */
        if ("cancelled".equalsIgnoreCase(booking.getStatus())) {

            response.sendRedirect(
                    request.getContextPath()
                    + "/history?view=bookings"
                    + "&message=cannot-pay"
            );

            return;
        }

        PaymentDAO paymentDAO
                = new PaymentDAO();

        /*
         * Avoid duplicate payment.
         */
        if (paymentDAO.isBookingPaid(
                bookingId)) {

            response.sendRedirect(
                    request.getContextPath()
                    + "/history?view=bookings"
                    + "&message=already-paid"
            );

            return;
        }

        BigDecimal paidAmount = paymentDAO.getTotalPaidAmount(bookingId);
        BigDecimal remainingAmount = booking.getTotalPrice().subtract(paidAmount);
        if (remainingAmount.compareTo(BigDecimal.ZERO) < 0) {
            remainingAmount = BigDecimal.ZERO;
        }

        boolean firstPayment = paidAmount.compareTo(BigDecimal.ZERO) == 0;
        Integer selectedPercent = getInitialChoice(session, bookingId);
        if (selectedPercent == null) {
            // Existing bookings made before this feature remain payable.
            selectedPercent = parsePaymentPercent(request.getParameter("percent"));
        }
        if (selectedPercent != null && selectedPercent == 0) {
            selectedPercent = 100; // Pay the full outstanding balance later.
        }
        if (!firstPayment) {
            selectedPercent = null;
        }

        request.setAttribute("paidAmount", paidAmount);
        request.setAttribute("remainingAmount", remainingAmount);
        request.setAttribute("firstPayment", firstPayment);
        request.setAttribute("selectedPercent", selectedPercent);

        DiscountDAO discountDAO
                = new DiscountDAO();

        request.setAttribute(
                "booking",
                booking
        );

        request.setAttribute(
                "promotions",
                discountDAO
                        .getActivePromotions()
        );

        request.getRequestDispatcher(
                "/WEB-INF/pay/payment.jsp"
        ).forward(request, response);
    }

    /*
     * =========================================================
     * POST PAYMENT
     * =========================================================
     */
    @Override
    protected void doPost(
            HttpServletRequest request,
            HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding(
                "UTF-8"
        );

        HttpSession session
                = request.getSession(false);

        if (session == null
                || session.getAttribute(
                        "loggedUser"
                ) == null
                || session.getAttribute(
                        "customer"
                ) == null) {

            response.sendRedirect(
                    request.getContextPath()
                    + "/login"
            );

            return;
        }

        User user
                = (User) session.getAttribute(
                        "loggedUser"
                );

        Customer customer
                = (Customer) session.getAttribute(
                        "customer"
                );

        if (!"customer".equalsIgnoreCase(
                user.getRole())) {

            response.sendError(
                    HttpServletResponse.SC_FORBIDDEN
            );

            return;
        }

        Integer bookingId
                = parseBookingId(
                        request.getParameter(
                                "bookingId"
                        )
                );

        if (bookingId == null) {

            response.sendRedirect(
                    request.getContextPath()
                    + "/history?view=bookings"
                    + "&message=invalid-booking"
            );

            return;
        }

        String paymentMethod
                = request.getParameter(
                        "payment-method"
                );

        String discountCode
                = request.getParameter(
                        "discount-code"
                );

        if (discountCode != null) {

            discountCode
                    = discountCode.trim();

            if (discountCode.isEmpty()) {
                discountCode = null;
            }
        }

        Integer paymentPercent = parsePaymentPercent(
                request.getParameter("payment-percent")
        );

        PaymentDAO paymentDAO
                = new PaymentDAO();

        BookingDAO bookingDAO = new BookingDAO();
        if (!bookingDAO.isBookingOwnedByCustomer(bookingId, customer.getCustomerID())) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        Booking onlineBooking = bookingDAO.getBookingById(bookingId);
        if (onlineBooking != null && onlineBooking.isOnlineDepositPolicy()) {
            if (request.getDispatcherType() != DispatcherType.FORWARD
                    || !"confirm".equals(request.getParameter("action"))
                    || !"bank_transfer".equals(paymentMethod)) {
                response.sendRedirect(request.getContextPath() + qrPath(bookingId));
                return;
            }
            Integer storedPercent = onlineBooking.getOnlinePaymentPercent();
            startOnlineQr(request, response, paymentDAO, customer, onlineBooking,
                    storedPercent == null ? discountCode : null,
                    storedPercent == null ? paymentPercent : storedPercent);
            return;
        }

        BigDecimal alreadyPaid = paymentDAO.getTotalPaidAmount(bookingId);
        boolean firstPayment = alreadyPaid.compareTo(BigDecimal.ZERO) == 0;

        Integer initialChoice = getInitialChoice(session, bookingId);
        if (firstPayment && initialChoice != null) {
            if (initialChoice == 0) {
                // A no-deposit booking has no initial payment requirement;
                // later payment from history can pay the full amount.
                paymentPercent = 100;
            } else {
                paymentPercent = initialChoice;
            }
        }

        if (firstPayment && paymentPercent == null) {
            response.sendRedirect(
                    request.getContextPath()
                    + "/payment?bookingId="
                    + bookingId
                    + "&error=invalid-payment-percent"
            );
            return;
        }

        // Online gateways create a pending payment first. Only a verified
        // webhook/IPN is allowed to mark it as paid.
// Online payment through payOS only.
        if ("bank_transfer".equals(paymentMethod)) {

            if (!OnlinePaymentConfig.callbacksConfigured()
                    || !OnlinePaymentConfig.payosConfigured()) {

                response.sendRedirect(
                        request.getContextPath()
                        + "/payment?bookingId=" + bookingId
                        + "&error=online-not-configured"
                );
                return;
            }

            long paymentId = -1;
            String checkoutUrl;

            try {
                paymentId = paymentDAO.createPendingOnlinePayment(
                        bookingId,
                        customer.getCustomerID(),
                        paymentMethod,
                        discountCode,
                        paymentPercent
                );

                BigDecimal pendingAmount
                        = paymentDAO.getPaymentAmountById(paymentId);

                long gatewayAmount = pendingAmount
                        .setScale(0, java.math.RoundingMode.UNNECESSARY)
                        .longValueExact();

                checkoutUrl = OnlinePaymentGateway.createPayOSLink(
                        paymentId,
                        paymentDAO.getPayOSOrderCode(paymentId),
                        gatewayAmount,
                        OnlinePaymentConfig.publicBaseUrl()
                );

            } catch (Exception ex) {
                ex.printStackTrace();

                if (paymentId > 0) {
                    try {
                        paymentDAO.markOnlinePaymentFailed(
                                paymentDAO.getTransactionCodeByPaymentId(paymentId),
                                paymentMethod
                        );
                    } catch (Exception ignored) {
                        // Keep the original payment error.
                    }
                }

                response.sendRedirect(
                        request.getContextPath()
                        + "/payment?bookingId=" + bookingId
                        + "&error=payment-failed"
                );
                return;
            }

            response.sendRedirect(checkoutUrl);
            return;
        }

        String result
                = paymentDAO.processPayment(
                        bookingId,
                        customer.getCustomerID(),
                        paymentMethod,
                        discountCode,
                        paymentPercent
                );

        /*
         * =============================================
         * SUCCESS
         * =============================================
         */
        if (PaymentDAO.PAYMENT_SUCCESS
                .equals(result)) {

            response.sendRedirect(
                    request.getContextPath()
                    + "/history?view=bookings"
                    + "&message=payment-success"
            );

            return;
        }

        /*
         * =============================================
         * DISCOUNT ERROR
         * =============================================
         */
        if (PaymentDAO.INVALID_DISCOUNT
                .equals(result)) {

            response.sendRedirect(
                    request.getContextPath()
                    + "/payment?bookingId="
                    + bookingId
                    + "&error=invalid-discount"
            );

            return;
        }

        /*
         * =============================================
         * INVALID PAYMENT METHOD
         * =============================================
         */
        if (PaymentDAO.INVALID_METHOD
                .equals(result)) {

            response.sendRedirect(
                    request.getContextPath()
                    + "/payment?bookingId="
                    + bookingId
                    + "&error=invalid-method"
            );

            return;
        }

        /*
         * =============================================
         * ALREADY PAID
         * =============================================
         */
        if (PaymentDAO.ALREADY_PAID
                .equals(result)) {

            response.sendRedirect(
                    request.getContextPath()
                    + "/history?view=bookings"
                    + "&message=already-paid"
            );

            return;
        }

        /*
         * =============================================
         * BOOKING INVALID / NOT PENDING
         * =============================================
         */
        if (PaymentDAO.INVALID_BOOKING
                .equals(result)
                || PaymentDAO.BOOKING_NOT_PENDING
                        .equals(result)) {

            response.sendRedirect(
                    request.getContextPath()
                    + "/history?view=bookings"
                    + "&message=cannot-pay"
            );

            return;
        }

        /*
         * =============================================
         * GENERAL PAYMENT FAILURE
         * =============================================
         */
        response.sendRedirect(
                request.getContextPath()
                + "/payment?bookingId="
                + bookingId
                + "&error=payment-failed"
        );
    }

    private Integer parseBookingId(
            String raw) {

        if (raw == null
                || raw.trim().isEmpty()) {

            return null;
        }

        try {

            int id
                    = Integer.parseInt(
                            raw.trim()
                    );

            return id > 0
                    ? id
                    : null;

        } catch (NumberFormatException e) {

            return null;
        }
    }

    @SuppressWarnings("unchecked")
    private Integer getInitialChoice(HttpSession session, Integer bookingId) {
        if (session == null || bookingId == null) {
            return null;
        }
        Object choices = session.getAttribute("bookingInitialChoices");
        if (!(choices instanceof java.util.Map)) {
            return null;
        }
        Object choice = ((java.util.Map<?, ?>) choices).get(bookingId);
        return choice instanceof Integer ? (Integer) choice : null;
    }

    private Integer parsePaymentPercent(String raw) {

        if (raw == null || raw.trim().isEmpty()) {
            return null;
        }

        try {
            int value = Integer.parseInt(raw.trim());
            return (value == 10 || value == 20 || value == 50 || value == 100)
                    ? value
                    : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    @Override
    public String getServletInfo() {
        return "Processes customer booking payments.";
    }
}
