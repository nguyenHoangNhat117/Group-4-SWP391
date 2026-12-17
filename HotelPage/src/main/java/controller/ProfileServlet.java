package controller;

import jakarta.servlet.http.HttpSession;
import java.sql.SQLException;
import java.util.Optional;
import util.VietnamProvinces;
import util.AuthSupport;
import java.io.IOException;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import model.Customer;
import model.User;
import dao.ProfileDAO;

@WebServlet(name = "ProfileServlet", urlPatterns = {"/profile"})
public class ProfileServlet extends HttpServlet {
    private final ProfileDAO profiles;

    public ProfileServlet() {
        this(new ProfileDAO());
    }

    ProfileServlet(ProfileDAO profiles) {
        this.profiles = profiles;
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        render(request, response, null);
    }

    private void render(HttpServletRequest request, HttpServletResponse response, Customer draft)
            throws ServletException, IOException {
        HttpSession session = request.getSession(false);
        Object account = session == null ? null : session.getAttribute("loggedUser");
        if (!(account instanceof User)) {
            response.sendRedirect(request.getContextPath() + "/login");
            return;
        }
        User user = (User) account;
        if (!AuthSupport.isSupportedRole(user.getRole()) || user.getId() <= 0) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }

        Optional<Customer> contact;
        try {
            contact = profiles.findProfile(user.getId(), user.getRole());
        } catch (SQLException ex) {
            request.getServletContext().log("Unable to read own profile", ex);
            response.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
            if (draft == null) {
                request.getRequestDispatcher("/WEB-INF/profile/unavailable.jsp").forward(request, response);
                return;
            }
            // Keep the submitted fields accessible even when the database is offline.
            contact = Optional.of(draft);
        }

        if (contact.isEmpty() && "customer".equalsIgnoreCase(user.getRole())) {
            response.setStatus(HttpServletResponse.SC_NOT_FOUND);
            request.setAttribute("missingProfile", true);
            request.getRequestDispatcher("/WEB-INF/profile/unavailable.jsp").forward(request, response);
            return;
        }
        // Staff and admin can create their first contact via Edit Profile.
        AuthSupport.token(session);
        request.setAttribute("missingContact", contact.isEmpty());
        Customer profile = contact.orElseGet(Customer::new);
        if (draft != null && draft != profile) {
            draft.setAvatar(profile.getAvatar());
            profile = draft;
        }
        request.setAttribute("customer", profile);
        request.setAttribute("provinces", VietnamProvinces.NAMES);
        request.getRequestDispatcher("/WEB-INF/profile/profile.jsp").forward(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.setCharacterEncoding("UTF-8");
        HttpSession session = request.getSession(false);
        Object account = session == null ? null : session.getAttribute("loggedUser");
        if (!(account instanceof User)) {
            response.sendRedirect(request.getContextPath() + "/login");
            return;
        }
        User user = (User) account;
        if (user.getId() <= 0 || !AuthSupport.isSupportedRole(user.getRole())) {
            response.sendError(403);
            return;
        }
        if (!AuthSupport.checkCsrf(request, response)) return;

        // An explicit empty value clears a field. Missing or repeated fields are ambiguous.
        for (String key : new String[]{"displayName", "firstName", "lastName", "email",
                "phone"}) {
            String[] values = request.getParameterValues(key);
            if (values == null || values.length != 1) {
                response.sendError(400, "Dữ liệu hồ sơ không đầy đủ hoặc bị lặp.");
                return;
            }
        }
        String name = request.getParameter("displayName").strip();
        Customer draft = new Customer();
        draft.setFirstName(request.getParameter("firstName").strip());
        draft.setLastName(request.getParameter("lastName").strip());
        draft.setEmail(request.getParameter("email").strip());
        draft.setPhone(request.getParameter("phone").strip());

        String error = validate(name, draft);
        if ("customer".equalsIgnoreCase(user.getRole())) {
            String[] cities = request.getParameterValues("city");
            if (cities == null || cities.length != 1
                    || !VietnamProvinces.isValid(cities[0])) {
                error = "Vui lòng chọn tỉnh/thành phố trong danh sách.";
            } else {
                draft.setCity(cities[0]);
            }
        }
        int status = 400;
        if (error == null) {
            try {
                ProfileDAO.Result result = profiles.save(user.getId(), user.getRole(), name, draft);
                if (result == ProfileDAO.Result.UPDATED) {
                    user.setDisplayName(name);
                    response.sendRedirect(request.getContextPath() + "/profile?success=updated");
                    return;
                }
                status = 409;
                error = result == ProfileDAO.Result.EMAIL_TAKEN
                        ? "Email này đã được sử dụng. Vui lòng chọn email khác."
                        : "Không thể xác nhận hồ sơ. Vui lòng tải lại trang.";
            } catch (SQLException ex) {
                request.getServletContext().log("Profile update failed", ex);
                status = 503;
                error = "Không thể xác nhận cập nhật. Vui lòng kiểm tra lại hồ sơ trước khi thử lại.";
            }
        }
        response.setStatus(status);
        request.setAttribute("profileError", error);
        request.setAttribute("draftName", name);
        request.setAttribute("editing", true);
        render(request, response, draft);
    }

    static String validate(String name, Customer c) {
        if (name.isBlank() || name.length() > 100) return "Tên hiển thị phải có từ 1 đến 100 ký tự.";
        if (c.getFirstName().length() > 50) return "Tên không được vượt quá 50 ký tự.";
        if (c.getLastName().length() > 50) return "Họ không được vượt quá 50 ký tự.";
        String email = c.getEmail();
        if (email.length() > 100 || (!email.isEmpty() && !email.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$"))) {
            return "Email phải đúng định dạng và không vượt quá 100 ký tự.";
        }
        String phone = c.getPhone();
        if (!phone.isEmpty() && (phone.length() > 20 || !phone.matches("\\+?[0-9][0-9 .-]*[0-9]")
                || !phone.replaceAll("[^0-9]", "").matches("[0-9]{7,15}"))) {
            return "Số điện thoại cần 7–15 chữ số, có thể bắt đầu bằng + và dài tối đa 20 ký tự.";
        }
        return null;
    }
}
