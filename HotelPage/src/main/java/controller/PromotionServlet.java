package controller;

import dao.DiscountDAO;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;

@WebServlet(name = "PromotionServlet", urlPatterns = {"/promotions"})
public class PromotionServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        response.setHeader("Cache-Control", "no-store");
        try {
            request.setAttribute("promotions", new DiscountDAO().getPublicPromotions());
        } catch (java.sql.SQLException ex) {
            getServletContext().log("Unable to load offers", ex);
            response.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
            request.setAttribute("promotionLoadFailed", true);
        }
        request.getRequestDispatcher("/WEB-INF/promotion/promotions.jsp")
                .forward(request, response);
    }
}
