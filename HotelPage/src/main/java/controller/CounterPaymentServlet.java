package controller;

import dao.OfflineBookingDAO;
import dao.OfflineOperationsDAO;
import dao.RoomEquipmentDAO;
import dao.CounterQrDAO;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.*;
import model.User;
import util.AuthSupport;
import util.OnlinePaymentConfig;

@WebServlet("/counter-payment")
public class CounterPaymentServlet extends HttpServlet {

    private static final String KEY = "uc09CounterQuotes";

    @Override
    protected void doGet(HttpServletRequest r, HttpServletResponse s) throws ServletException, IOException {
        if (ReceptionAccess.staff(r, s) == null) {
            return;
        }
        AuthSupport.noStore(s);
        try {
            int id = positive(r.getParameter("bookingId"));
            CounterQrDAO qr = new CounterQrDAO();
            if ("qr".equals(r.getParameter("view")) || "qr-status".equals(r.getParameter("view"))) {
                showQr(r, s, id, qr);
                return;
            }
            Map<String, Object> summary = new OfflineBookingDAO().counterSummary(id);
            prepareCounter(r, id, summary);
            if (("confirmed".equals(summary.get("status")) || "checked_in".equals(summary.get("status"))) && r.getAttribute("activeQr") == null) {
                r.setAttribute("checkInCustomer", new OfflineOperationsDAO().checkInCustomer(id));
            }
            r.getRequestDispatcher("/WEB-INF/booking-management/counter-payment.jsp").forward(r, s);
        } catch (IllegalArgumentException ex) {
            s.sendError(400, ex.getMessage());
        } catch (SQLException ex) {
            log("Counter read failed", ex);
            s.sendError(503, "Không thể tải hồ sơ tại quầy. Kiểm tra database và migration counter_qr.sql.");
        }
    }

    static void prepareCounter(HttpServletRequest r, int id) throws SQLException {
        prepareCounter(r, id, new OfflineBookingDAO().counterSummary(id));
    }

