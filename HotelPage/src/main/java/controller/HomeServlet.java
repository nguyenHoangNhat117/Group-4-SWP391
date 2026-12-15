package controller;

import dao.DiscountDAO;
import dao.RoomTypeDAO;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import model.User;
import util.AuthSupport;

@WebServlet(name = "HomeServlet", urlPatterns = {"/home", ""})
public class HomeServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        HttpSession session = request.getSession(false);
        User user = session == null ? null : (User) session.getAttribute("loggedUser");
        if (user != null) {
            String home = AuthSupport.homeForRole(user.getRole());
            if (!"/".equals(home)) {
                response.sendRedirect(request.getContextPath() + home);
                return;
            }
        }
        request.setAttribute("roomTypes", new RoomTypeDAO().getAllActive());
        try {
            new DiscountDAO().getPublicPromotions().stream().findFirst()
                    .ifPresent(offer -> request.setAttribute("featuredOffer", offer));
        } catch (java.sql.SQLException ex) {
            getServletContext().log("Unable to load the featured promotion", ex);
        }
        request.getRequestDispatcher("/WEB-INF/home/index.jsp").forward(request, response);
    }
}
