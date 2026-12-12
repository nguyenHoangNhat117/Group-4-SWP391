package controller;

import dao.BookingDAO;
import dao.DiscountDAO;
import dao.EquipmentDAO;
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
import java.util.List;
import model.BookingContact;
import model.Customer;
import model.EquipmentRental;
import model.OnlineBookingDraft;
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
        String removal = confirm ? request.getParameter("remove-equipment") : null;
        boolean quoteOnly = removal != null || (confirm && "yes".equals(request.getParameter("update-equipment")));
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
                if (confirm && !back && !quoteOnly) {
                    forwardToPayment(request, response, bookingId);
                } else {
                    response.sendRedirect(request.getContextPath() + "/payment?bookingId=" + bookingId);
                }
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
                } else {
                    draft.saveContact(submittedFields, null);
                    if (removal != null) {
                        BookingEquipmentForm.remove(draft, removal);
                        show(request, response, draft, percent, customerId);
                        return;
                    }
                    List<EquipmentDAO.Offer> offers = new EquipmentDAO().offers(draft.getCheckIn(), draft.getCheckOut());
                    Map<String, List<EquipmentRental>> quoted;
                    try {
                        quoted = BookingEquipmentForm.read(request, draft, offers);
                    } catch (IllegalArgumentException ex) {
                        request.setAttribute("equipmentError", "Số lượng thiết bị chưa hợp lệ hoặc đã hết. Vui lòng chọn lại.");
                        show(request, response, draft, percent, customerId, offers);
                        return;
                    }
                    boolean changed = !draft.getEquipmentByRoom().equals(quoted);
                    draft.setEquipmentByRoom(quoted);
                    if (quoteOnly || changed) {
                        if (changed && !quoteOnly) {
                            request.setAttribute("equipmentReviewRequired", true);
                        }
                        show(request, response, draft, percent, customerId, offers);
                        return;
                    }

                    BookingContact contact = null;
                    try {
                        contact = BookingContactForm.validate(submittedFields);
                    } catch (IllegalArgumentException ex) {
                        request.setAttribute("contactError", true);
                    }
                    boolean consent = "yes".equals(request.getParameter("booking-consent"));
                    String voucherCode = voucherCode(request);
                    BigDecimal payable = voucherCode == null ? draft.getTotal()
                            : new DiscountDAO().getOnlineVoucherTotals(draft, customerId).get(voucherCode);
                    boolean validPayment = percent != null && (percent != OnlineStayPolicy.DEPOSIT_PERCENT
                            || payable == null || OnlineStayPolicy.canDeposit(payable));
                    request.setAttribute("voucherError", payable == null);
                    request.setAttribute("consentError", !consent);
                    request.setAttribute("paymentChoiceError", !validPayment);
                    draft.saveContact(submittedFields, contact);
                    if (contact != null && consent && validPayment && payable != null) {
                        bookingId = bookings.confirmOnlineSelection(customerId, draft, percent, voucherCode, payable);
                        session.removeAttribute(OnlineBookingDraft.SESSION_ATTRIBUTE);
                    } else {
                        show(request, response, draft, percent, customerId, offers);
                        return;
                    }
                }
            }
            if (bookingId > 0) {
                if (quoteOnly) {
                    response.sendRedirect(request.getContextPath() + "/payment?bookingId=" + bookingId);
                } else {
                    forwardToPayment(request, response, bookingId);
                }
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
            if ("voucher".equals(ex.getReason())) {
                request.setAttribute("voucherError", true);
            } else if ("equipment".equals(ex.getReason())) {
                request.setAttribute("equipmentError", "Giá thuê hoặc tồn kho vừa thay đổi. Vui lòng chọn lại thiết bị.");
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
            Integer percent, int customerId)
            throws ServletException, IOException {
        List<EquipmentDAO.Offer> offers;
        try {
            offers = new EquipmentDAO().offers(draft.getCheckIn(), draft.getCheckOut());
        } catch (SQLException ex) {
            log("Unable to load equipment options", ex);
            offers = List.of();
            request.setAttribute("equipmentError", "Chưa thể tải danh sách trang thiết bị. Vui lòng thử lại.");
        }
        show(request, response, draft, percent, customerId, offers);
    }

    private void show(HttpServletRequest request, HttpServletResponse response, OnlineBookingDraft draft, Integer percent, int customerId,
            List<EquipmentDAO.Offer> offers) throws ServletException, IOException {
        Map<String, BigDecimal> vouchers = new DiscountDAO().getOnlineVoucherTotals(draft, customerId);
        boolean returning = "GET".equals(request.getMethod()) && draft.getPaymentPercent() != null;
        String selectedVoucher = returning ? draft.getVoucherCode() : voucherCode(request);
        if (returning) {
            percent = draft.getPaymentPercent();
        }
        if (selectedVoucher != null && !vouchers.containsKey(selectedVoucher)) {
            request.setAttribute("voucherError", true);
        }
        BigDecimal payable = selectedVoucher == null ? draft.getTotal()
                : vouchers.getOrDefault(selectedVoucher, draft.getTotal());
        boolean canDeposit = OnlineStayPolicy.canDeposit(payable);
        boolean depositSelected = canDeposit && !Integer.valueOf(OnlineStayPolicy.FULL_PERCENT).equals(percent);
        request.setAttribute("confirmationDraft", draft);
        LocalDateTime now = LocalDateTime.now(ReportPeriod.HOTEL_ZONE);
        request.setAttribute("sameDayAfterCheckIn", draft.getCheckIn().equals(now.toLocalDate())
                && !now.toLocalTime().isBefore(HotelStayHours.CHECK_IN));
        Map<Integer, EquipmentRental> selectedEquipment = BookingEquipmentForm.selectedEquipment(draft);
        request.setAttribute("selectedEquipmentIds", selectedEquipment.keySet());
        request.setAttribute("equipmentOffers", BookingEquipmentForm.forDisplay(offers, selectedEquipment));
        request.setAttribute("confirmationCsrfToken", AuthSupport.token(request.getSession(false)));
        request.setAttribute("canDeposit", canDeposit);
        request.setAttribute("voucherTotals", vouchers);
        request.setAttribute("selectedVoucher", selectedVoucher);
        request.setAttribute("discountAmount", draft.getTotal().subtract(payable));
        request.setAttribute("payableTotal", payable);
        request.setAttribute("selectedPlan", depositSelected ? "deposit" : "transfer");
        BigDecimal due = depositSelected ? OnlineStayPolicy.deposit(payable) : payable;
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