    private static void prepareCounter(HttpServletRequest r, int id, Map<String, Object> summary) throws SQLException {
        Map<String, Object> activeQr = new CounterQrDAO().active(id);
        if (activeQr != null && Boolean.TRUE.equals(summary.get("offline"))
                && "pending".equals(summary.get("status"))) {
            BigDecimal quotedPayable = (BigDecimal) activeQr.get("Payable");
            BigDecimal paid = (BigDecimal) summary.get("paid");
            summary.put("payable", quotedPayable);
            summary.put("remaining", quotedPayable.subtract(paid).max(BigDecimal.ZERO));
            summary.remove("promotionError");
        }
        r.setAttribute("activeQr", activeQr);
        r.setAttribute("qrConfigured", OnlinePaymentConfig.payosConfigured()
                && OnlinePaymentConfig.callbacksConfigured());
        String token = UUID.randomUUID().toString();
        Map<String, Object> saved = new LinkedHashMap<>(summary);
        saved.put("createdAt", System.currentTimeMillis());
        synchronized (r.getSession(false)) {
            Map<String, Map<String, Object>> quotes = quotes(r.getSession(false));
            quotes.values().removeIf(q -> System.currentTimeMillis() - (Long) q.get("createdAt") > 30 * 60 * 1000L);
            while (quotes.size() >= 20) {
                quotes.remove(quotes.keySet().iterator().next());
            }
            quotes.put(token, saved);
        }
        r.setAttribute("summary", summary);
        OfflineOperationsDAO operations = new OfflineOperationsDAO();
        r.setAttribute("operations", operations.operations(id));
        r.setAttribute("equipmentInspections", new RoomEquipmentDAO().inspections(id));
        dao.RoomOperationsDAO roomOps = new dao.RoomOperationsDAO();
        boolean roomOperationsEnabled = roomOps.enabled() && !Boolean.TRUE.equals(summary.get("legacyOnline"));
        r.setAttribute("roomOperationsEnabled",roomOperationsEnabled);
        if (roomOperationsEnabled) r.setAttribute("roomReadiness",roomOps.readiness(id));
        if (!"pending".equals(summary.get("status")) && !"cancelled".equals(summary.get("status")))
            r.setAttribute("checkoutBreakdown",new dao.StayChargeDAO().checkoutBreakdown(id,(BigDecimal)summary.get("payable"),(BigDecimal)summary.get("paid")));
        if ("checked_in".equals(summary.get("status")) && !Boolean.TRUE.equals(summary.get("legacyOnline"))) {
            try {
                r.setAttribute("lateCheckout", operations.lateCheckoutView(id));
            } catch (SQLException ex) {
                r.getServletContext().log("Unable to load late checkout for booking " + id, ex);
                r.setAttribute("lateCheckout", Map.of("unavailable", true));
            }
        }
        r.setAttribute("paymentKey", token);
        synchronized (r.getSession(false)) {
            for (String notice : List.of("equipmentInspectionNotice", "roomReturnNotice")) {
                String key = notice + ":" + id;
                r.setAttribute(notice, r.getSession(false).getAttribute(key));
                r.getSession(false).removeAttribute(key);
            }
            r.setAttribute("operationMessage", r.getSession(false).getAttribute("offlineMessage:" + id));
            r.getSession(false).removeAttribute("offlineMessage:" + id);
            r.setAttribute("inspectionDraft", r.getSession(false).getAttribute("inspectionDraft:" + id));
            r.getSession(false).removeAttribute("inspectionDraft:" + id);
            r.setAttribute("lateCheckoutPreview", r.getSession(false).getAttribute("lateCheckoutPreview:" + id));
            r.setAttribute("lateCheckoutMessage", r.getSession(false).getAttribute("lateCheckoutMessage:" + id));
            r.getSession(false).removeAttribute("lateCheckoutMessage:" + id);
        }
    }

    private static String bookingDetail(int id) {
        return "/booking-management?view=detail&id=" + id + "#booking-actions";
    }

