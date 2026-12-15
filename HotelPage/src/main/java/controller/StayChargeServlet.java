package controller;

import dao.EquipmentDAO;
import dao.OfflineOperationsDAO;
import dao.StayChargeDAO;
import dao.StayExtensionDAO;
import dao.StayExtensionDAO.Operation;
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
import java.time.format.DateTimeParseException;
import java.util.Map;
import java.util.UUID;
import model.User;
import util.AuthSupport;
import util.ReportPeriod;

@WebServlet("/stay-charges")
public class StayChargeServlet extends HttpServlet {
    private static final String URL = "/stay-charges";
    private static final String MESSAGE = "stayChargeMessage";

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        HttpSession session = request.getSession(false);
        AuthSupport.token(session);
        boolean admin = "admin".equals(user(session).getRole());
        String rawId = text(request, "bookingId");
        try {
            StayChargeDAO dao = new StayChargeDAO();
            request.setAttribute("reviewer", admin);
            boolean exceptions = admin && rawId.isEmpty() && "exceptions".equals(request.getParameter("tab"));
            if (admin && rawId.isEmpty()) {
                request.setAttribute("review", exceptions);
                try {
                    StayExtensionDAO extensions = new StayExtensionDAO();
                    if (exceptions) {
                        java.util.List<Map<String,Object>> pending = extensions.pendingReviews();
                        request.setAttribute("cancelQueue",pending);
                        request.setAttribute("cancelCount",pending.size());
                    } else {
                        request.setAttribute("cancelCount",extensions.pendingCount());
                    }
                } catch (SQLException ex) {
                    log("Unable to load extension finance requests",ex);
                    request.setAttribute("cancelLoadError",true);
                }
                try {
                    request.setAttribute("damageQueue", dao.reviewQueue());
                } catch (SQLException ex) {
                    if (!exceptions) throw ex;
                    log("Unable to load damage count", ex);
                }
                try {
                    request.setAttribute("exceptionQueue", new OfflineOperationsDAO().departureFollowUpQueue(true));
                } catch (SQLException ex) {
                    log("Unable to load departure exceptions", ex);
                    if (exceptions) {
                        response.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
                        request.setAttribute("loadFailed", true);
                    }
                }
                request.setAttribute("queue", request.getAttribute(exceptions ? "exceptionQueue" : "damageQueue"));
            } else {
                int id = Integer.parseInt(rawId);
                Map<String, Object> booking = dao.view(id);
                request.setAttribute("bookingId", id);
                request.setAttribute("stay", booking);
                request.setAttribute("today", ReportPeriod.today());
                if (!admin && Boolean.TRUE.equals(booking.get("inHouse"))) {
                    request.setAttribute("equipment", new EquipmentDAO().search("", null, true));
                }
            }
            request.setAttribute("requestKey", UUID.randomUUID().toString());
            synchronized (session) {
                String messageKey = exceptions ? DepartureFollowUpServlet.MESSAGE : MESSAGE;
                request.setAttribute("message", session.getAttribute(messageKey));
                session.removeAttribute(messageKey);
                if (exceptions && session.getAttribute("extensionDecisionMessage")!=null) {
                    request.setAttribute("message",session.getAttribute("extensionDecisionMessage"));
                    request.setAttribute("stayMessageError",session.getAttribute("extensionDecisionError"));
                    session.removeAttribute("extensionDecisionMessage");
                    session.removeAttribute("extensionDecisionError");
                }
                if (!exceptions && !rawId.isEmpty()) {
                    request.setAttribute("stayMessageError", session.getAttribute(MESSAGE + ":error:" + rawId));
                    request.setAttribute("reviewForm", session.getAttribute(MESSAGE + ":review:" + rawId));
                    session.removeAttribute(MESSAGE + ":error:" + rawId);
                    session.removeAttribute(MESSAGE + ":review:" + rawId);
                }
            }
            request.getRequestDispatcher("/WEB-INF/booking-management/stay-charges.jsp").forward(request, response);
        } catch (NumberFormatException ex) {
            response.sendError(400, "Mã đơn không hợp lệ.");
        } catch (IllegalArgumentException ex) {
            response.sendError(404, ex.getMessage());
        } catch (SQLException ex) {
            log("Unable to load stay charges", ex);
            response.sendError(503, "Chưa tải được phụ phí. Kiểm tra migration stay_charges.sql.");
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        request.setCharacterEncoding("UTF-8");
        if (!AuthSupport.checkCsrf(request, response)) return;
        HttpSession session = request.getSession(false);
        String action = text(request, "action");
        if ("damage_rate".equals(action)) {
            saveDamageRate(request, response, session);
            return;
        }
        boolean cancelDecision="extension_approve_wallet".equals(action) || "extension_reject".equals(action);
        if ("extension_approve".equals(action)) {
            session.setAttribute("extensionDecisionMessage","Quy trình duyệt đã thay đổi. Kiểm tra số tiền trước khi duyệt hoàn vào ví.");
            session.setAttribute("extensionDecisionError",true);
            response.setStatus(HttpServletResponse.SC_SEE_OTHER);
            response.setHeader("Location",request.getContextPath()+URL+"?tab=exceptions#extension-result");
            return;
        }
        if (cancelDecision && !"admin".equals(user(session).getRole())) {
            response.sendError(403);
            return;
        }
        int id = 0;
        String message;
        boolean error = false;
        try {
            id = Integer.parseInt(request.getParameter("bookingId"));
            int actor = user(session).getId();
            String key = request.getParameter("requestKey");
            StayChargeDAO dao = new StayChargeDAO();
            switch (action) {
                case "extension_cancel_now":
                case "extension_reduce":
                case "extension_resend":
                case "extension_approve_wallet":
                case "extension_reject":
                    Operation operation;
                    switch (action) {
                        case "extension_cancel_now": operation=Operation.CANCEL; break;
                        case "extension_reduce": operation=Operation.REDUCE; break;
                        case "extension_resend": operation=Operation.RESEND; break;
                        case "extension_approve_wallet": operation=Operation.APPROVE; break;
                        default: operation=Operation.REJECT;
                    }
                    message = new StayExtensionDAO().process(id,actor,key,Integer.parseInt(text(request,"chargeId")),
                            text(request,"reason"),operation,text(request,"version"),
                            operation==Operation.APPROVE || operation==Operation.CANCEL ? decimal(request,"expectedCredit") : null,
                            operation==Operation.REDUCE || operation==Operation.CANCEL ? decimal(request,"amount") : null);
                    break;
                case "extension_resolved":
                    dao.resolveExtension(id,actor,key,text(request,"reason"));
                    message = "Đã lưu kết quả đối soát.";
                    break;
                case "missed_review":
                    dao.reconcileMissed(id,actor,key,Integer.parseInt(text(request,"room")),
                            decimal(request,"price"),text(request,"reason"));
                    message = "Đã đối soát phòng vắng.";
                    break;
                case "arrival_hold":
                    dao.extendArrival(id,actor,key,Integer.parseInt(text(request,"room")),
                            java.time.LocalDateTime.parse(text(request,"until")),text(request,"reason"));
                    message = "Đã ghi thời hạn giữ phòng.";
                    break;
                case "folio_open":
                    dao.manageFolio(id,actor,key,text(request,"reason"),LocalDate.parse(text(request,"due")));
                    message = "Đã mở hồ sơ tài chính.";
                    break;
                case "dispute":
                    dao.dispute(id,actor,key,Integer.parseInt(text(request,"chargeId")),text(request,"response"));
                    message = "Đã ghi nhận tranh chấp.";
                    break;
                case "service":
                    dao.service(id, actor, key, optionalInt(request, "room"), text(request, "title"),
                            Integer.parseInt(text(request, "quantity")), decimal(request, "price"));
                    message = "Đã ghi khoản dịch vụ.";
                    break;
                case "rental":
                    String[] selected = text(request, "equipment").split(":", -1);
                    if (selected.length != 2) throw new IllegalArgumentException("Chọn thiết bị cần thuê.");
                    dao.rent(id, actor, key, Integer.parseInt(text(request, "room")), Integer.parseInt(selected[0]),
                            Integer.parseInt(text(request, "quantity")), LocalDate.parse(text(request, "start")),
                            LocalDate.parse(text(request, "end")), new BigDecimal(selected[1]));
                    message = "Đã ghi lần thuê bổ sung.";
                    break;
                case "damage":
                    dao.damage(id, actor, key, Integer.parseInt(text(request, "room")),
                            optionalInt(request, "rentedEquipment"), Integer.parseInt(text(request, "quantity")),
                            text(request, "title"), text(request, "note"));
                    message = "Đã gửi sự cố cho quản trị viên xác minh.";
                    break;
                case "damage_tariff":
                    String[] rate = text(request, "rate").split(":", -1);
                    if (rate.length != 2) throw new IllegalArgumentException("Chọn vật dụng theo bảng giá.");
                    dao.postRatedDamage(id, actor, key, Integer.parseInt(text(request, "room")),
                            Integer.parseInt(rate[0]), Integer.parseInt(text(request, "quantity")),
                            new BigDecimal(rate[1]), text(request, "note"), "yes".equals(text(request, "agreed")));
                    message = "Đã gửi mức bồi thường để quản trị viên duyệt.";
                    break;
                case "review":
                    String decision = text(request, "decision");
                    if (!"approve".equals(decision) && !"reject".equals(decision)) {
                        throw new IllegalArgumentException("Chọn cách xử lý sự cố.");
                    }
                    boolean approve = "approve".equals(decision);
                    dao.review(id, actor, key, Integer.parseInt(text(request, "chargeId")), approve,
                            approve ? decimal(request, "price") : BigDecimal.ZERO,
                            text(request, "note"), "yes".equals(text(request, "notified")));
                    message = approve ? "Đã duyệt khoản bồi thường." : "Đã đóng sự cố, không thu phí.";
                    break;
                case "adjust":
                    dao.adjust(id, actor, key, Integer.parseInt(text(request, "chargeId")), decimal(request, "price"),
                            text(request, "note"), "yes".equals(text(request, "release")));
                    message = "Đã cập nhật điều chỉnh.";
                    break;
                case "refund":
                    dao.confirmRefund(id, actor, key, text(request, "method"), text(request, "reference"), decimal(request, "expected"));
                    message = "e_wallet".equals(text(request, "method"))
                            ? "Đã hoàn tiền vào ví khách hàng." : "Đã ghi nhận chi tiền hoàn.";
                    break;
                case "collect":
                    dao.collectAfterCheckout(id, actor, key, text(request, "method"), text(request, "reference"), decimal(request, "expected"));
                    message = "Đã ghi nhận tiền bồi thường đã thu.";
                    break;
                default:
                    throw new IllegalArgumentException("Thao tác không hợp lệ.");
            }
        } catch (NumberFormatException | DateTimeParseException ex) {
            error = true;
            message = "review".equals(action) ? "Chọn sự cố và nhập số tiền bồi thường hợp lệ."
                    : "Kiểm tra số lượng, số tiền và ngày thuê.";
        } catch (IllegalArgumentException ex) {
            error = true;
            message = ex.getMessage();
        } catch (SQLException ex) {
            error = true;
            log("Unable to save stay charge for booking " + id, ex);
            message = "Chưa ghi nhận được thao tác. Tải lại bảng kê để kiểm tra trước khi thử lại.";
        }
        if (id <= 0) {
            response.sendError(400, "Mã đơn không hợp lệ.");
            return;
        }
        if (cancelDecision) {
            session.setAttribute("extensionDecisionMessage",message);
            session.setAttribute("extensionDecisionError",error);
            response.setStatus(HttpServletResponse.SC_SEE_OTHER);
            response.setHeader("Location",request.getContextPath()+URL+"?tab=exceptions#extension-result");
            return;
        }
        session.setAttribute(MESSAGE, message);
        session.setAttribute(MESSAGE + ":error:" + id, error);
        boolean retryReview = error && "review".equals(action);
        if (retryReview) {
            session.setAttribute(MESSAGE + ":review:" + id, Map.of("chargeId", text(request, "chargeId"),
                    "decision", text(request, "decision"), "price", text(request, "price"),
                    "note", text(request, "note"), "notified", text(request, "notified")));
        }
        response.setStatus(HttpServletResponse.SC_SEE_OTHER);
        response.setHeader("Location", request.getContextPath() + URL + "?bookingId=" + id
                + (retryReview ? "#stay-review" : ""));
    }

