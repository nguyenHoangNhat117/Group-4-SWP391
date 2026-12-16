package controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import dao.NotificationDAO;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import model.Notification;
import model.User;
import util.AuthSupport;
import util.NotificationLinks;
import util.NotificationStream;

/** UC-20: the authenticated customer can only read their own inbox. */
@WebServlet(name = "NotificationServlet", urlPatterns = {"/notifications", "/notifications/stream"}, asyncSupported = true)
public class NotificationServlet extends HttpServlet {
    private static final int PAGE_SIZE = 10;
    private final NotificationDAO notifications;
    private final ObjectMapper json = new ObjectMapper();

    public NotificationServlet() {
        this(new NotificationDAO());
    }

    public NotificationServlet(NotificationDAO notifications) {
        this.notifications = notifications;
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        AuthSupport.noStore(resp);
        User user = customer(req, resp);
        if (user == null) return;

        if ("/notifications/stream".equals(req.getServletPath())) {
            NotificationStream.open(req, resp, user.getId());
            return;
        }

        String view = text(req.getParameter("view"));
        if ("summary".equals(view)) {
            summary(user.getId(), resp);
            return;
        }
        if (!view.isEmpty()) {
            resp.sendError(400, "Yêu cầu thông báo không hợp lệ.");
            return;
        }
        req.setAttribute("csrfToken", AuthSupport.token(req.getSession(false)));
        String id = text(req.getParameter("id"));
        try {
            if (!id.isEmpty()) {
                long notificationId = positiveId(id);
                Notification item = notifications.find(user.getId(), notificationId);
                if (item == null) {
                    resp.sendError(404, "Không tìm thấy thông báo.");
                    return;
                }
                // Opening an owned, published notification is the read action.
                // Repeated visits preserve the first ReadAt through the DAO.
                if (!item.isRead()) {
                    if (!notifications.markRead(user.getId(), notificationId)) {
                        resp.sendError(404, "Không tìm thấy thông báo.");
                        return;
                    }
                    NotificationStream.changed(Set.of(user.getId()));
                    item = notifications.find(user.getId(), notificationId);
                    if (item == null) {
                        resp.sendError(404, "Không tìm thấy thông báo.");
                        return;
                    }
                }
                req.setAttribute("notification", item);
                req.setAttribute("notificationUnreadCount", notifications.countUnread(user.getId()));
                req.setAttribute("notificationActionPath", NotificationLinks.safePath(item.getActionPath()));
                req.getRequestDispatcher("/WEB-INF/notification/detail.jsp").forward(req, resp);
                return;
            }
            String filter = filter(req.getParameter("filter"));
            int requestedPage = page(req.getParameter("page"));
            long count = notifications.count(user.getId(), filter);
            int pages = (int) Math.min(Integer.MAX_VALUE, Math.max(1L, (count + PAGE_SIZE - 1) / PAGE_SIZE));
            int current = Math.min(requestedPage, pages);
            req.setAttribute("notifications", notifications.list(user.getId(), filter, current, PAGE_SIZE));
            req.setAttribute("notificationFilter", filter);
            req.setAttribute("currentPage", current);
            req.setAttribute("totalPages", pages);
            req.setAttribute("totalNotifications", count);
            long unreadCount = notifications.countUnread(user.getId());
            req.setAttribute("unreadCount", unreadCount);
            req.setAttribute("notificationUnreadCount", unreadCount);
        } catch (IllegalArgumentException ex) {
            resp.sendError(400, "Bộ lọc hoặc mã thông báo không hợp lệ.");
            return;
        } catch (SQLException ex) {
            getServletContext().log("Customer notifications temporarily unavailable", ex);
            resp.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
            req.setAttribute("notificationUnavailable", true);
            req.setAttribute("notificationFilter", "all");
            req.setAttribute("notifications", java.util.Collections.emptyList());
            req.setAttribute("unreadCount", 0L);
            req.setAttribute("currentPage", 1);
            req.setAttribute("totalPages", 1);
            req.setAttribute("totalNotifications", 0L);
        }
        req.getRequestDispatcher("/WEB-INF/notification/list.jsp").forward(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        if ("/notifications/stream".equals(req.getServletPath())) {
            resp.sendError(HttpServletResponse.SC_METHOD_NOT_ALLOWED);
            return;
        }
        req.setCharacterEncoding("UTF-8");
        AuthSupport.noStore(resp);
        User user = customer(req, resp);
        if (user == null || !AuthSupport.checkCsrf(req, resp)) return;
        String action = text(req.getParameter("action"));
        try {
            String selectedFilter = filter(req.getParameter("filter"));
            int selectedPage = page(req.getParameter("page"));
            String listLocation = req.getContextPath() + "/notifications?filter=" + selectedFilter + "&page=" + selectedPage;
            if ("read".equals(action)) {
                long id = positiveId(text(req.getParameter("id")));
                if (!notifications.markRead(user.getId(), id)) {
                    resp.sendError(404, "Không tìm thấy thông báo.");
                    return;
                }
                NotificationStream.changed(Set.of(user.getId()));
                resp.setStatus(HttpServletResponse.SC_SEE_OTHER);
                resp.setHeader("Location", "detail".equals(req.getParameter("returnTo"))
                        ? req.getContextPath() + "/notifications?id=" + id : listLocation);
            } else if ("read-all".equals(action)) {
                if (notifications.markAllRead(user.getId()) > 0) {
                    NotificationStream.changed(Set.of(user.getId()));
                }
                resp.setStatus(HttpServletResponse.SC_SEE_OTHER);
                resp.setHeader("Location", listLocation);
            } else {
                resp.sendError(400, "Thao tác thông báo không hợp lệ.");
            }
        } catch (IllegalArgumentException ex) {
            resp.sendError(400, "Mã thông báo không hợp lệ.");
        } catch (SQLException ex) {
            getServletContext().log("Cannot update notification read state", ex);
            resp.sendError(503, "Chưa thể cập nhật thông báo. Vui lòng thử lại sau.");
        }
    }

    private void summary(int userId, HttpServletResponse resp) throws IOException {
        resp.setContentType("application/json;charset=UTF-8");
        Map<String, Object> result = new LinkedHashMap<>();
        try {
            result.put("unreadCount", notifications.countUnread(userId));
            List<Map<String, Object>> items = new ArrayList<>();
            for (Notification item : notifications.list(userId, "all", 1, 5)) {
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("id", Long.toString(item.getId()));
                row.put("title", item.getTitle());
                row.put("body", item.getBody());
                row.put("category", item.getCategory());
                row.put("createdAt", item.getCreatedAt() == null ? null : item.getCreatedAt().toInstant().toString());
                row.put("timeLabel", item.getTimeLabel());
                row.put("read", item.isRead());
                items.add(row);
            }
            result.put("items", items);
            result.put("available", true);
        } catch (SQLException ex) {
            // The bell must not break a working legacy page before SQL is installed.
            resp.setStatus(503);
            result.put("available", false);
            result.put("items", java.util.Collections.emptyList());
        }
        json.writeValue(resp.getWriter(), result);
    }

    private User customer(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        HttpSession session = req.getSession(false);
        Object value = session == null ? null : session.getAttribute("loggedUser");
        if (!(value instanceof User)) {
            if ("summary".equals(req.getParameter("view"))) {
                resp.sendError(401);
            } else {
                resp.sendRedirect(req.getContextPath() + "/login");
            }
            return null;
        }
        User user = (User) value;
        if (!"customer".equalsIgnoreCase(user.getRole())) {
            resp.sendError(403, "Bạn không có quyền truy cập thông báo khách hàng.");
            return null;
        }
        return user;
    }

    private static String text(String value) {
        return value == null ? "" : value.trim();
    }

    private static String filter(String value) {
        String selected = text(value);
        if (selected.isEmpty()) return "all";
        if (!"all".equals(selected) && !"unread".equals(selected) && !"read".equals(selected)) {
            throw new IllegalArgumentException("Invalid filter");
        }
        return selected;
    }

    private static long positiveId(String value) {
        if (!value.matches("[1-9][0-9]{0,18}")) throw new IllegalArgumentException("Invalid id");
        long parsed = Long.parseLong(value);
        if (parsed <= 0) throw new IllegalArgumentException("Invalid id");
        return parsed;
    }

    private static int page(String value) {
        String selected = text(value);
        if (selected.isEmpty()) return 1;
        long parsed = positiveId(selected);
        if (parsed > Integer.MAX_VALUE) throw new IllegalArgumentException("Invalid page");
        return (int) parsed;
    }
}