    @Override
    protected void doPost(HttpServletRequest r, HttpServletResponse s) throws IOException, ServletException {
        r.setCharacterEncoding("UTF-8");
        User actor = ReceptionAccess.staff(r, s);
        if (actor == null || !AuthSupport.checkCsrf(r, s)) {
            return;
        }
        String key = r.getParameter("paymentKey");
        Map<String, Object> quote;
        synchronized (r.getSession(false)) {
            quote = quotes(r.getSession(false)).get(key);
        }
        if (quote == null || System.currentTimeMillis() - (Long) quote.get("createdAt") > 30 * 60 * 1000L) {
            s.sendError(409, "Màn thao tác đã hết hạn. Mở lại từ chi tiết booking.");
            return;
        }
        int id = (Integer) quote.get("bookingId");
        String action = AuthSupport.text(r.getParameter("action"));
        boolean lateCheckout = action.startsWith("late_checkout_");
        boolean inspection = "inspect_equipment".equals(action);
        boolean roomReturn = "return_rooms".equals(action);
        boolean guestDialog = "update_arrived_guests".equals(action) && "dialog".equals(r.getHeader("X-Guest-Preview"));
        String messageKey = (lateCheckout ? "lateCheckoutMessage:" : "offlineMessage:") + id;
        String previewKey = "lateCheckoutPreview:" + id;
        try {
            if (!"qr".equals(action) && new CounterQrDAO().active(id) != null) {
                throw new IllegalArgumentException("QR đang chờ đối soát. Mở lại QR để kiểm tra trước khi thao tác.");
            }
            OfflineOperationsDAO ops = new OfflineOperationsDAO();
            String successMessage = "Đã ghi nhận thao tác thành công.";
            switch (action) {
                case "":
                case "pay":
                    String method = AuthSupport.text(r.getParameter("method"));
                    BigDecimal quotedPaid = (BigDecimal) quote.get("paid");
                    BigDecimal quotedTotal = (BigDecimal) quote.get("total");
                    BigDecimal quotedPayable = (BigDecimal) quote.get("payable");
                    if ("bank_transfer".equals(method)) {
                        ops.confirmOnlineBalanceTransfer(id, actor.getId(), key, quotedPaid, quotedTotal, quotedPayable);
                        successMessage = "Đã ghi nhận khoản thu chuyển khoản tại quầy.";
                    } else {
                        ops.pay(id, actor.getId(), method, positive(r.getParameter("percent")), key,
                                quotedPaid, quotedTotal, quotedPayable, r.getParameter("reference"));
                    }
                    break;
                case "qr": {
                    CounterQrDAO qr = new CounterQrDAO();
                    long order = qr.start(id, actor.getId(), key, positive(r.getParameter("percent")),
                            (BigDecimal) quote.get("paid"), (BigDecimal) quote.get("total"), (BigDecimal) quote.get("payable"));
                    try {
                        qr.ensureLink(order);
                    } catch (InterruptedException ex) {
                        Thread.currentThread().interrupt();
                    } catch (Exception ex) {
                        log("QR create result requires reconciliation; order=" + order, ex);
                    }
                    s.setStatus(303);
                    s.setHeader("Location", r.getContextPath() + "/counter-payment?bookingId=" + id + "&view=qr&orderCode=" + order);
                    return;
                }
                case "promotion":
                    new OfflineBookingDAO().changePending(actor.getId(), id, r.getParameter("promotionCode"), false);
                    break;
                case "cancel":
                    ops.cancel(id, actor.getId(), key, r.getParameter("reason"));
                    break;
                case "check_in": {
                    String message;
                    boolean checkedIn = false;
                    try {
                        ops.checkIn(id, actor.getId(), key, "yes".equals(r.getParameter("identityVerified")),
                                r.getParameterMap());
                        checkedIn = true;
                        message = "Đã nhận phòng thành công. Mở công việc của đơn để xác nhận cấp đồ dùng ban đầu.";
                    } catch (dao.GuestFees.Preview preview) { throw preview;
                    } catch (IllegalArgumentException ex) {
                        message = ex.getMessage();
                    } catch (SQLException ex) {
                        log("Không thể nhận phòng cho đơn " + id, ex);
                        message = "Chưa xác nhận được nhận phòng. Mở lại đơn và kiểm tra trạng thái trước khi thử lại.";
                    }
                    r.getSession(false).setAttribute("offlineMessage:" + id, message);
                    s.setStatus(HttpServletResponse.SC_SEE_OTHER);
                    boolean currentOnline = !Boolean.TRUE.equals(quote.get("offline"))
                            && !Boolean.TRUE.equals(quote.get("legacyOnline"));
                    String destination = checkedIn && currentOnline ? bookingDetail(id) : "/counter-payment?bookingId=" + id;
                    s.setHeader("Location", r.getContextPath() + destination);
                    return;
                }
                case "update_arrived_guests":
                    ops.updateArrivedGuests(id, actor.getId(), key,
                            "yes".equals(r.getParameter("identityVerified")), r.getParameterMap());
                    successMessage = "Đã cập nhật khách. Kiểm tra yêu cầu cấp thêm hoặc thu hồi đồ dùng trong công việc của đơn.";
                    break;
                case "late_checkout_preview":
                    r.getSession(false).removeAttribute(previewKey);
                    r.getSession(false).setAttribute(previewKey, ops.quoteLateCheckout(id, actor.getId(),
                            lateCheckoutTime(r)));
                    successMessage = null;
                    break;
                case "late_checkout_approve":
                    Object storedPreview = r.getSession(false).getAttribute(previewKey);
                    LocalTime requested = lateCheckoutTime(r);
                    if (!(storedPreview instanceof Map) || !requested.equals(((Map<?, ?>) storedPreview).get("time"))) {
                        throw new IllegalArgumentException("Vui lòng xem phí dự kiến trước khi duyệt giờ trả muộn.");
                    }
                    Map<?, ?> preview = (Map<?, ?>) storedPreview;
                    r.getSession(false).removeAttribute(previewKey);
                    ops.approveLateCheckout(id, actor.getId(), actionKey(key, action),
                            (LocalDate) preview.get("date"), requested, (BigDecimal) preview.get("fee"));
                    successMessage = "Đã duyệt giờ trả phòng muộn.";
                    break;
                case "late_checkout_handover":
                    BigDecimal fee = ops.recordLateCheckoutHandover(id, actor.getId(), actionKey(key, action),
                            r.getParameter("actualHandover"), r.getParameter("handoverReason"));
                    r.getSession(false).removeAttribute(previewKey);
                    successMessage = "Đã ghi nhận giờ bàn giao. Phụ phí: " + fee.toPlainString() + " VND.";
                    break;
                case "inspect_equipment":
                    new RoomEquipmentDAO().inspect(id, positive(r.getParameter("detailId")), actor.getId(), inspectionResults(r), remainingSupplies(r));
                    successMessage = "Đã gửi báo cáo bàn giao và ghi nhận phí đồ dùng (nếu có).";
                    break;
                case "return_rooms":
                    successMessage = ops.returnRooms(id, actor.getId(), actionKey(key, action),
                            r.getParameterValues("returnRoom"), "yes".equals(r.getParameter("earlyCheckoutAccepted")),
                            "yes".equals(r.getParameter("equipmentReturned")),
                            r.getParameter("actualHandover"), r.getParameter("handoverReason"));
                    break;
                case "check_out":
                    ops.checkOut(id, actor.getId(), key, "yes".equals(r.getParameter("earlyCheckoutAccepted")));
                    break;
                case "complete":
                    ops.complete(id, actor.getId(), actionKey(key, action));
                    successMessage = "Đã hoàn tất hồ sơ lưu trú.";
                    break;
                case "clean":
                    int room = positive(r.getParameter("roomNumber"));
                    ops.clean(id, actor.getId(), actionKey(key, action + ":" + room), room);
                    successMessage = "Đã xác nhận dọn và kiểm tra phòng #" + room + ".";
                    break;
                case "charge":
                    ops.charge(id, actor.getId(), key, r.getParameter("description"), new BigDecimal(AuthSupport.text(r.getParameter("amount"))));
                    break;
                case "refund":
                    ops.refund(id, actor.getId(), key, AuthSupport.text(r.getParameter("method")), r.getParameter("reference"));
                    break;
                default:
                    throw new IllegalArgumentException("Thao tác không hợp lệ.");
            }
            if (successMessage != null) {
                putNotice(r, messageKey, id, inspection, roomReturn, successMessage, false);
            }
        } catch (dao.GuestFees.Preview preview) {
            if (guestDialog) {
                writeGuestResult(s, preview.receipt);
                return;
            }
            r.setAttribute("feeText",preview.getMessage());
            r.setAttribute("feeSignature",preview.fingerprint);
            r.setAttribute("feeBack",r.getContextPath()+("check_in".equals(action)?"/counter-payment?bookingId="+id:bookingDetail(id)));
            r.getRequestDispatcher("/WEB-INF/booking-management/guest-preview.jsp").forward(r,s);
            return;
        } catch (IllegalArgumentException ex) {
            String message = ex instanceof NumberFormatException && inspection
                    ? "Số lượng và mức đề xuất phải là số hợp lệ." : ex.getMessage();
            putNotice(r, messageKey, id, inspection, roomReturn, message, true);
        } catch (SQLException ex) {
            log("Counter write failed; bookingId=" + id, ex);
            String message = ex.getErrorCode() == 2601 || ex.getErrorCode() == 2627
                    ? "Mã giao dịch đã được ghi nhận. Kiểm tra lịch sử trước khi thu/hoàn lại."
                    : "Không xác nhận được kết quả. Database có thể đang bận; tải lại và kiểm tra lịch sử trước khi thử lại.";
            putNotice(r, messageKey, id, inspection, roomReturn, message, true);
        }
        boolean legacyArrivals = Boolean.TRUE.equals(quote.get("legacyOnline")) && "update_arrived_guests".equals(action);
        String destination = Boolean.TRUE.equals(quote.get("offline")) || legacyArrivals
                ? "/counter-payment?bookingId=" + id : bookingDetail(id);
        if (lateCheckout) {
            destination = destination.replace("#booking-actions", "") + "#late-checkout";
        } else if (inspection) {
            destination = destination.replace("#booking-actions", "") + "#equipment-inspection";
        } else if (roomReturn && r.getSession(false).getAttribute("roomReturnNotice:" + id) instanceof Map
                && Boolean.TRUE.equals(((Map<?, ?>) r.getSession(false).getAttribute("roomReturnNotice:" + id)).get("error"))) {
            destination = destination.replace("#booking-actions", "") + "#room-returns";
        }
        if (guestDialog) {
            writeGuestResult(s, Map.of("redirect", r.getContextPath() + destination));
            return;
        }
        s.setStatus(303);
        s.setHeader("Location", r.getContextPath() + destination);
    }

