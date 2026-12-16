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
            session.removeAttribute(MESSAGE);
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
        boolean review = "admin".equals(user.getRole()) && ("waive".equals(action)||"recheck".equals(action));
        if (!review && !("staff".equals(user.getRole()) && ("record".equals(action)||"release".equals(action)))) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        int id = 0;
        String message;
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
                int detail=Integer.parseInt(request.getParameter("detail"));
                if("release".equals(action)){
                    message=operations.releaseVerifiedRoom(id,user.getId(),key,detail,version,
                            "yes".equals(request.getParameter("equipmentReturned")));
                }else{
                    String value=AuthSupport.text(request.getParameter("observed"));
                    operations.recordRoomDeparture(id,detail,user.getId(),key,version,action,
                            AuthSupport.text(request.getParameter("finding")),note,
                            value.isEmpty()?null:LocalDateTime.parse(value),LocalDate.parse(request.getParameter("due")));
                    if (review) {
                        message = "waive".equals(action)
                                ? "Đã duyệt miễn phụ phí trả muộn cho phòng thuộc đơn #" + id + "."
                                : "Đã yêu cầu lễ tân xác minh lại giờ bàn giao của đơn #" + id + ".";
                    } else {
                        message = "Đã lưu xác minh. Phí chỉ ghi khi trả phòng.";
                    }
                }
            } else if ("recheck".equals(action)||"release".equals(action)){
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
            message = "Mã đơn không hợp lệ.";
        } catch (DateTimeParseException ex) {
            message = "Nhập ngày hợp lệ theo dạng dd/mm/yyyy và giờ theo dạng HH:mm.";
        } catch (IllegalArgumentException ex) {
            message = ex.getMessage();
        } catch (SQLException ex) {
            log("Unable to save departure follow-up for booking " + id, ex);
            message = "Chưa xác nhận được kết quả. Tải lại danh sách trước khi thử lại.";
        }
        session.setAttribute(MESSAGE, message);
        response.setStatus(HttpServletResponse.SC_SEE_OTHER);
        response.setHeader("Location", request.getContextPath() + (review ? REVIEW_URL : PATH + (id > 0 ? "#departure-" + id : "")));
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
