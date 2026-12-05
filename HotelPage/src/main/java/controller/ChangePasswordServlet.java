package controller;

import dao.ChangePasswordDAO;
import dao.UserDAO;
import model.User;
import util.AuthRateLimiter;
import util.AuthSupport;
import util.PasswordUtil;

import jakarta.servlet.ServletException;
import jakarta.servlet.SessionCookieConfig;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.sql.SQLException;
import java.util.Objects;

@WebServlet(name = "ChangePasswordServlet",
        urlPatterns = "/change-password")
public class ChangePasswordServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse res)
            throws ServletException, IOException {

        AuthSupport.noStore(res);

        try {
            User user = loggedUser(req, res);

            if (user == null) {
                return;
            }

            AuthSupport.token(req.getSession(false));
            show(req, res);

        } catch (IllegalStateException ex) {
            expired(res);
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse res)
            throws ServletException, IOException {

        req.setCharacterEncoding("UTF-8");
        AuthSupport.noStore(res);

        try {
            User sessionUser = loggedUser(req, res);

            if (sessionUser == null) {
                return;
            }

            if (!AuthSupport.checkCsrf(req, res)) {
                return;
            }

            // Bộ đếm riêng UC05, không tăng số lần đăng nhập sai.
            if (!AuthRateLimiter.allow(
                    "change-password:user:" + sessionUser.getId(),
                    10, 15 * 60 * 1000L)) {
                res.setStatus(429);
                fail(req, res,
                        "Bạn yêu cầu đổi mật khẩu quá nhiều lần. Vui lòng thử lại sau 15 phút.");
                return;
            }

            String currentPassword = req.getParameter("currentPassword");
            String newPassword = req.getParameter("newPassword");
            String confirmPassword = req.getParameter("confirmPassword");

            if (currentPassword == null
                    || currentPassword.isEmpty()
                    || currentPassword.length() > 128) {
                fail(req, res, "Nhập mật khẩu hiện tại.");
                return;
            }

            if (!AuthSupport.validPassword(newPassword)) {
                fail(req, res,
                        "Mật khẩu mới phải dài từ 8 đến 128 ký tự, gồm chữ hoa, chữ thường, số và ký tự đặc biệt, không chứa dấu cách.");
                return;
            }

            if (!newPassword.equals(confirmPassword)) {
                fail(req, res, "Mật khẩu xác nhận không khớp.");
                return;
            }

            User currentUser;

            try {
                currentUser = new UserDAO().getUserById(sessionUser.getId());
            } catch (IllegalStateException ex) {
                log("Unable to load account for password change", ex);
                res.setStatus(503);
                fail(req, res,
                        "Dịch vụ tài khoản tạm thời không khả dụng.");
                return;
            }

            if (currentUser == null
                    || !"active".equalsIgnoreCase(
                            currentUser.getAccountStatus())
                    || !supportedRole(currentUser.getRole())
                    || !Objects.equals(
                            currentUser.getRole(), sessionUser.getRole())
                    || !Objects.equals(
                            currentUser.getPassword(),
                            sessionUser.getPassword())) {

                endSession(req, res);
                res.sendRedirect(req.getContextPath()
                        + "/login?error=account-status");
                return;
            }

            if (!PasswordUtil.verify(
                    currentPassword, currentUser.getPassword())) {
                fail(req, res, "Mật khẩu hiện tại không đúng.");
                return;
            }

            if (PasswordUtil.verify(
                    newPassword, currentUser.getPassword())) {
                fail(req, res,
                        "Mật khẩu mới phải khác mật khẩu hiện tại.");
                return;
            }

            String newHash = PasswordUtil.hash(newPassword);
            boolean changed;

            try {
                changed = new ChangePasswordDAO().changePassword(
                        currentUser.getId(),
                        currentUser.getPassword(),
                        currentUser.getRole(),
                        newHash);
            } catch (SQLException ex) {
                log("Password change database error", ex);
                res.setStatus(503);
                fail(req, res,
                        "Chức năng đổi mật khẩu tạm thời không khả dụng. Vui lòng thử lại sau.");
                return;
            }

            endSession(req, res);

            if (!changed) {
                res.sendRedirect(req.getContextPath()
                        + "/login?error=account-status");
                return;
            }

            // LoginServlet hiện đã hỗ trợ thông báo cho success=reset.
            res.sendRedirect(req.getContextPath() + "/login?success=reset");

        } catch (IllegalStateException ex) {
            expired(res);
        }
    }

    private User loggedUser(
            HttpServletRequest req, HttpServletResponse res)
            throws IOException {

        HttpSession session = req.getSession(false);
        Object value = session == null
                ? null : session.getAttribute("loggedUser");

        if (!(value instanceof User)) {
            res.sendRedirect(req.getContextPath() + "/login");
            return null;
        }

        User user = (User) value;

        if (!supportedRole(user.getRole())) {
            res.sendError(403, "Bạn không có quyền sử dụng chức năng này.");
            return null;
        }

        return user;
    }

    private boolean supportedRole(String role) {
        return "customer".equalsIgnoreCase(role)
                || "staff".equalsIgnoreCase(role)
                || "admin".equalsIgnoreCase(role)
                || "manager".equalsIgnoreCase(role);
    }

    private void endSession(
            HttpServletRequest req, HttpServletResponse res) {

        HttpSession session = req.getSession(false);

        if (session != null) {
            try {
                session.invalidate();
            } catch (IllegalStateException ignored) {
                // Một request khác đã hủy session.
            }
        }

        AuthSupport.remember(req, res, null);

        SessionCookieConfig config =
                getServletContext().getSessionCookieConfig();

        String name = config.getName();

        if (name == null || name.isEmpty()) {
            name = "JSESSIONID";
        }

        String path = config.getPath();

        if (path == null || path.isEmpty()) {
            path = req.getContextPath().isEmpty()
                    ? "/" : req.getContextPath();
        }

        Cookie cookie = new Cookie(name, "");
        cookie.setPath(path);
        cookie.setMaxAge(0);
        cookie.setHttpOnly(true);
        cookie.setSecure(req.isSecure() || config.isSecure());
        cookie.setAttribute("SameSite", "Lax");

        if (config.getDomain() != null
                && !config.getDomain().isEmpty()) {
            cookie.setDomain(config.getDomain());
        }

        res.addCookie(cookie);
    }

    private void expired(HttpServletResponse res) throws IOException {
        if (!res.isCommitted()) {
            res.sendError(403,
                    "Session expired. Reload the page and sign in again.");
        }
    }

    private void show(
            HttpServletRequest req, HttpServletResponse res)
            throws ServletException, IOException {
        req.getRequestDispatcher(
                "/WEB-INF/login/change_password.jsp").forward(req, res);
    }

    private void fail(
            HttpServletRequest req, HttpServletResponse res, String error)
            throws ServletException, IOException {
        req.setAttribute("error", error);
        show(req, res);
    }
}