    private static void writeGuestResult(HttpServletResponse response, Map<String,Object> data) throws IOException {
        response.setContentType("application/json;charset=UTF-8");
        response.setHeader("Cache-Control","no-store");
        new com.fasterxml.jackson.databind.ObjectMapper().writeValue(response.getWriter(), data);
    }

    private static void putNotice(HttpServletRequest request, String key, int booking,
            boolean inspection, boolean roomReturn, String message, boolean error) {
        HttpSession session = request.getSession(false);
        if (inspection || roomReturn) {
            session.setAttribute((inspection ? "equipmentInspectionNotice:" : "roomReturnNotice:") + booking,
                    Map.of("message", message == null ? "Kiểm tra lại thông tin đã nhập." : message, "error", error));
            if (!inspection) session.setAttribute(key, message);
            if (inspection && error) {
                Map<String, String> draft = new HashMap<>();
                draft.put("detailId", AuthSupport.text(request.getParameter("detailId")));
                request.getParameterMap().forEach((name, values) -> {
                    if (name.matches("(condition|affected|proposal|note|remaining)-[1-9][0-9]{0,9}") && values.length == 1) {
                        String value = values[0];
                        draft.put(name, value.substring(0, Math.min(value.length(), 250)));
                    }
                });
                session.setAttribute("inspectionDraft:" + booking, draft);
            }
        } else {
            session.setAttribute(key, message);
        }
    }

