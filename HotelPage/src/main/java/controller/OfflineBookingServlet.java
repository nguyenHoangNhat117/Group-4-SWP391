package controller;

import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import model.User;
import util.AuthSupport;

@WebServlet("/offline-booking")
public class OfflineBookingServlet extends HttpServlet {

    static User staff(HttpServletRequest r, HttpServletResponse s) throws IOException {
        AuthSupport.noStore(s);
        HttpSession session = r.getSession(false);
        Object value = session == null ? null : session.getAttribute("loggedUser");
        if (!(value instanceof User)) {
            s.sendRedirect(r.getContextPath() + "/login");
            return null;
        }
        User user = (User) value;
        if (!"staff".equalsIgnoreCase(user.getRole())
                || !"active".equalsIgnoreCase(user.getAccountStatus())) {
            s.sendError(403, "Chỉ Staff đang hoạt động được thao tác tại quầy.");
            return null;
        }
        AuthSupport.token(session);
        return user;
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        redirectToBookings(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        redirectToBookings(request, response);
    }

    private static void redirectToBookings(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        if (staff(request, response) != null) {
            response.setStatus(HttpServletResponse.SC_SEE_OTHER);
            response.setHeader("Location", request.getContextPath() + "/booking-management");
        }
    }
}
