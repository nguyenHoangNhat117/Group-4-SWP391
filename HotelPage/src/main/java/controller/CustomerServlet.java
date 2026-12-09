package controller;

import dao.BookingDAO;
import dao.CustomerDAO;
import dao.PaymentDAO;
import dao.StayChargeDAO;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.format.DateTimeFormatter;
import java.util.*;
import model.*;
import util.AuthSupport;

@WebServlet(name = "CustomerServlet", urlPatterns = {"/customers"})
public class CustomerServlet extends HttpServlet {
    private static final long serialVersionUID = 1L;
    private static final int PAGE_SIZE = 10, HISTORY_PAGE_SIZE = 5;
    private static final DateTimeFormatter DAY_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        if (!authorize(request, response))
            return;

        String view = AuthSupport.text(request.getParameter("view"));
        if (view.isEmpty() || "list".equals(view)) {
            CustomerDAO dao = new CustomerDAO();
            String keyword = trimToNull(request.getParameter("keyword")),
                    status = statusFilter(request);
            int pages = (int) Math.ceil(dao.countCustomers(keyword, status) / (double) PAGE_SIZE);
            int page = clampPage(request.getParameter("page-index"), pages);
            request.setAttribute("customers", dao.searchCustomers(keyword, status, page, PAGE_SIZE));
            request.setAttribute("keyword", keyword);
            request.setAttribute("selectedStatus", status);
            request.setAttribute("currentPage", page);
            request.setAttribute("totalPages", pages);
            request.getRequestDispatcher("/WEB-INF/customer/customer.jsp").forward(request, response);
        } else if ("detail".equals(view)) {
            Customer customer = findCustomer(request.getParameter("id"));
            if (customer == null) {
                response.sendError(404);
                return;
            }
            showDetail(request, response, customer);
        } else
            response.sendError(404);
    }

    private void showDetail(HttpServletRequest request, HttpServletResponse response, Customer customer)
            throws ServletException, IOException {
        request.setAttribute("customerDetail", customer);
        request.setAttribute("keyword", trimToNull(request.getParameter("keyword")));
        request.setAttribute("selectedStatus", statusFilter(request));
        request.setAttribute("listPage", positiveInt(request.getParameter("page-index")));
        request.setAttribute("accountCreatedLabel",
                customer.getUser().getId() > 0 && customer.getUser().getCreatedAt() != null
                        ? customer.getUser().getCreatedAt().format(DAY_FORMAT) : null);
        loadBookingHistory(request, customer.getCustomerID());
        request.getRequestDispatcher("/WEB-INF/customer/detail.jsp").forward(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        if (!authorize(request, response)) return;
        response.sendError(HttpServletResponse.SC_FORBIDDEN,
                "Nhân viên chỉ được xem thông tin khách hàng.");
    }

    private Customer findCustomer(String rawId) {
        Integer id = parseId(rawId);
        if (id == null)
            return null;

        Customer customer = new CustomerDAO().getCustomerById(id);
        return customer != null && customer.getUser() != null && (customer.getUser().getId() == 0
                || "customer".equals(customer.getUser().getRole())) ? customer : null;
    }

    private boolean authorize(HttpServletRequest request, HttpServletResponse response) throws IOException {
        AuthSupport.noStore(response);
        HttpSession session = request.getSession(false);
        Object account = session == null ? null : session.getAttribute("loggedUser");
        if (!(account instanceof User) || !"staff".equalsIgnoreCase(((User) account).getRole())
                || !"active".equalsIgnoreCase(((User) account).getAccountStatus())) {
            response.sendError(403);
            return false;
        }
        AuthSupport.token(session);
        return true;
    }

    private String statusFilter(HttpServletRequest request) {
        String value = request.getParameter("status");
        return List.of("active", "locked", "inactive").contains(value == null ? "" : value) ? value : null;
    }

    private Integer parseId(String value) {
        try {
            int id = Integer.parseInt(value == null ? "" : value.trim());
            return id > 0 ? id : null;
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private int positiveInt(String value) {
        Integer parsed = parseId(value);
        return parsed == null ? 1 : parsed;
    }

    private int clampPage(String value, int pages) {
        return pages == 0 ? 1 : Math.min(positiveInt(value), pages);
    }

    private static String trimToNull(String value) {
        String text = AuthSupport.text(value);
        return text.isEmpty() ? null : text;
    }

    private void loadBookingHistory(HttpServletRequest request, int customerId) {
        BookingDAO bookingsDAO = new BookingDAO();
        PaymentDAO paymentsDAO = new PaymentDAO();
        StayChargeDAO chargesDAO = new StayChargeDAO();
        int pages = (int) Math.ceil(bookingsDAO.countBookingsByCustomerID(customerId) / (double) HISTORY_PAGE_SIZE);
        int page = clampPage(request.getParameter("history-page"), pages);
        List<Booking> bookings = bookingsDAO.getBookingsByCustomerID(customerId, page, HISTORY_PAGE_SIZE);
        Map<Integer, BookingHistoryDetails> summaries = new HashMap<>();
        Map<Integer, BigDecimal> paid = new HashMap<>(), remaining = new HashMap<>();
        Map<Integer, Boolean> refunded = new HashMap<>(), lateRefunds = new HashMap<>();
        Map<Integer, Map<String, Object>> statements = new HashMap<>();
        for (Booking booking : bookings) {
            List<Payment> payments = paymentsDAO.getPaymentsByBookingId(booking.getId());
            BookingHistoryDetails summary = new BookingHistoryDetails(booking, payments);
            summaries.put(booking.getId(), summary);
            paid.put(booking.getId(), summary.getNetPaid());
            remaining.put(booking.getId(), summary.getRemaining());
            boolean hasRefund = summary.getRefunded().signum() > 0;
            refunded.put(booking.getId(), hasRefund);
            Boolean late = lateRefundPending(booking, payments, hasRefund);
            if (late != null)
                lateRefunds.put(booking.getId(), late);
            if (List.of("checked_in", "checked_out", "completed").contains(booking.getStatus())) {
                try {
                    statements.put(booking.getId(), chargesDAO.customerStatement(booking.getId(), customerId));
                } catch (SQLException ex) {
                    getServletContext().log("Could not load stay charges for booking " + booking.getId(), ex);
                    request.setAttribute("historyNotice",
                            "Chưa tải được một số chi phí phát sinh. Vui lòng tải lại trang.");
                }
            }
        }
        request.setAttribute("bookings", bookings);
        request.setAttribute("bookingDetailsMap", summaries);
        request.setAttribute("paidAmountMap", paid);
        request.setAttribute("remainingAmountMap", remaining);
        request.setAttribute("refundedMap", refunded);
        request.setAttribute("lateRefundPendingMap", lateRefunds);
        request.setAttribute("stayStatements", statements);
        request.setAttribute("historyDayFormat", DAY_FORMAT);
        request.setAttribute("historyPage", page);
        request.setAttribute("historyTotalPages", pages);
        request.setAttribute("ownHistory", false);
    }

    private Boolean lateRefundPending(Booking booking, List<Payment> payments, boolean refunded) {
        if (!booking.isOnlineDepositPolicy() || !"cancelled".equals(booking.getStatus())
                || booking.getCancellationDate() == null)
            return null;

        boolean lateRefunded = false;
        for (Payment payment : payments) {
            if (!"bank_transfer".equals(payment.getPaymentMethod()) || payment.getPaymentDate() == null
                    || !payment.getPaymentDate().isAfter(booking.getCancellationDate()))
                continue;
            if ("paid".equals(payment.getPaymentStatus()))
                return true;
            lateRefunded |= "refunded".equals(payment.getPaymentStatus());
        }
        return lateRefunded && refunded ? false : null;
    }
}
