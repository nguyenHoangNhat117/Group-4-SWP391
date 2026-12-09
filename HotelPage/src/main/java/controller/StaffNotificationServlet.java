package controller;

import dao.NotificationDAO;
import dao.NotificationDAO.ManualWriteException;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import model.StaffNotification;
import model.User;
import util.AuthSupport;
import util.StaffNotificationTemplates;

/** Manual staff messages only; automatic event and Customer inbox flows stay separate. */
@WebServlet(name = "StaffNotificationServlet", urlPatterns = {"/staff/notifications"})
public class StaffNotificationServlet extends HttpServlet {
    private static final int PAGE_SIZE = 10;
    private final NotificationDAO notifications;

    public StaffNotificationServlet() { this(new NotificationDAO()); }
    public StaffNotificationServlet(NotificationDAO notifications) { this.notifications = notifications; }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        AuthSupport.noStore(resp);
        User staff = staff(req, resp);
        if (staff == null) return;
        req.setAttribute("csrfToken", AuthSupport.token(req.getSession(false)));
        try {
            String view = text(req.getParameter("view"));
            if (view.isEmpty() || "list".equals(view)) {
                showList(req, resp, staff.getId());
            } else if ("create".equals(view)) {
                req.setAttribute("draftCategory", "general");
                req.setAttribute("requestKey", UUID.randomUUID().toString());
                req.setAttribute("selectedRecipients", new TreeSet<Integer>());
                showForm(req, resp);
            } else if ("detail".equals(view) || "edit".equals(view)) {
                StaffNotification item = notifications.findManual(staff.getId(), id(req.getParameter("id")));
                if (item == null) { resp.sendError(404, "Không tìm thấy thông báo thủ công của bạn."); return; }
                req.setAttribute("staffNotification", item);
                if ("edit".equals(view)) {
                    if (!item.isDraft()) { resp.sendError(409, "Chỉ chỉnh sửa được bản nháp."); return; }
                    req.setAttribute("draftCategory", item.getCategory());
                    req.setAttribute("draftTitle", item.getTitle());
                    req.setAttribute("draftBody", item.getBody());
                    req.setAttribute("draftVersion", item.getVersion());
                    req.setAttribute("selectedRecipients", item.getRecipientIds());
                    showForm(req, resp);
                } else {
                    req.setAttribute("notice", notice(req.getParameter("result")));
                    req.getRequestDispatcher("/WEB-INF/staff-notification/detail.jsp").forward(req, resp);
                }
            } else resp.sendError(404);
        } catch (IllegalArgumentException ex) {
            resp.sendError(400, "Bộ lọc, trang hoặc mã thông báo không hợp lệ.");
        } catch (SQLException ex) {
            unavailable(req, resp, ex);
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        req.setCharacterEncoding("UTF-8");
        AuthSupport.noStore(resp);
        User staff = staff(req, resp);
        if (staff == null || !AuthSupport.checkCsrf(req, resp)) return;
        String action = text(req.getParameter("action"));
        try {
            if ("create".equals(action) || "update".equals(action)) {
                String category = text(req.getParameter("category"));
                String title = text(req.getParameter("title"));
                String body = text(req.getParameter("body"));
                String audience = text(req.getParameter("audience"));
                if (!"all".equals(audience) && !"selected".equals(audience)) throw new IllegalArgumentException("Invalid audience");
                Set<Integer> recipients = recipients(req);
                long notificationId;
                if ("create".equals(action)) {
                    notificationId = notifications.createManualDraft(staff.getId(), text(req.getParameter("requestKey")),
                            category, title, body, "all".equals(audience), recipients);
                } else {
                    notificationId = id(req.getParameter("id"));
                    notifications.updateManualDraft(staff.getId(), notificationId, text(req.getParameter("version")),
                            category, title, body, "all".equals(audience), recipients);
                }
                redirect(req, resp, "?view=detail&id=" + notificationId + "&result=saved");
            } else {
                long notificationId = id(req.getParameter("id"));
                String version = text(req.getParameter("version"));
                switch (action) {
                    case "publish": notifications.publishManual(staff.getId(), notificationId, version); break;
                    case "withdraw": notifications.withdrawManual(staff.getId(), notificationId, version); break;
                    case "delete": notifications.deleteManualDraft(staff.getId(), notificationId, version); break;
                    default: resp.sendError(400, "Thao tác không hợp lệ."); return;
                }
                redirect(req, resp, "delete".equals(action) ? "?result=deleted"
                        : "?view=detail&id=" + notificationId + "&result=" + ("publish".equals(action) ? "sent" : "withdrawn"));
            }
        } catch (ManualWriteException ex) {
            if (ex.getStatus() == 400 && ("create".equals(action) || "update".equals(action))) {
                showInvalidForm(req, resp, staff.getId(), action, ex.getMessage());
            } else resp.sendError(ex.getStatus(), ex.getMessage());
        } catch (IllegalArgumentException ex) {
            resp.sendError(400, "Dữ liệu biểu mẫu không hợp lệ.");
        } catch (SQLException ex) {
            unavailable(req, resp, ex);
        }
    }

