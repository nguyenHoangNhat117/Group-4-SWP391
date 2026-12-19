package controller;

import dao.RoomOperationsDAO;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Arrays;
import java.util.List;
import model.User;
import util.AuthSupport;
import util.ReportPeriod;

@WebServlet("/room-operations")
public class RoomOperationsServlet extends HttpServlet {
    private static final String VIEW="/WEB-INF/booking-management/room-operations.jsp";

    @Override
    protected void doGet(HttpServletRequest r,HttpServletResponse s) throws IOException,ServletException {
        AuthSupport.noStore(s);
        User user=(User)r.getSession(false).getAttribute("loggedUser");
        boolean admin="admin".equals(user.getRole());
        AuthSupport.token(r.getSession(false));
        RoomOperationsDAO dao=new RoomOperationsDAO();
        try {
            Integer booking=optional(r,"bookingId");
            Integer task=optional(r,"task");
            LocalDate date=r.getParameter("date")==null?ReportPeriod.today():LocalDate.parse(r.getParameter("date"));
            boolean history=admin||"history".equals(r.getParameter("view"));
            r.setAttribute("history",history);
            r.setAttribute("operationDate",date.toString());
            r.setAttribute("bookingFilter",booking);
            if(task!=null) {
                r.setAttribute("report",dao.report(task,admin));
            } else {
                if(booking!=null&&!admin&&!history) dao.prepare(booking,user.getId());
                r.setAttribute("workspace",dao.page(booking,date,history));
            }
            r.setAttribute("notice",r.getSession(false).getAttribute("roomOperationNotice"));
            r.getSession(false).removeAttribute("roomOperationNotice");
            r.getRequestDispatcher(VIEW).forward(r,s);
        } catch(IllegalArgumentException|java.time.DateTimeException ex) {
            s.sendError(400,ex.getMessage());
        } catch(SQLException ex) {
            log("Unable to load room operations",ex);
            s.sendError(503,"Không tải được công việc dọn phòng. Kiểm tra migration room_operations_v2.sql.");
        }
    }

    @Override
    protected void doPost(HttpServletRequest r,HttpServletResponse s) throws IOException {
        r.setCharacterEncoding("UTF-8");
        User user=ReceptionAccess.staff(r,s);
        if(user==null||!AuthSupport.checkCsrf(r,s)) return;
        RoomOperationsDAO dao=new RoomOperationsDAO();
        String action=AuthSupport.text(r.getParameter("action"));
        String destination="/room-operations";
        String notice;
        boolean error=false;
        try {
            switch(action) {
                case "schedule":
                case "extra":
                    String[] selected=r.getParameterValues("floor");
                    List<Integer> floors=selected==null?List.of():Arrays.stream(selected).map(Integer::parseInt).distinct().collect(java.util.stream.Collectors.toList());
                    dao.schedule(user.getId(),floors,LocalTime.parse(r.getParameter("start")),LocalTime.parse(r.getParameter("end")),
                            "extra".equals(action),LocalDate.parse(r.getParameter("date")),optional(r,"roomNumber"));
                    notice="Đã lưu lịch dọn phòng.";
                    break;
                case "save":
                    int task=required(r,"task");
                    destination+="?task="+task;
                    dao.save(user.getId(),task,AuthSupport.text(r.getParameter("version")),r.getParameterMap());
                    notice="Đã xác nhận báo cáo. Khoản bồi thường phát sinh, nếu có, đã được ghi vào đơn.";
                    break;
                case "maintenance":
                    int cleaningTask=required(r,"task");
                    destination+="?task="+cleaningTask;
                    dao.recordMaintenance(user.getId(),cleaningTask,required(r,"equipment"),required(r,"affected"),
                            AuthSupport.text(r.getParameter("condition")),AuthSupport.text(r.getParameter("maintenanceNote")),
                            AuthSupport.text(r.getParameter("equipmentVersion")));
                    notice="Đã ghi nhận sự cố sau trả phòng. Phòng chưa thể đón khách mới.";
                    break;
                case "reschedule":
                case "skip":
                    int deferred=required(r,"task");
                    destination+="?task="+deferred;
                    boolean skip="skip".equals(action);
                    dao.reschedule(user.getId(),deferred,AuthSupport.text(r.getParameter("version")),
                            skip?null:LocalTime.parse(r.getParameter("start")),skip?null:LocalTime.parse(r.getParameter("end")),
                            AuthSupport.text(r.getParameter("scheduleNote")),skip);
                    notice="Đã lưu tình trạng lịch dọn phòng.";
                    break;
                case "recover":
                    int recoveryTask=required(r,"task");
                    destination+="?task="+recoveryTask;
                    dao.recover(user.getId(),recoveryTask,required(r,"supply"),required(r,"quantity"),
                            AuthSupport.text(r.getParameter("recoveryNote")),AuthSupport.text(r.getParameter("recoveryKey")));
                    notice="Đã điều chỉnh khoản bồi thường đồ dùng tìm lại.";
                    break;
                case "escalate":
                    int issueTask=required(r,"task");
                    destination+="?task="+required(r,"back");
                    dao.escalate(user.getId(),issueTask,required(r,"equipment"),required(r,"quantity"),
                            AuthSupport.text(r.getParameter("escalationNote")));
                    notice="Đã cập nhật mức hư hại. Hệ thống chỉ ghi nhận phần bồi thường chênh lệch.";
                    break;
                case "resolve":
                    int report=required(r,"task");
                    destination+="?task="+required(r,"back");
                    dao.resolve(user.getId(),report,required(r,"equipment"),AuthSupport.text(r.getParameter("condition")),AuthSupport.text(r.getParameter("resolution")));
                    notice="Đã ghi nhận sửa chữa hoặc thay thế thiết bị.";
                    break;
                default: throw new IllegalArgumentException("Thao tác không hợp lệ.");
            }
        } catch(IllegalArgumentException|java.time.DateTimeException ex) {
            error=true;
            notice=ex.getMessage();
        } catch(SQLException ex) {
            error=true;
            log("Unable to save room operations",ex);
            notice="Không lưu được báo cáo. Tải lại để kiểm tra trước khi thử lại.";
        }
        r.getSession(false).setAttribute("roomOperationNotice",java.util.Map.of("text",notice,"error",error));
        s.setStatus(303);
        s.setHeader("Location",r.getContextPath()+destination);
    }

    private static Integer optional(HttpServletRequest r,String key) {
        String value=r.getParameter(key);
        return value==null||value.isBlank()?null:required(r,key);
    }

    private static int required(HttpServletRequest r,String key) {
        int id=Integer.parseInt(r.getParameter(key));
        if(id<=0) throw new IllegalArgumentException("Mã không hợp lệ.");
        return id;
    }
}
