package controller;

import dao.EquipmentDAO;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.sql.SQLException;
import model.User;

@WebServlet("/equipment-photo")
public class EquipmentPhotoServlet extends HttpServlet {
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        try {
            int id = Integer.parseInt(request.getParameter("id"));
            var session = request.getSession(false);
            Object account = session == null ? null : session.getAttribute("loggedUser");
            boolean staff = account instanceof User && "active".equalsIgnoreCase(((User) account).getAccountStatus())
                    && ("admin".equalsIgnoreCase(((User) account).getRole()) || "staff".equalsIgnoreCase(((User) account).getRole()));
            byte[] photo = new EquipmentDAO().photo(id, staff);
            if (photo == null) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            response.setContentType("image/jpeg");
            response.setHeader("X-Content-Type-Options", "nosniff");
            response.setHeader("Cache-Control", "private, no-cache");
            response.setContentLength(photo.length);
            response.getOutputStream().write(photo);
        } catch (NumberFormatException ex) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
        } catch (SQLException ex) {
            throw new ServletException("Could not load equipment photo", ex);
        }
    }
}
