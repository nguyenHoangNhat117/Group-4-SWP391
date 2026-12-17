package controller;

import dao.AdminUserDAO;
import dao.UserDAO;
import model.AdminAccount;
import model.User;
import util.*;
import jakarta.servlet.*;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
import jakarta.mail.MessagingException;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.logging.*;

@WebServlet("/users")
public class AdminUserServlet extends HttpServlet {

    private static final Logger LOG = Logger.getLogger(AdminUserServlet.class.getName());

    private String text(HttpServletRequest r, String key) {
        return AuthSupport.text(r.getParameter(key));
    }

    private int number(String value, int fallback) {
        try {
            int n = Integer.parseInt(value);
            return n > 0 && n <= 10000000 ? n : fallback;
        } catch (Exception e) {
            return fallback;
        }
    }

    private User admin(HttpServletRequest r, HttpServletResponse s) throws IOException {
        AuthSupport.noStore(s);
        HttpSession session = r.getSession(false);
        Object saved = session == null ? null : session.getAttribute("loggedUser");
        if (!(saved instanceof User)) {
            s.sendRedirect(r.getContextPath() + "/login");
            return null;
        }
        User old = (User) saved, current;
        try {
            current = new UserDAO().getUserById(old.getId());
        } catch (IllegalStateException e) {
            s.sendError(503, "Cơ sở dữ liệu tạm thời không khả dụng.");
            return null;
        }
        if (current == null || !"active".equals(current.getAccountStatus()) || !Objects.equals(old.getPassword(), current.getPassword())) {
            session.invalidate();
            s.sendRedirect(r.getContextPath() + "/login");
            return null;
        }
        if (!"admin".equals(current.getRole())) {
            s.sendError(403);
            return null;
        }
        session.setAttribute("loggedUser", current);
        AuthSupport.token(session);
        return current;
    }

