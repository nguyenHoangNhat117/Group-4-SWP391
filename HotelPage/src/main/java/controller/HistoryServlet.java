package controller;

import dao.BookingDAO;
import dao.PaymentDAO;
import dao.ReviewDAO;
import dao.StayChargeDAO;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.FormatStyle;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

import model.Booking;
import model.BookingHistoryDetails;
import model.Customer;
import model.Payment;
import model.User;
import util.OnlineStayPolicy;
import util.ReportPeriod;

@WebServlet(name = "HistoryServlet", urlPatterns = {"/history"})
public class HistoryServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    private static final int PAGE_SIZE = 5;
    private static final Logger LOGGER = Logger.getLogger(HistoryServlet.class.getName());
    private static final List<String> PAYMENT_METHODS = List.of("bank_transfer", "cash", "e_wallet");
    private static final List<String> PAYMENT_STATUSES = List.of("paid", "partial", "pending", "failed", "refunded");
    private static final Map<String, String> PAYMENT_LABELS = Map.of(
            "bank_transfer", "Chuyển khoản", "cash", "Tiền mặt", "e_wallet", "Ví điện tử",
            "paid", "Đã thanh toán", "partial", "Đã thanh toán một phần",
            "pending", "Chờ xử lý", "failed", "Thất bại",
            "refunded", "Đã hoàn tiền");
    private static final String DEFAULT_BOOKING_STATUS_FILTER = "all";
    private static final Map<String, List<String>> BOOKING_STATUS_FILTERS = Map.of(
            "all", List.of(),
            "pending", List.of("pending"),
            "active", List.of("confirmed", "checked_in"),
            "completed", List.of("checked_out", "completed"),
            "cancelled", List.of("cancelled")
    );
    @Override
    protected void doGet(
            HttpServletRequest request,
            HttpServletResponse response)
            throws ServletException, IOException {

        HttpSession session
                = request.getSession(false);

        /*
         * =====================================================
         * 1. REQUIRE LOGIN
         * =====================================================
         */
        if (session == null
                || session.getAttribute("loggedUser") == null) {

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

        Customer sessionCustomer
                = (Customer) session.getAttribute(
                        "customer"
                );

        if (!"customer".equalsIgnoreCase(user.getRole())
                && !"staff".equalsIgnoreCase(user.getRole())) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }

        /*
         * =====================================================
         * 2. DETERMINE CUSTOMER ID
         *
         * Customer:
         *   may see only their own history.
         *
         * Staff:
         *   may inspect a customer's history.
         * =====================================================
         */
        Integer customerId
                = resolveCustomerId(
                        request,
                        user,
                        sessionCustomer
                );

        if (customerId == null) {

            request.getRequestDispatcher(
                    "/WEB-INF/error/error404.jsp"
            ).forward(request, response);

            return;
        }

        /*
         * =====================================================
         * 3. DEFAULT VIEW
         * =====================================================
         */
        String view
                = request.getParameter("view");

        if (view == null
                || view.trim().isEmpty()) {

            response.sendRedirect(
                    request.getContextPath()
                    + "/history?id="
                    + customerId
                    + "&view=bookings"
            );
            return;
        }

        request.setAttribute(
                "historyCustomerId",
                customerId
        );
        request.setAttribute("ownHistory", "customer".equalsIgnoreCase(user.getRole()));

        switch (view) {

            case "bookings":
                synchronized (session) {
                    request.setAttribute("onlinePaymentNotice", session.getAttribute("onlinePaymentNotice"));
                    session.removeAttribute("onlinePaymentNotice");
                    request.setAttribute("confirmedOnlineRequestKey", session.getAttribute("confirmedOnlineRequestKey"));
                    session.removeAttribute("confirmedOnlineRequestKey");
                }
                showBookingHistory(
                        request,
                        response,
                        customerId
                );
                break;

            case "payments":
                showPaymentHistory(
                        request,
                        response,
                        customerId
                );
                break;

            default:

                request.getRequestDispatcher(
                        "/WEB-INF/error/error404.jsp"
                ).forward(request, response);

                break;
        }
    }

    private void showBookingHistory(
            HttpServletRequest request,
            HttpServletResponse response,
            int customerId)
            throws ServletException, IOException {

        BookingDAO bookingDAO = new BookingDAO();
        PaymentDAO paymentDAO = new PaymentDAO();
        ReviewDAO reviewDAO = new ReviewDAO();

        bookingDAO.expirePendingBookings();

        int currentPage = parsePage(request.getParameter("page"));

        String statusParam = request.getParameter("status");
        String statusFilter = (statusParam != null && BOOKING_STATUS_FILTERS.containsKey(statusParam.trim()))
                ? statusParam.trim()
                : DEFAULT_BOOKING_STATUS_FILTER;

        String returnFilter = statusFilter;
        int returnPage = currentPage;
        String paidBookingId = request.getParameter("paidBookingId");
        String openBookingId = request.getParameter("openBookingId");
        Integer requestedBookingId = null;
        String focusedBooking = openBookingId == null ? paidBookingId : openBookingId;
        if (Boolean.TRUE.equals(request.getAttribute("ownHistory")) && focusedBooking != null) {
            try {
                int bookingId = Integer.parseInt(focusedBooking);
                if (bookingId > 0) {
                    requestedBookingId = bookingId;
                    statusFilter = DEFAULT_BOOKING_STATUS_FILTER;
                    currentPage = bookingDAO.findCustomerBookingPage(customerId, bookingId, PAGE_SIZE);
                }
            } catch (NumberFormatException ignored) {
                // Keep the requested history page if the booking ID is invalid.
            }
        }

        Map<String, Integer> statusTabCounts = bookingDAO.countCustomerBookingsByStatusTab(customerId);
        List<String> filteredStatuses = BOOKING_STATUS_FILTERS.get(statusFilter);
        int totalCustomerBookings = statusTabCounts.getOrDefault("all", 0);
        int totalBookings = filteredStatuses.isEmpty()
                ? totalCustomerBookings
                : bookingDAO.countBookingsByCustomerID(customerId, filteredStatuses);

        int totalPages = totalBookings == 0
                ? 0
                : (int) Math.ceil(totalBookings / (double) PAGE_SIZE);

        if (totalPages > 0 && currentPage > totalPages) {
            currentPage = totalPages;
        }

        List<Booking> bookings = bookingDAO.getBookingsByCustomerID(
                customerId,
                filteredStatuses,
                currentPage,
                PAGE_SIZE
        );

        Map<Integer, BigDecimal> paidAmountMap = new HashMap<>();
        Map<Integer, BigDecimal> remainingAmountMap = new HashMap<>();
        Map<Integer, Boolean> reviewActions = new HashMap<>();
        Map<Integer, Boolean> refundedMap = new HashMap<>();
        Map<Integer, Boolean> lateRefundPendingMap = new HashMap<>();

        Map<Integer, Boolean> cancellableMap = new HashMap<>();
        Map<Integer, BigDecimal> cancellationRefundMap = new HashMap<>();
        Map<Integer, BookingHistoryDetails> bookingDetailsMap = new HashMap<>();
        Map<Integer, Map<String, Object>> stayStatements = new HashMap<>();
        boolean ownHistory = Boolean.TRUE.equals(request.getAttribute("ownHistory"));
        StayChargeDAO stayChargeDAO = new StayChargeDAO();

        for (Booking booking : bookings) {
            boolean refunded = bookingDAO.hasRefundedPayment(booking.getId(), customerId);
            refundedMap.put(booking.getId(), refunded);
            boolean checkLateRefund = booking.isOnlineDepositPolicy() && "cancelled".equals(booking.getStatus())
                    && booking.getCancellationDate() != null;
            List<Payment> payments = ownHistory || booking.isOnlineDepositPolicy()
                    ? paymentDAO.getPaymentsByBookingId(booking.getId()) : List.of();
            if (ownHistory || booking.isOnlineDepositPolicy()) {
                BookingHistoryDetails details = new BookingHistoryDetails(booking, payments);
                bookingDetailsMap.put(booking.getId(), details);
                paidAmountMap.put(booking.getId(), details.getNetPaid());
                remainingAmountMap.put(booking.getId(), details.getRemaining());
            } else {
                BigDecimal paidAmount = paymentDAO.getTotalPaidAmount(booking.getId());
                paidAmountMap.put(booking.getId(), paidAmount);
                remainingAmountMap.put(booking.getId(), booking.getTotalPrice().subtract(paidAmount).max(BigDecimal.ZERO));
            }
            if (ownHistory) {
                BookingHistoryDetails details = bookingDetailsMap.get(booking.getId());
                if (openBookingId != null && requestedBookingId != null && booking.getId() == requestedBookingId) {
                    request.setAttribute("openBookingId", booking.getId());
                    request.setAttribute("selectedBooking", booking);
                    request.setAttribute("returnFilter", returnFilter);
                    request.setAttribute("returnPage", request.getParameter("page") == null ? currentPage : returnPage);
                }
                boolean reviewed = reviewDAO.isBookingReviewed(booking.getId());
                if (reviewed || (ReviewDAO.isReviewableStatus(booking.getStatus())
                        && details.getRemaining().signum() == 0)) {
                    reviewActions.put(booking.getId(), reviewed);
                }
                if ("checked_in".equals(booking.getStatus()) || "checked_out".equals(booking.getStatus())
                        || "completed".equals(booking.getStatus())) {
                    try {
                        stayStatements.put(booking.getId(), stayChargeDAO.customerStatement(booking.getId(), customerId));
                    } catch (SQLException ex) {
                        LOGGER.log(Level.WARNING, "Could not load stay charges for booking " + booking.getId(), ex);
                    }
                }
            }
            Boolean lateRefundPending = checkLateRefund ? lateRefundPending(booking, payments, refunded) : null;
            if (lateRefundPending != null) {
                lateRefundPendingMap.put(booking.getId(), lateRefundPending);
            }
            boolean cancellable = bookingDAO.canCustomerCancelBooking(booking.getId(), customerId);
            cancellableMap.put(booking.getId(), cancellable);
            if (ownHistory && cancellable && openBookingId != null && requestedBookingId != null
                    && booking.getId() == requestedBookingId) {
                BookingHistoryDetails details = bookingDetailsMap.get(booking.getId());
                BigDecimal paid = details.getNetPaid();
                LocalDate arrival = details.getCheckIn();
                if (arrival != null) {
                    LocalDate today = ReportPeriod.today();
                    BigDecimal refund = booking.isOnlineDepositPolicy()
                            ? OnlineStayPolicy.refund(booking.getTotalPrice(), paid, arrival, today) : paid;
                    cancellationRefundMap.put(booking.getId(), refund);
                    if (booking.isOnlineDepositPolicy() && OnlineStayPolicy.freeCancellation(arrival, today)) {
                        request.setAttribute("freeCancellationThrough", OnlineStayPolicy.freeCancellationThrough(arrival));
                    }
                }
            }
        }

        request.setAttribute("bookings", bookings);
        request.setAttribute("statusFilter", statusFilter);
        request.setAttribute("statusTabCounts", statusTabCounts);
        request.setAttribute("totalCustomerBookings", totalCustomerBookings);

        request.setAttribute("paidAmountMap", paidAmountMap);
        request.setAttribute("bookingDetailsMap", bookingDetailsMap);
        request.setAttribute("stayStatements", stayStatements);
        request.setAttribute("historyDayFormat", DateTimeFormatter.ofPattern("dd/MM/yyyy"));
        request.setAttribute("refundedMap", refundedMap);
        request.setAttribute("lateRefundPendingMap", lateRefundPendingMap);
        request.setAttribute("cancellationRefundMap", cancellationRefundMap);
        request.setAttribute("remainingAmountMap", remainingAmountMap);
        request.setAttribute("reviewActions", reviewActions);
        request.setAttribute("cancellableMap", cancellableMap);
        request.setAttribute("totalPages", totalPages);
        request.setAttribute("currentPage", currentPage);

        request.getRequestDispatcher("/WEB-INF/history/books.jsp").forward(request, response);
    }

    // Null means there is no late refund to display.
    private Boolean lateRefundPending(Booking booking, List<Payment> payments, boolean refunded) {
        boolean lateRefunded = false;
        for (Payment payment : payments) {
            if (!"bank_transfer".equals(payment.getPaymentMethod()) || payment.getPaymentDate() == null
                    || !payment.getPaymentDate().isAfter(booking.getCancellationDate())) {
                continue;
            }
            if ("paid".equals(payment.getPaymentStatus())) {
                return Boolean.TRUE;
            }
            lateRefunded |= "refunded".equals(payment.getPaymentStatus());
        }
        return lateRefunded && refunded ? Boolean.FALSE : null;
    }

    /*
     * =========================================================
     * PAYMENT HISTORY
     *
     * =========================================================
     */
    private void showPaymentHistory(
            HttpServletRequest request,
            HttpServletResponse response,
            int customerId)
            throws ServletException, IOException {

        PaymentDAO paymentDAO = new PaymentDAO();
        int currentPage = parsePage(request.getParameter("page"));
        String query = request.getParameter("q");
        String search = query == null ? "" : query.strip();
        if (search.length() > 100) {
            search = search.substring(0, 100);
        }
        request.setAttribute("paymentSearch", search);
        String method = allowedPaymentFilter(request.getParameter("method"), PAYMENT_METHODS);
        String status = allowedPaymentFilter(request.getParameter("status"), PAYMENT_STATUSES);
        LocalDate date = parsePaymentDate(request.getParameter("date"));
        request.setAttribute("paymentMethodFilter", method);
        request.setAttribute("paymentStatusFilter", status);
        request.setAttribute("paymentDateFilter", date);
        request.setAttribute("paymentMethods", PAYMENT_METHODS);
        request.setAttribute("paymentStatuses", PAYMENT_STATUSES);
        request.setAttribute("paymentLabels", PAYMENT_LABELS);
        request.setAttribute("hasPaymentFilters",
                !search.isEmpty() || !method.isEmpty() || !status.isEmpty() || date != null);
        String lookup = search.replaceFirst("^#(?=[0-9]+$)", "");
        try {
            int totalPayments = paymentDAO.countPaymentsByCustomerId(customerId, lookup, method, status, date);
            int totalPages = (int) Math.ceil(totalPayments / (double) PAGE_SIZE);
            currentPage = Math.min(currentPage, Math.max(1, totalPages));
            if (totalPayments > 0) {
                request.setAttribute("payments",
                        paymentDAO.getPaymentsByCustomerId(customerId, lookup, method, status, date,
                                currentPage, PAGE_SIZE));
            }
            request.setAttribute("totalPages", totalPages);
            request.setAttribute("firstPageLink", Math.max(1, currentPage - 1));
            request.setAttribute("lastPageLink", Math.min(totalPages, currentPage + 1));
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Unable to load payment history", e);
            response.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
            request.setAttribute("paymentHistoryUnavailable", true);
        }

        request.setAttribute("currentPage", currentPage);
        request.setAttribute("paymentDateFormat",
                DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
                        .withLocale(request.getLocale()));
        request.setAttribute("stayDateFormat",
                DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(request.getLocale()));
        request.getRequestDispatcher("/WEB-INF/history/payments.jsp").forward(request, response);
    }

    private static String allowedPaymentFilter(String value, List<String> allowed) {
        return value != null && allowed.contains(value) ? value : "";
    }

    private static LocalDate parsePaymentDate(String value) {
        if (value == null || value.length() != 10) {
            return null;
        }
        try {
            LocalDate date = LocalDate.parse(value);
            return date.getYear() > 0 && date.isBefore(LocalDate.of(9999, 12, 31)) ? date : null;
        } catch (DateTimeParseException ex) {
            return null;
        }
    }

    /*
     * =========================================================
     * RESOLVE CUSTOMER ID
     * =========================================================
     */
    private Integer resolveCustomerId(
            HttpServletRequest request,
            User user,
            Customer customer) {

        /*
         * Customer history always belongs to
         * the logged-in Customer.
         */
        if ("customer".equalsIgnoreCase(
                user.getRole())) {

            if (customer == null || customer.getUser() == null
                    || customer.getUser().getId() != user.getId()) {
                return null;
            }

            return customer.getCustomerID();
        }

        /*
         * Staff must provide customer ID
         * when inspecting another customer.
         */
        String idParam
                = request.getParameter("id");

        if (idParam == null
                || idParam.trim().isEmpty()) {

            return null;
        }

        try {

            int id
                    = Integer.parseInt(
                            idParam.trim()
                    );

            return id > 0
                    ? id
                    : null;

        } catch (NumberFormatException e) {

            return null;
        }
    }

    /*
     * =========================================================
     * SAFE PAGE PARSING
     * =========================================================
     */
    private int parsePage(
            String pageParam) {

        if (pageParam == null
                || pageParam.trim().isEmpty()) {

            return 1;
        }

        try {

            int page
                    = Integer.parseInt(
                            pageParam.trim()
                    );

            return page > 0
                    ? page
                    : 1;

        } catch (NumberFormatException e) {

            return 1;
        }
    }

    @Override
    protected void doPost(
            HttpServletRequest request,
            HttpServletResponse response)
            throws ServletException, IOException {

        /*
         * History is a read-only page.
         */
        response.sendError(
                HttpServletResponse.SC_METHOD_NOT_ALLOWED
        );
    }

    @Override
    public String getServletInfo() {
        return "Displays booking and payment history.";
    }
}
