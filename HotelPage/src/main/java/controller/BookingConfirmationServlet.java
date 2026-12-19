package controller;

import dao.BookingDAO;
import dao.DiscountDAO;
import dao.RoomEquipmentDAO;
import dao.RoomTypeDAO;
import dao.WalletBookingPaymentDAO;
import dao.WalletDAO;
import db.DBContext;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.Map;
import model.BookingContact;
import model.Customer;
import model.OnlineBookingDraft;
import model.RoomType;
import util.AuthSupport;
import util.HotelStayHours;
import util.OnlineStayPolicy;
import util.ReportPeriod;

@WebServlet(OnlineBookingDraft.PATH)
public class BookingConfirmationServlet extends HttpServlet {
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        handle(request, response, false);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.setCharacterEncoding("UTF-8");
        if (AuthSupport.checkCsrf(request, response)) {
            handle(request, response, true);
        }
    }

    private void handle(HttpServletRequest request, HttpServletResponse response, boolean confirm)
            throws ServletException, IOException {
        HttpSession session = request.getSession(false);
        Object customer = session == null ? null : session.getAttribute("customer");
        if (!(customer instanceof Customer)) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        String key = request.getParameter("draft");
        if (key == null || !key.matches("[0-9a-f-]{36}")) {
            response.sendRedirect(request.getContextPath() + "/room");
            return;
        }
        int customerId = ((Customer) customer).getCustomerID();
        BookingDAO bookings = new BookingDAO();
        boolean back = confirm && "yes".equals(request.getParameter("back-to-rooms"));
        Map<String, String> submittedFields = confirm ? BookingContactForm.read(request) : Map.of();
        OnlineBookingDraft draft;
        Map<String, String> savedFields;
        synchronized (session) {
            Object stored = session.getAttribute(OnlineBookingDraft.SESSION_ATTRIBUTE);
            draft = stored instanceof OnlineBookingDraft && key.equals(((OnlineBookingDraft) stored).getToken())
                    ? (OnlineBookingDraft) stored : null;
            if (draft != null && !draft.claim(customerId)) {
                response.sendError(HttpServletResponse.SC_FORBIDDEN);
                return;
            }
            savedFields = draft == null ? Map.of() : draft.getContactFields();
        }
        BookingContactForm.show(request, (Customer) customer, confirm ? submittedFields : savedFields, null);
        Integer percent = OnlineStayPolicy.percentage(request.getParameter("payment-plan"));
        try {
            int bookingId = bookings.findOnlineBooking(customerId, key);
            if (bookingId > 0) {
                // A replay from another tab must not initiate another wallet debit.
                response.sendRedirect(request.getContextPath() + "/payment?bookingId=" + bookingId);
                return;
            }
            if (draft == null) {
                response.sendRedirect(request.getContextPath() + "/room");
                return;
            }
            if (!confirm) {
                show(request, response, draft, percent, customerId);
                return;
            }
            String removal = request.getParameter("remove-room");
            if (removal != null) {
                String destination = "/room";
                synchronized (session) {
                    if (session.getAttribute(OnlineBookingDraft.SESSION_ATTRIBUTE) != draft) {
                        response.sendRedirect(request.getContextPath() + "/room?cartError=changed");
                        return;
                    }
                    OnlineBookingDraft updated;
                    try {
                        String[] parts = removal.split(":", -1);
                        if (parts.length != 2) throw new IllegalArgumentException();
                        updated = draft.withoutRoom(Integer.parseInt(parts[0]), Integer.parseInt(parts[1]));
                    } catch (IllegalArgumentException invalidRoom) {
                        response.sendError(HttpServletResponse.SC_BAD_REQUEST);
                        return;
                    }
                    if (updated == null) {
                        session.removeAttribute(OnlineBookingDraft.SESSION_ATTRIBUTE);
                    } else {
                        updated.saveContact(submittedFields, null);
                        updated.savePaymentChoice(percent, voucherCode(request));
                        session.setAttribute(OnlineBookingDraft.SESSION_ATTRIBUTE, updated);
                        destination = updated.getPath();
                    }
                }
                response.setStatus(HttpServletResponse.SC_SEE_OTHER);
                response.setHeader("Location", request.getContextPath() + destination);
                return;
            }
            if (back) {
                synchronized (session) {
                    if (session.getAttribute(OnlineBookingDraft.SESSION_ATTRIBUTE) == draft) {
                        draft.saveContact(submittedFields, null);
                    }
                }
                response.setStatus(HttpServletResponse.SC_SEE_OTHER);
                response.setHeader("Location", request.getContextPath() + "/room");
                return;
            }
            synchronized (session) {
                if (session.getAttribute(OnlineBookingDraft.SESSION_ATTRIBUTE) != draft) {
                    bookingId = bookings.findOnlineBooking(customerId, key);
                    response.sendRedirect(request.getContextPath() + (bookingId > 0
                            ? "/payment?bookingId=" + bookingId : "/room"));
                    return;
                } else {
                    draft.saveContact(submittedFields, null);
                    BookingContact contact = null;
                    try {
                        contact = BookingContactForm.validate(submittedFields);
                    } catch (IllegalArgumentException ex) {
                        request.setAttribute("contactError", true);
                    }
                    boolean consent = "yes".equals(request.getParameter("booking-consent"));
                    String voucherCode = voucherCode(request);
                    // Pass the amount displayed on this form to the transactional price check.
                    BigDecimal payable = draft.quotedTotal(request.getParameter("quoteId"), voucherCode);
                    boolean validPayment = percent != null && (percent != OnlineStayPolicy.DEPOSIT_PERCENT
                            || payable == null || OnlineStayPolicy.canDeposit(payable));
                    request.setAttribute("consentError", !consent);
                    request.setAttribute("paymentChoiceError", !validPayment);
                    draft.saveContact(submittedFields, contact);
                    BigDecimal quotedDue = validPayment && payable != null
                            ? OnlineStayPolicy.paymentAmount(payable, percent) : null;
                    if (quotedDue == null || !quotedDue.toBigIntegerExact().toString().equals(request.getParameter("quotedDue"))) {
                        response.setStatus(HttpServletResponse.SC_CONFLICT);
                        request.setAttribute("reviewQuote", true);
                        show(request, response, draft, percent, customerId);
                        return;
                    }
                    request.setAttribute("previousTotal", payable);
                    request.setAttribute("previousDue", quotedDue);
                    if (contact != null && consent) {
                        bookingId = bookings.confirmOnlineSelection(customerId, draft, percent, voucherCode, payable);
                        session.removeAttribute(OnlineBookingDraft.SESSION_ATTRIBUTE);
                    } else {
                        show(request, response, draft, percent, customerId);
                        return;
                    }
                }
            }
            if (bookingId > 0) {
                forwardToPayment(request, response, bookingId);
            } else {
                response.sendRedirect(request.getContextPath() + "/room");
            }
        } catch (BookingDAO.PendingOnlineBooking ex) {
            synchronized (session) {
                draft.rememberConflict(ex.getBookingId(), percent, voucherCode(request));
            }
            response.setStatus(HttpServletResponse.SC_CONFLICT);
            request.setAttribute("pendingBookingId", ex.getBookingId());
            show(request, response, draft, percent, customerId);
        } catch (BookingDAO.SelectionConflict ex) {
            response.setStatus(HttpServletResponse.SC_CONFLICT);
            if ("price".equals(ex.getReason())) {
                Map<Integer, RoomType> current = new RoomTypeDAO().getAllActive().stream()
                        .collect(java.util.stream.Collectors.toMap(RoomType::getId, type -> type));
                synchronized (session) {
                    if (session.getAttribute(OnlineBookingDraft.SESSION_ATTRIBUTE) != draft) {
                        response.sendRedirect(request.getContextPath() + "/room");
                        return;
                    }
                    OnlineBookingDraft refreshed = draft.withCurrentPrices(current);
                    if (refreshed == draft) {
                        request.setAttribute("selectionConflict", ex);
                    } else {
                        draft = refreshed;
                        session.setAttribute(OnlineBookingDraft.SESSION_ATTRIBUTE, draft);
                        request.setAttribute("reviewQuote", true);
                    }
                }
            } else if ("voucher".equals(ex.getReason())) {
                request.setAttribute("reviewQuote", true);
            } else {
                request.setAttribute("selectionConflict", ex);
            }
            show(request, response, draft, percent, customerId);
        } catch (SQLException ex) {
            if (draft != null && !response.isCommitted()) {
                log("Unable to confirm online booking", ex);
                response.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
                request.setAttribute("confirmationUnavailable", true);
                show(request, response, draft, percent, customerId);
                return;
            }
            throw new ServletException("Unable to confirm online booking", ex);
        }
    }

    private void show(HttpServletRequest request, HttpServletResponse response, OnlineBookingDraft draft,
            Integer percent, int customerId) throws ServletException, IOException {
        Map<String, BigDecimal> vouchers = new DiscountDAO().getOnlineVoucherTotals(draft, customerId);
        request.setAttribute("quoteId", draft.quote(vouchers));
        boolean returning = "GET".equals(request.getMethod()) && draft.getPaymentPercent() != null;
        String selectedVoucher = returning ? draft.getVoucherCode() : voucherCode(request);
        if (returning) {
            percent = draft.getPaymentPercent();
        }
        if (selectedVoucher != null && !vouchers.containsKey(selectedVoucher)) {
            request.setAttribute("voucherError", true);
            selectedVoucher = null;
        }
        BigDecimal payable = selectedVoucher == null ? draft.getTotal()
                : vouchers.getOrDefault(selectedVoucher, draft.getTotal());
        boolean canDeposit = OnlineStayPolicy.canDeposit(payable);
        boolean depositSelected = canDeposit && !Integer.valueOf(OnlineStayPolicy.FULL_PERCENT).equals(percent);
        request.setAttribute("confirmationDraft", draft);
        LocalDateTime now = LocalDateTime.now(ReportPeriod.HOTEL_ZONE);
        request.setAttribute("sameDayAfterCheckIn", draft.getCheckIn().equals(now.toLocalDate())
                && !now.toLocalTime().isBefore(HotelStayHours.CHECK_IN));
        try {
            request.setAttribute("includedEquipment", new RoomEquipmentDAO().defaultsByType(draft.getRooms().stream()
                    .map(OnlineBookingDraft.RoomLine::getTypeId).collect(java.util.stream.Collectors.toList())));
        } catch (SQLException ex) {
            log("Unable to load included equipment for booking confirmation", ex);
        }
        request.setAttribute("confirmationCsrfToken", AuthSupport.token(request.getSession(false)));
        request.setAttribute("canDeposit", canDeposit);
        request.setAttribute("voucherTotals", vouchers);
        request.setAttribute("selectedVoucher", selectedVoucher);
        request.setAttribute("discountAmount", draft.getTotal().subtract(payable));
        request.setAttribute("payableTotal", payable);
        request.setAttribute("selectedPlan", depositSelected ? "deposit" : "transfer");
        BigDecimal due = depositSelected ? OnlineStayPolicy.deposit(payable) : payable;
        BigDecimal previous = (BigDecimal) request.getAttribute("previousTotal");
        if (previous != null && previous.compareTo(payable) != 0) {
            request.setAttribute("reviewQuote", true);
        }
        request.setAttribute("quotedDue", due.toBigIntegerExact());
        request.setAttribute("paymentDue", due);
        AuthSupport.noStore(response);
        try (Connection connection = new DBContext().getConnection()) {
            BigDecimal balance = new WalletDAO().getBalance(connection, customerId);
            request.setAttribute("confirmationWalletBalance", balance);
            request.setAttribute("confirmationWalletShortfall", due.subtract(balance).max(BigDecimal.ZERO));
            request.setAttribute("confirmationMinimumTopUp", BigDecimal.valueOf(WalletBookingPaymentDAO.MINIMUM_TOP_UP));
        } catch (SQLException ex) {
            log("Unable to read wallet balance for booking confirmation", ex);
        }
        request.getRequestDispatcher("/WEB-INF/booking/booking-confirmation.jsp").forward(request, response);
    }

    private static String voucherCode(HttpServletRequest request) {
        String code = request.getParameter("discount-code");
        return code == null || code.isBlank() ? null : code.strip();
    }

    private void forwardToPayment(HttpServletRequest request, HttpServletResponse response, int bookingId)
            throws ServletException, IOException {
        request.getSession().setAttribute("confirmedOnlineRequestKey", request.getParameter("draft"));
        request.getRequestDispatcher("/wallet/booking-payment?bookingId=" + bookingId)
                .forward(request, response);
    }
}