    private Map<Integer,Integer> remainingSupplies(HttpServletRequest request) {
        Map<Integer,Integer> counts = new TreeMap<>();
        request.getParameterMap().forEach((name,values) -> {
            if (!name.startsWith("remaining-")) return;
            if (values.length != 1 || !values[0].matches("[0-9]{1,4}"))
                throw new IllegalArgumentException("Nhập số lượng còn lại bằng số nguyên không âm.");
            counts.put(positive(name.substring("remaining-".length())), Integer.parseInt(values[0]));
        });
        return counts;
    }

    private Map<Integer, RoomEquipmentDAO.InspectionResult> inspectionResults(HttpServletRequest request) {
        Map<Integer, RoomEquipmentDAO.InspectionResult> results = new TreeMap<>();
        request.getParameterMap().forEach((name, values) -> {
            if (!name.startsWith("condition-")) return;
            if (values.length != 1) throw new IllegalArgumentException("Tình trạng thiết bị không hợp lệ.");
            int equipment = positive(name.substring("condition-".length()));
            String condition = values[0];
            boolean partial = "partial".equals(condition);
            boolean damage = partial || "lost".equals(condition);
            String quantity = damage ? AuthSupport.text(request.getParameter("affected-" + equipment)) : "";
            String price = partial ? AuthSupport.text(request.getParameter("proposal-" + equipment)) : "";
            String cap = AuthSupport.text(request.getParameter("cap-" + equipment));
            if (!quantity.isEmpty() && !quantity.matches("[1-9][0-9]{0,3}")) {
                throw new IllegalArgumentException("Số chiếc hư hoặc mất phải là số nguyên từ 1 trở lên.");
            }
            if (!price.isEmpty() && !price.matches("[0-9]{1,10}|[0-9]{1,3}(?:\\.[0-9]{3}){1,3}")) {
                throw new IllegalArgumentException("Nhập số tiền nguyên đồng, ví dụ 10.000 ₫.");
            }
            results.put(equipment, new RoomEquipmentDAO.InspectionResult(condition, quantity.isEmpty() ? 0 : Integer.parseInt(quantity),
                    price.isEmpty() ? null : new BigDecimal(price.replace(".", "")), cap.isEmpty() ? null : new BigDecimal(cap),
                    AuthSupport.text(request.getParameter("note-" + equipment))));
        });
        return results;
    }