    private void showList(HttpServletRequest req, HttpServletResponse resp, int staffId) throws SQLException, ServletException, IOException {
        String status = text(req.getParameter("status"));
        if (status.isEmpty()) status = "all";
        String search = text(req.getParameter("q"));
        if (search.length() > 100 || !Arrays.asList("all", "draft", "published", "withdrawn").contains(status))
            throw new IllegalArgumentException("Invalid filter");
        long requested = text(req.getParameter("page")).isEmpty() ? 1 : id(req.getParameter("page"));
        if (requested > Integer.MAX_VALUE) throw new IllegalArgumentException("Invalid page");
        long total = notifications.countManual(staffId, status, search);
        int pages = (int) Math.min(Integer.MAX_VALUE, Math.max(1L, (total + PAGE_SIZE - 1) / PAGE_SIZE));
        int current = (int) Math.min(requested, pages);
        req.setAttribute("staffNotifications", notifications.listManual(staffId, status, search, current, PAGE_SIZE));
        req.setAttribute("selectedStatus", status);
        req.setAttribute("search", search);
        req.setAttribute("currentPage", current);
        req.setAttribute("totalPages", pages);
        req.setAttribute("totalNotifications", total);
        req.setAttribute("notice", notice(req.getParameter("result")));
        req.getRequestDispatcher("/WEB-INF/staff-notification/list.jsp").forward(req, resp);
    }

    private void showForm(HttpServletRequest req, HttpServletResponse resp) throws SQLException, ServletException, IOException {
        req.setAttribute("templates", StaffNotificationTemplates.all());
        req.setAttribute("notificationCustomers", notifications.activeNotificationCustomers());
        req.setAttribute("csrfToken", AuthSupport.token(req.getSession(false)));
        req.getRequestDispatcher("/WEB-INF/staff-notification/form.jsp").forward(req, resp);
    }

    private void showInvalidForm(HttpServletRequest req, HttpServletResponse resp, int staffId, String action, String message)
            throws ServletException, IOException {
        try {
            if ("update".equals(action)) {
                StaffNotification current = notifications.findManual(staffId, id(req.getParameter("id")));
                if (current == null) { resp.sendError(404); return; }
                if (!current.isDraft()) { resp.sendError(409); return; }
                req.setAttribute("staffNotification", current);
            }
            req.setAttribute("draftCategory", text(req.getParameter("category")));
            req.setAttribute("draftTitle", text(req.getParameter("title")));
            req.setAttribute("draftBody", text(req.getParameter("body")));
            req.setAttribute("draftVersion", text(req.getParameter("version")));
            req.setAttribute("requestKey", text(req.getParameter("requestKey")));
            req.setAttribute("selectedRecipients", recipients(req));
            req.setAttribute("allCustomersSelected", "all".equals(req.getParameter("audience")));
            req.setAttribute("formError", message);
            resp.setStatus(400);
            showForm(req, resp);
        } catch (SQLException ex) { unavailable(req, resp, ex); }
    }

    private static Set<Integer> recipients(HttpServletRequest req) {
        Set<Integer> ids = new TreeSet<>();
        String[] values = req.getParameterValues("recipientIds");
        if (values == null) return ids;
        if (values.length > 5000) throw new IllegalArgumentException("Too many recipients");
        for (String value : values) {
            long parsed = id(value);
            if (parsed > Integer.MAX_VALUE) throw new IllegalArgumentException("Invalid customer");
            ids.add((int) parsed);
        }
        return ids;
    }

    private static User staff(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        HttpSession session = req.getSession(false);
        Object value = session == null ? null : session.getAttribute("loggedUser");
        if (!(value instanceof User)) { resp.sendRedirect(req.getContextPath() + "/login"); return null; }
        User user = (User) value;
        if (!"staff".equalsIgnoreCase(user.getRole())) { resp.sendError(403); return null; }
        return user;
    }
    private static String text(String value) { return value == null ? "" : value.trim(); }
    private static long id(String value) {
        if (value == null || !value.matches("[1-9][0-9]{0,18}")) throw new IllegalArgumentException("Invalid id");
        return Long.parseLong(value);
    }
    private static void redirect(HttpServletRequest req, HttpServletResponse resp, String suffix) {
        resp.setStatus(HttpServletResponse.SC_SEE_OTHER);
        resp.setHeader("Location", req.getContextPath() + "/staff/notifications" + suffix);
    }
    private static String notice(String result) {
        if ("saved".equals(result)) return "Đã lưu bản nháp. Hãy xem lại nội dung và người nhận trước khi gửi.";
        if ("sent".equals(result)) return "Đã gửi thông báo tới các Customer trong danh sách.";
        if ("withdrawn".equals(result)) return "Đã thu hồi thông báo. Lịch sử người nhận được giữ lại.";
        if ("deleted".equals(result)) return "Đã xóa bản nháp.";
        return null;
    }
    private void unavailable(HttpServletRequest req, HttpServletResponse resp, SQLException ex) throws IOException {
        getServletContext().log("Staff notification management unavailable", ex);
        resp.sendError(503, "Chưa thể xử lý thông báo. Vui lòng thử lại sau.");
    }
}
