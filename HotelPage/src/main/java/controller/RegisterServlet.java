package controller;

import dao.UserDAO;
import util.AuthRateLimiter;
import util.AuthSupport;
import util.AuthUcPolicy;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;

@WebServlet(name = "RegisterServlet", urlPatterns = "/register")
public class RegisterServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse res)
            throws ServletException, IOException {

        AuthSupport.noStore(res);

        HttpSession session = req.getSession();
        AuthSupport.token(session);

        
        if ("1".equals(req.getParameter("success"))) {
            synchronized (session) {
                Object message = session.getAttribute("registrationSuccess");

                if (message instanceof String) {
                    req.setAttribute("registrationSuccess", message);
                    session.removeAttribute("registrationSuccess");
                }
            }
        }

        show(req, res);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse res)
            throws ServletException, IOException {

        req.setCharacterEncoding("UTF-8");
        AuthSupport.noStore(res);

        HttpSession session = req.getSession(false);

        if (session == null) {
            res.sendError(403, "Biểu mẫu đã hết hạn. Vui lòng tải lại trang và thử lại.");
            return;
        }

        try {
            if (!AuthSupport.checkCsrf(req, res)) {
                return;
            }

            // Đếm cả request sai định dạng, trước khi gọi database.
            if (!AuthRateLimiter.allow(
                    "register:" + req.getRemoteAddr(), 10, 900000L)) {
                res.setStatus(429);
                fail(req, res, "Bạn gửi quá nhiều yêu cầu. Vui lòng thử lại sau.");
                return;
            }

            String username = AuthSupport.text(req.getParameter("username"));
            String email = AuthSupport.text(req.getParameter("email"));
            String firstName = AuthSupport.text(req.getParameter("firstName"));
            String lastName = AuthSupport.text(req.getParameter("lastName"));
            String phone = AuthSupport.text(req.getParameter("phone"));

            String password = req.getParameter("password");
            String confirm = req.getParameter("confirmPassword");

            req.setAttribute("enteredUsername", username);
            req.setAttribute("enteredEmail", email);
            req.setAttribute("enteredFirstName", firstName);
            req.setAttribute("enteredLastName", lastName);
            req.setAttribute("enteredPhone", phone);

            if (!AuthSupport.validUsername(username)) {
                fail(req, res,
                        "Tên đăng nhập phải dài từ 3 đến 50 ký tự và không chứa ký tự điều khiển.");
                return;
            }

            if (!validName(firstName) || !validName(lastName)
                    || (lastName + " " + firstName).length() > 100) {
                fail(req, res,
                        "Vui lòng nhập họ và tên. Mỗi phần tối đa 50 ký tự và họ tên đầy đủ tối đa 100 ký tự.");
                return;
            }

            if (!AuthUcPolicy.validEmail(email)) {
                fail(req, res,
                        "Nhập địa chỉ email hợp lệ, tối đa 100 ký tự.");
                return;
            }

            if (!AuthSupport.validPhone(phone)) {
                fail(req, res, "Số điện thoại cần 10–11 chữ số.");
                return;
            }

            if (!AuthSupport.validPassword(password)) {
                fail(req, res,
                        "Mật khẩu phải dài từ 8 đến 128 ký tự, gồm chữ hoa, chữ thường, số và ký tự đặc biệt, không chứa dấu cách.");
                return;
            }

            if (!password.equals(confirm)) {
                fail(req, res, "Mật khẩu xác nhận không khớp.");
                return;
            }

            UserDAO dao = new UserDAO();

            if (dao.isRegistrationIdentifierTaken(username)) {
                fail(req, res, "Tên đăng nhập đã được đăng ký.");
                return;
            }

            if (dao.isRegistrationIdentifierTaken(email)) {
                fail(req, res, "Email đã được đăng ký.");
                return;
            }

            if (!dao.register(
                    username, password, email, firstName, lastName, phone)) {
                fail(req, res,
                        "Đăng ký thất bại. Tên đăng nhập hoặc email có thể vừa được sử dụng, hoặc dịch vụ tạm thời không khả dụng.");
                return;
            }

        } catch (IllegalStateException ex) {
            /*
             * Bao gồm DB không khả dụng hoặc session hết hạn.
             * Không báo thất bại đăng ký nếu DB đã commit:
             * phần lưu thông báo thành công nằm bên ngoài khối này.
             */
            log("Registration could not be completed", ex);
            res.setStatus(503);
            fail(req, res,
                    "Chức năng đăng ký tạm thời không khả dụng. Vui lòng thử lại sau.");
            return;
        }

        /*
         * Đến đây database đã commit.
         * Nếu session cũ vừa hết hạn, tạo session mới để chuyển thông báo.
         */
        try {
            session.setAttribute(
                    "registrationSuccess",
                    "Đăng ký thành công. Vui lòng đăng nhập.");
        } catch (IllegalStateException ex) {
            req.getSession(true).setAttribute(
                    "registrationSuccess",
                    "Đăng ký thành công. Vui lòng đăng nhập.");
        }

        res.sendRedirect(req.getContextPath() + "/register?success=1");
    }

    private boolean validName(String name) {
        return name != null
                && !name.isBlank()
                && name.length() <= 50
                && name.chars().noneMatch(Character::isISOControl);
    }

    private void show(HttpServletRequest req, HttpServletResponse res)
            throws ServletException, IOException {
        req.getRequestDispatcher(
                "/WEB-INF/register/register.jsp").forward(req, res);
    }

    private void fail(HttpServletRequest req, HttpServletResponse res,
            String error) throws ServletException, IOException {
        req.setAttribute("error", error);
        show(req, res);
    }
}