    private static LocalTime lateCheckoutTime(HttpServletRequest request) {
        try {
            return LocalTime.parse(AuthSupport.text(request.getParameter("late-checkout-time")));
        } catch (DateTimeParseException ex) {
            throw new IllegalArgumentException("Chọn giờ trả muộn hợp lệ.");
        }
    }

    private static String actionKey(String paymentKey, String action) {
        return UUID.nameUUIDFromBytes((paymentKey + ":" + action).getBytes(StandardCharsets.UTF_8)).toString();
    }

    private void showQr(HttpServletRequest r, HttpServletResponse s, int booking, CounterQrDAO dao)
            throws SQLException, ServletException, IOException {
        long code;
        try {
            code = Long.parseLong(r.getParameter("orderCode"));
        } catch (RuntimeException ex) {
            throw new IllegalArgumentException("Mã QR không hợp lệ.");
        }
        Map<String, Object> q = dao.find(code);
        if (q == null || ((Number) q.get("BookingID")).intValue() != booking) {
            s.sendError(404);
            return;
        }
        boolean available = true;
        if (!Arrays.asList("paid", "rejected").contains(q.get("State"))) {
            try {
                dao.reconcile(code);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                available = false;
            } catch (Exception ex) {
                available = false;
                log("Unable to reconcile counter QR " + code, ex);
            }
            q = dao.find(code);
        }
        if ("qr-status".equals(r.getParameter("view"))) {
            s.setContentType("text/plain;charset=UTF-8");
            s.getWriter().write(available ? (String) q.get("State") : "unavailable");
            return;
        }
        r.setAttribute("qr", q);
        r.setAttribute("qrAvailable", available);
        r.setAttribute("counterBackUrl", r.getContextPath() + (q.get("CreatedByUserID") == null
                ? bookingDetail(booking) : "/counter-payment?bookingId=" + booking));
        r.getRequestDispatcher("/WEB-INF/booking-management/counter-qr.jsp").forward(r, s);
    }

    private int positive(String raw) {
        try {
            int id = Integer.parseInt(raw);
            if (id > 0) {
                return id;
            }
        } catch (NumberFormatException ignored) {
        }
        throw new IllegalArgumentException("Nhập số nguyên dương hợp lệ.");
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Map<String, Object>> quotes(HttpSession session) {
        Object saved = session.getAttribute(KEY);
        if (saved instanceof Map) {
            return (Map<String, Map<String, Object>>) saved;
        }
        Map<String, Map<String, Object>> data = new LinkedHashMap<>();
        session.setAttribute(KEY, data);
        return data;
    }
}