    @Override
    protected void doGet(HttpServletRequest r, HttpServletResponse s) throws ServletException, IOException {
        r.setCharacterEncoding("UTF-8");
        if (admin(r, s) == null) {
            return;
        }
        try {
            render(r, s);
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "UC18 read failed", e);
            s.sendError(503, "Không thể tải danh sách tài khoản. Hãy thử lại.");
        }
    }

    private void render(HttpServletRequest r, HttpServletResponse s) throws SQLException, ServletException, IOException {
        String q = text(r, "q"), role = text(r, "role"), status = text(r, "status");
        if (q.length() > 100 || (!role.isEmpty() && !AdminAccount.ROLES.contains(role)) || (!status.isEmpty() && !AdminAccount.STATUSES.contains(status))) {
            s.sendError(400, "Bộ lọc tìm kiếm không hợp lệ");
            return;
        }
        String fromValue = text(r, "dateFrom"), toValue = text(r, "dateTo");
        if (r.getParameter("dateFrom") == null && r.getParameter("dateTo") == null) {
            fromValue = toValue = text(r, "date");
        }
        LocalDate from = null, to = null;
        String dateError = null;
        try {
            from = parseFilterDate(fromValue);
            to = parseFilterDate(toValue);
            if (from != null && to != null && from.isAfter(to)) {
                dateError = "Ngày kết thúc phải bằng hoặc sau ngày bắt đầu.";
            }
        } catch (DateTimeParseException ex) {
            dateError = "Chọn ngày tạo tài khoản hợp lệ.";
        }
        r.setAttribute("dateFrom", fromValue);
        r.setAttribute("dateTo", toValue);
        r.setAttribute("dateError", dateError);
        AdminUserDAO dao = new AdminUserDAO();
        AdminAccount.Page pageData;
        if (dateError == null) {
            pageData = dao.search(q, role, status, number(r.getParameter("page"), 1), from, to);
        } else {
            s.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            pageData = new AdminAccount.Page();
            pageData.page = 1;
            pageData.pages = 1;
        }
        r.setAttribute("pageData", pageData);
        String listUrl = listUrl(r, pageData.page);
        r.setAttribute("listUrl", listUrl);
        r.setAttribute("currentPage", pageData.page);
        r.setAttribute("totalPages", pageData.pages);
        if (pageData.pages > 1) {
            r.setAttribute("firstPageUrl", listUrl(r, 1));
            r.setAttribute("previousPageUrl", listUrl(r, Math.max(1, pageData.page - 1)));
            r.setAttribute("nextPageUrl", listUrl(r, Math.min(pageData.pages, pageData.page + 1)));
            r.setAttribute("lastPageUrl", listUrl(r, pageData.pages));
        }
        r.setAttribute("q", q);
        r.setAttribute("roleFilter", role);
        r.setAttribute("statusFilter", status);
        if (r.getAttribute("form") == null) {
            String mode = text(r, "mode");
            if ("create".equals(mode)) {
                r.setAttribute("form", new AdminAccount());
                r.setAttribute("formMode", "create");
            } else if ("edit".equals(mode)) {
                AdminAccount a = dao.find(number(r.getParameter("id"), 0));
                if (a == null || !AdminAccount.ROLES.contains(a.role)) {
                    s.sendError(404);
                    return;
                }
                r.setAttribute("form", a);
                r.setAttribute("formMode", "edit");
            }
        }
        if (r.getAttribute("form") == null && !text(r, "inspect").isEmpty()) {
            AdminAccount a = dao.find(number(r.getParameter("inspect"), 0));
            if (a == null || !AdminAccount.ROLES.contains(a.role)) {
                s.sendError(404);
                return;
            }
            r.setAttribute("inspectAccount", a);
        }
        Object flash = r.getSession().getAttribute("uc18Flash");
        Object flashKind = r.getSession().getAttribute("uc18FlashKind");
        r.setAttribute("flashAccountId", r.getSession().getAttribute("uc18FlashAccountId"));
        r.getSession().removeAttribute("uc18Flash");
        r.getSession().removeAttribute("uc18FlashKind");
        r.getSession().removeAttribute("uc18FlashAccountId");
        r.setAttribute("flashKind", "warning".equals(flashKind) ? "warning" : "success");
        if (flash != null) {
            r.setAttribute("flash", flash);
        }
        r.getRequestDispatcher("/WEB-INF/admin/users/index.jsp").forward(r, s);
    }

    private AdminAccount form(HttpServletRequest r) {
        AdminAccount a = new AdminAccount();
        a.id = number(r.getParameter("id"), 0);
        a.username = text(r, "username");
        a.firstName = text(r, "firstName");
        a.lastName = text(r, "lastName");
        a.email = text(r, "email");
        a.phone = text(r, "phone");
        String[] cities = r.getParameterValues("city");
        a.city = cities != null && cities.length == 1 ? cities[0] : null;
        a.role = text(r, "accountRole");
        a.status = text(r, "accountStatus");
        a.version = text(r, "version");
        return a;
    }

    private String email(HttpServletRequest r, AdminAccount account, boolean created) {
        try {
            CredentialEmail.sendSetupLink(account.email, account.username, account.role,
                    AdminCredentialLink.issue(account));
            return created ? "Đã tạo tài khoản và gửi liên kết thiết lập mật khẩu."
                    : "Đã gửi liên kết đặt lại mật khẩu.";
        } catch (MessagingException | RuntimeException e) {
            LOG.warning("UC18 credential email failed; accountId=" + account.id + "; type=" + e.getClass().getSimpleName());
            r.setAttribute("uc18Outcome", "warning");
            if (created) {
                r.setAttribute("uc18SelectedAccountId", account.id);
            }
            return created
                    ? "Đã tạo tài khoản, nhưng chưa gửi được liên kết. Mở chi tiết tài khoản để gửi lại."
                    : "Chưa gửi được liên kết đặt mật khẩu. Mật khẩu hiện tại vẫn có hiệu lực.";
        }
    }

    private LocalDate parseFilterDate(String value) {
        if (value.isEmpty()) return null;
        if (!value.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}") || value.startsWith("0000-")) {
            throw new DateTimeParseException("Date is outside the supported format", value, 0);
        }
        return LocalDate.parse(value);
    }

    private String listUrl(HttpServletRequest r, int page) {
        StringBuilder url = new StringBuilder(r.getContextPath() + "/users?page=").append(page);
        for (String key : List.of("q", "role", "status", "dateFrom", "dateTo", "date")) {
            String value = text(r, key);
            if (!value.isEmpty()) {
                url.append('&').append(key).append('=').append(URLEncoder.encode(value, StandardCharsets.UTF_8));
            }
        }
        return url.toString();
    }

    private void redirect(HttpServletRequest r, HttpServletResponse s, String message) {
        r.getSession().setAttribute("uc18Flash", message);
        r.getSession().setAttribute("uc18FlashKind", "warning".equals(r.getAttribute("uc18Outcome")) ? "warning" : "success");
        r.getSession().setAttribute("uc18FlashAccountId", r.getAttribute("uc18SelectedAccountId"));
        s.setStatus(303);
        s.setHeader("Location", listUrl(r, number(r.getParameter("page"), 1)));
    }

    @Override
    protected void doPost(HttpServletRequest r, HttpServletResponse s) throws ServletException, IOException {
        r.setCharacterEncoding("UTF-8");
        User actor = admin(r, s);
        if (actor == null || !AuthSupport.checkCsrf(r, s)) {
            return;
        }
        String action = text(r, "action");
        AdminUserDAO dao = new AdminUserDAO();
        AdminAccount a = form(r);
        if (!Arrays.asList("create", "update", "toggle", "delete", "resend").contains(action)) {
            s.sendError(400);
            return;
        }
        if (!"create".equals(action) && a.id == 0) {
            s.sendError(400);
            return;
        }
        if ("create".equals(action) || "update".equals(action)) {
            Map<String, String> errors = a.validate("create".equals(action));
            if (!errors.isEmpty()) {
                r.setAttribute("errors", errors);
                showInvalid(r, s, a, action);
                return;
            }
        }
        try {
            String message = "Đã lưu thay đổi.";
            switch (action) {
                case "create": {
                    a.id = dao.create(actor.getId(), a,
                            PasswordUtil.hash(PasswordUtil.generateInitialPassword()));
                    AdminAccount target = dao.find(a.id);
                    message = email(r, target, true);
                    break;
                }
                case "update":
                    dao.update(actor.getId(), a);
                    break;
                case "toggle":
                    dao.toggle(actor.getId(), a.id, a.version);
                    break;
                case "delete":
                    dao.delete(actor.getId(), a.id, a.version);
                    message = "Đã xóa tài khoản chưa sử dụng.";
                    break;
                case "resend": {
                    try {
                        CredentialEmail.validateConfiguration();
                    } catch (MessagingException e) {
                        r.setAttribute("uc18Outcome", "warning");
                        redirect(r, s, "Cấu hình gửi thư chưa hợp lệ. Mật khẩu chưa thay đổi; kiểm tra cấu hình rồi thử lại.");
                        return;
                    }
                    AdminAccount target = dao.credentialRecipient(actor.getId(), a.id, a.version);
                    message = email(r, target, false);
                    break;
                }
                default:
                    throw new IllegalStateException();
            }
            redirect(r, s, message);
        } catch (AdminUserDAO.Rejected e) {
            failure(r, s, a, action, e.getMessage());
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "UC18 database write failed", e);
            int code = e.getErrorCode();
            String message = (code == 2601 || code == 2627 || code == 51002 || code == 51003) ? "Username hoặc Email đã được gán cho tài khoản khác." : code == 547 ? "Tài khoản còn dữ liệu liên quan nên không thể xóa." : code == 1205 ? "Có cập nhật đồng thời. Tải lại trang và thử lại." : "Chưa xác nhận được kết quả lưu. Tải lại danh sách và kiểm tra tài khoản trước khi thử lại.";
            failure(r, s, a, action, message);
        }
    }

    private void failure(HttpServletRequest r, HttpServletResponse s, AdminAccount a, String action, String message) throws ServletException, IOException {
        if ("create".equals(action) || "update".equals(action)) {
            r.setAttribute("errors", Collections.singletonMap("general", message));
            showInvalid(r, s, a, action);
        } else {
            r.setAttribute("uc18Outcome", "warning");
            redirect(r, s, message);
        }
    }

    private void showInvalid(HttpServletRequest r, HttpServletResponse s, AdminAccount a, String action) throws ServletException, IOException {
        r.setAttribute("form", a);
        r.setAttribute("formMode", "create".equals(action) ? "create" : "edit");
        try {
            render(r, s);
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "UC18 form reload failed", e);
            s.sendError(503);
        }
    }
}
