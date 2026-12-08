package controller;

import dao.ReviewDAO;
import model.User;
import util.AuthSupport;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.security.SecureRandom;
import java.util.Base64;

import java.io.IOException;

@WebServlet(
        name = "AdminReviewServlet",
        urlPatterns = {"/staff/reviews", "/admin/reviews"}
)
public class AdminReviewServlet extends HttpServlet {

    @Override
    protected void doGet(
            HttpServletRequest request,
            HttpServletResponse response)
            throws ServletException, IOException {

        response.setContentType("text/html;charset=UTF-8");
        response.setHeader("Cache-Control", "no-store");

        // AuthenticationFilter also protects this route.
        HttpSession session = request.getSession(false);

        User user = session == null
                ? null
                : (User) session.getAttribute("loggedUser");

        if (user == null) {
            response.sendRedirect(
                    request.getContextPath() + "/login"
            );
            return;
        }

        if (!AuthSupport.canModerateReviews(user.getRole())) {
            response.sendError(
                    HttpServletResponse.SC_FORBIDDEN
            );
            return;
        }

        if (session.getAttribute("reviewModerationCsrfToken") == null) {

            byte[] randomBytes = new byte[32];
            new SecureRandom().nextBytes(randomBytes);

            String token = Base64.getUrlEncoder()
                    .withoutPadding()
                    .encodeToString(randomBytes);

            session.setAttribute(
                    "reviewModerationCsrfToken",
                    token
            );
        }

        try {
            ReviewDAO reviewDAO = new ReviewDAO();

            java.math.BigDecimal rating = null;
            String rate = request.getParameter("rating");
            if (rate != null && !rate.isBlank()) {
                if (!rate.matches("[1-4](\\.5|\\.0)?|5(\\.0)?")) { response.sendError(400); return; }
                rating = new java.math.BigDecimal(rate);
            }
            String roomStatus = request.getParameter("roomStatus");
            if (!java.util.Arrays.asList("available","maintenance","out_of_service").contains(roomStatus)) roomStatus=null;
            String reviewStatus = request.getParameter("reviewStatus");
            if (!java.util.Arrays.asList("pending","approved","rejected").contains(reviewStatus)) reviewStatus=null;
            java.util.List<model.Review> reviews = reviewDAO.getAllReviews(rating, roomStatus, reviewStatus);
            request.setAttribute("reviews", reviews);
            int[] ratingCounts = new int[11];
            for (model.Review review : reviews) {
                if ("approved".equals(review.getReviewStatus()) && review.getStar() != null) {
                    int index = review.getStar().multiply(java.math.BigDecimal.valueOf(2)).intValue();
                    if (index >= 0 && index < ratingCounts.length) ratingCounts[index]++;
                }
            }
            request.setAttribute("approvedRatingCounts", ratingCounts);

        } catch (IllegalStateException ex) {

            getServletContext().log(
                    "Unable to load Staff review management.",
                    ex
            );

            response.setStatus(
                    HttpServletResponse.SC_SERVICE_UNAVAILABLE
            );

            request.setAttribute(
                    "reviewLoadError",
                    "Review data is temporarily unavailable. "
                    + "Please try again later."
            );
        }

        request.setAttribute("reviewManagement", true);
        request.getRequestDispatcher(
                "/WEB-INF/reports/reviews.jsp"
        ).forward(request, response);
    }

    @Override
    protected void doPost(
            HttpServletRequest request,
            HttpServletResponse response)
            throws ServletException, IOException {

        // Moderation is handled by /staff/reviews/moderate.
        response.sendError(
                HttpServletResponse.SC_METHOD_NOT_ALLOWED
        );
    }

    @Override
    public String getServletInfo() {
        return "Admin review management.";
    }
}
