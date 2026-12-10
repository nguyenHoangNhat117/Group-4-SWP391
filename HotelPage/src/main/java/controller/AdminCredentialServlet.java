package controller;

import dao.AdminUserDAO;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.sql.SQLException;
import model.AdminAccount;
import util.AdminCredentialLink;
import util.AuthSupport;
import util.PasswordUtil;

@WebServlet("/users/setup")
public class AdminCredentialServlet extends HttpServlet {
    private static final long serialVersionUID = 1L;
    private static final String VIEW = "/WEB-INF/admin/users/setup.jsp";

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        prepare(request, response);
        request.getRequestDispatcher(VIEW).forward(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.setCharacterEncoding("UTF-8");
        prepare(request, response);
        if (!AuthSupport.checkCsrf(request, response)) {
            return;
        }

        String token = request.getParameter("token");
        int id = AdminCredentialLink.accountId(token);
        AdminUserDAO dao = new AdminUserDAO();
        try {
            AdminAccount account = id > 0 ? dao.find(id) : null;
            if (!AdminCredentialLink.valid(token, account)) {
                unavailable(request, response);
                return;
            }

            String password = request.getParameter("password");
            if (!AuthSupport.validPassword(password) || !password.equals(request.getParameter("confirmation"))) {
                response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                request.setAttribute("setupToken", token);
                request.setAttribute("setupError", "Mật khẩu phải có 8–128 ký tự, gồm chữ hoa, chữ thường, số và ký tự đặc biệt, không có dấu cách. Hai lần nhập phải khớp.");
                request.getRequestDispatcher(VIEW).forward(request, response);
                return;
            }

            dao.completeCredentialSetup(account.id, account.version, PasswordUtil.hash(password));
            request.getSession().invalidate();
            response.sendRedirect(request.getContextPath() + "/login");
        } catch (AdminUserDAO.Rejected ex) {
            unavailable(request, response);
        } catch (SQLException ex) {
            getServletContext().log("Unable to complete account credential setup", ex);
            response.sendError(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
        }
    }

    private void prepare(HttpServletRequest request, HttpServletResponse response) {
        AuthSupport.noStore(response);
        response.setHeader("Referrer-Policy", "no-referrer");
        AuthSupport.token(request.getSession());
    }

    private void unavailable(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
        request.setAttribute("setupUnavailable", true);
        request.getRequestDispatcher(VIEW).forward(request, response);
    }
}