    private void saveDamageRate(HttpServletRequest request, HttpServletResponse response, HttpSession session)
            throws IOException {
        User actor = user(session);
        if (!"admin".equals(actor.getRole())) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        String message;
        try {
            new StayChargeDAO().saveDamageRate(actor.getId(), optionalInt(request, "rateId"),
                    text(request, "title"), decimal(request, "price"), "yes".equals(text(request, "active")));
            message = "Đã lưu bảng giá bồi thường.";
        } catch (NumberFormatException ex) {
            message = "Kiểm tra mã vật dụng và đơn giá.";
        } catch (IllegalArgumentException ex) {
            message = ex.getMessage();
        } catch (SQLException ex) {
            log("Unable to save damage rate", ex);
            message = "Chưa lưu được giá bồi thường. Tải lại trang và thử lại.";
        }
        session.setAttribute(MESSAGE, message);
        response.setStatus(HttpServletResponse.SC_SEE_OTHER);
        response.setHeader("Location", request.getContextPath() + URL + "#damage-rates");
    }

    private static User user(HttpSession session) {
        return (User) session.getAttribute("loggedUser");
    }

    private static String text(HttpServletRequest request, String name) {
        return AuthSupport.text(request.getParameter(name));
    }

    private static BigDecimal decimal(HttpServletRequest request, String name) {
        return new BigDecimal(text(request, name));
    }

    private static Integer optionalInt(HttpServletRequest request, String name) {
        String input = text(request, name);
        return input.isEmpty() ? null : Integer.valueOf(input);
    }
}
