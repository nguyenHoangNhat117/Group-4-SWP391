package controller;

import dao.OfflineOperationsDAO;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.Map;
import model.User;
import util.AuthSupport;

@WebServlet("/departure-follow-up")
public class DepartureFollowUpServlet extends HttpServlet {
    private static final String PATH = "/departure-follow-up";
    static final String MESSAGE = "departureFollowUpMessage";
    static final String MESSAGE_ERROR = "departureFollowUpError";
    static final String MESSAGE_DETAIL = "departureFollowUpDetail";
    private static final String REVIEW_URL = "/stay-charges?tab=exceptions";
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/uuuu")
            .withResolverStyle(ResolverStyle.STRICT);
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm")
            .withResolverStyle(ResolverStyle.STRICT);

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        HttpSession session = request.getSession(false);
        AuthSupport.token(session);
        boolean review = "admin".equals(((User) session.getAttribute("loggedUser")).getRole());
        if (review) {
            response.sendRedirect(request.getContextPath() + REVIEW_URL);
            return;
        }
        try {
            Map<String, Object> queue = new OfflineOperationsDAO().departureFollowUpQueue(review);
            request.setAttribute("queue", queue);
        } catch (SQLException ex) {
            log("Unable to load departure follow-up", ex);
            response.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
            request.setAttribute("loadFailed", true);
        }
        request.setAttribute("review", review);
        synchronized (session) {
            request.setAttribute("message", session.getAttribute(MESSAGE));
            request.setAttribute("departureError", session.getAttribute(MESSAGE_ERROR));
            request.setAttribute("departureMessageDetail",session.getAttribute(MESSAGE_DETAIL));
            session.removeAttribute(MESSAGE);
            session.removeAttribute(MESSAGE_ERROR);
            session.removeAttribute(MESSAGE_DETAIL);
        }
        request.getRequestDispatcher("/WEB-INF/booking-management/departure-follow-up.jsp").forward(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        request.setCharacterEncoding("UTF-8");
        if (!AuthSupport.checkCsrf(request, response)) {
            return;
        }
        HttpSession session = request.getSession(false);
        User user = (User) session.getAttribute("loggedUser");
        String action = AuthSupport.text(request.getParameter("action"));
        boolean feeReview=java.util.Set.of("fee_defer","fee_assess","fee_waive","fee_no_basis").contains(action);
        boolean review = "admin".equals(user.getRole()) && (feeReview||"waive".equals(action)||"recheck".equals(action)||"verify".equals(action));
        if (!review && !("staff".equals(user.getRole()) && ("record".equals(action)||"release".equals(action)||"stage".equals(action)))) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        int id = 0;
        int detail = 0;
        String message;
        boolean error=false;
        try {
            id = Integer.parseInt(request.getParameter("bookingId"));
            String key = request.getParameter("requestKey");
            String version = AuthSupport.text(request.getParameter("version"));
            if (version.isEmpty()) {
                version = null;
            }
            String note = request.getParameter("note");
            OfflineOperationsDAO operations = new OfflineOperationsDAO();
            if(request.getParameter("detail")!=null){
                detail=Integer.parseInt(request.getParameter("detail"));
                if(feeReview) {
                    String value=AuthSupport.text(request.getParameter("quotedFee"));
                    String policyDay=AuthSupport.text(request.getParameter("feeDay"));
                    operations.reviewDepartureFee(id,detail,user.getId(),key,version,action,note,
                            value.isEmpty()?null:new java.math.BigDecimal(value),LocalDate.parse(AuthSupport.text(request.getParameter("due"))),localTime(request,"nextCheck"),
                            AuthSupport.text(request.getParameter("feeBasis")),localTime(request,"feeObserved"),policyDay.isEmpty()?null:LocalDate.parse(policyDay));
                    message="fee_defer".equals(action)?"Admin đã nhận theo dõi phụ phí. Hoàn tất kiểm tra bàn giao rồi xác nhận trả phòng; khoản phí vẫn chờ xử lý."
                            :"fee_no_basis".equals(action)?"Đã kết thúc xác minh do không đủ căn cứ tính phụ phí. Không miễn hoặc xóa các khoản nợ đã ghi nhận."
                            :"Đã lưu quyết định phụ phí. Kiểm tra bảng quyết toán của đơn.";
                }else if("release".equals(action)){
                    message=operations.releaseVerifiedRoom(id,user.getId(),key,detail,version,
                            "yes".equals(request.getParameter("equipmentReturned")));
                }else if("stage".equals(action)){
                    message=operations.stageVerifiedRoom(id,user.getId(),key,detail,version,
                            "yes".equals(request.getParameter("equipmentReturned")));
                }else{
                    operations.recordRoomDeparture(id,detail,user.getId(),key,version,action,
                            AuthSupport.text(request.getParameter("finding")),note,
                            localTime(request,"observed"),LocalDate.parse(AuthSupport.text(request.getParameter("due"))),
                            AuthSupport.text(request.getParameter("contact")),AuthSupport.text(request.getParameter("roomState")),
                            localTime(request,"checked"),localTime(request,"nextCheck"));
                    if (review) {
                        message = "waive".equals(action)?"Đã duyệt miễn phụ phí trả muộn."
                                : "verify".equals(action)?"Đã xác nhận giờ bàn giao.":"Đã giao lễ tân xác minh lại theo hạn đã chọn.";
                    } else {
                        message = "Đã lưu kết quả xác minh. Tiếp tục theo dõi hoặc kiểm tra bàn giao theo tình trạng phòng.";
                    }
                }
            } else if ("recheck".equals(action)||"release".equals(action)||"stage".equals(action)||"verify".equals(action)){
                throw new IllegalArgumentException("Chọn phòng cần xử lý.");
            } else if (review) {
                operations.reviewUnverifiedDeparture(id, user.getId(), key, version, note);
                message = "Đã duyệt bỏ phụ phí trả muộn cho đơn #" + id + ".";
            } else {
                String finding = AuthSupport.text(request.getParameter("finding"));
                LocalDateTime observedTime = "vacant_verified".equals(finding) || "vacant_unknown".equals(finding)
                        ? observedTime(request) : null;
                operations.recordDepartureFollowUp(id, user.getId(), key, version, finding, note,
                        "vacant_verified".equals(finding) ? observedTime : null,
                        "vacant_unknown".equals(finding) ? observedTime : null);
                message = "Đã lưu kết quả xác minh cho đơn #" + id + ".";
            }
        } catch (NumberFormatException ex) {
            error=true;
            message = "Mã đơn không hợp lệ.";
        } catch (DateTimeParseException ex) {
            error=true;
            message = "Nhập ngày và giờ hợp lệ.";
        } catch (IllegalArgumentException ex) {
            error=true;
            message = ex.getMessage();
        } catch (SQLException ex) {
            error=true;
            log("Unable to save departure follow-up for booking " + id, ex);
            message = "Chưa xác nhận được kết quả. Tải lại danh sách trước khi thử lại.";
        }
        session.setAttribute(MESSAGE, message);
        session.setAttribute(MESSAGE_ERROR,error);
        if(!review&&detail>0) session.setAttribute(MESSAGE_DETAIL,detail);
        response.setStatus(HttpServletResponse.SC_SEE_OTHER);
        response.setHeader("Location", request.getContextPath() + (review ? REVIEW_URL : PATH + (detail > 0 ? "#room-departure-" + detail : id > 0 ? "#departure-" + id : "")));
    }

    private static LocalDateTime localTime(HttpServletRequest request,String name) {
        String value=AuthSupport.text(request.getParameter(name));
        return value.isEmpty()?null:LocalDateTime.parse(value);
    }

    private static LocalDateTime observedTime(HttpServletRequest request) {
        String date = request.getParameter("verifiedDate");
        String time = request.getParameter("verifiedTime");
        if (date == null && time == null) {
            String previousValue = AuthSupport.text(request.getParameter("verifiedHandover"));
            return previousValue.isEmpty() ? null : LocalDateTime.parse(previousValue);
        }
        return LocalDateTime.of(LocalDate.parse(AuthSupport.text(date), DATE),
                LocalTime.parse(AuthSupport.text(time), TIME));
    }
}
