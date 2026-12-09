package controller;

import dao.ReviewDAO;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Set;
import model.User;
import util.AuthSupport;

@WebServlet(name = "AdminReviewServlet", urlPatterns = {"/staff/reviews", "/admin/reviews"})
public class AdminReviewServlet extends HttpServlet {
    private static final long serialVersionUID = 1L;
    private static final int PAGE_SIZE = 10;
    private static final Set<String> REVIEW_STATUSES = Set.of("pending", "approved", "rejected");

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        AuthSupport.noStore(response);
        HttpSession session = request.getSession(false);
        Object account = session == null ? null : session.getAttribute("loggedUser");
        if (!(account instanceof User)) {
            response.sendRedirect(request.getContextPath() + "/login");
            return;
        }
        if (!AuthSupport.canModerateReviews(((User) account).getRole())) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }

        String ratingParam = AuthSupport.text(request.getParameter("rating"));
        if (!ratingParam.isEmpty() && !ratingParam.matches("[1-5]")) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST);
            return;
        }
        Integer rating = ratingParam.isEmpty() ? null : Integer.valueOf(ratingParam);
        String status = AuthSupport.text(request.getParameter("reviewStatus"));
        String reviewStatus = REVIEW_STATUSES.contains(status) ? status : null;

        if (session.getAttribute("reviewModerationCsrfToken") == null) {
            byte[] randomBytes = new byte[32];
            new SecureRandom().nextBytes(randomBytes);
            session.setAttribute("reviewModerationCsrfToken",
                    Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes));
        }

        request.setAttribute("selectedRating", rating);
        request.setAttribute("selectedStatus", reviewStatus);
        try {
            loadReviewPage(request, rating, reviewStatus);
        } catch (IllegalStateException ex) {
            getServletContext().log("Unable to load Staff review management.", ex);
            response.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
            request.setAttribute("reviewLoadError", true);
        }
        request.getRequestDispatcher("/WEB-INF/reports/reviews.jsp").forward(request, response);
    }

    private void loadReviewPage(HttpServletRequest request, Integer rating, String reviewStatus) {
        ReviewDAO dao = new ReviewDAO();
        int[] approvedRatings = new int[6];
        int total = 0;
        int approved = 0;
        int awaitingOrRejected = 0;
        int matched = 0;
        long sum = 0;
        for (ReviewDAO.RatingCount group : dao.getRatingCounts()) {
            total += group.total;
            if ("approved".equals(group.status)) {
                approved += group.total;
                sum += (long) group.rating * group.total;
                approvedRatings[group.rating] += group.total;
            } else if ("pending".equals(group.status) || "rejected".equals(group.status)) {
                awaitingOrRejected += group.total;
            }

            if ((reviewStatus == null || reviewStatus.equals(group.status))
                    && (rating == null || group.rating == rating)) {
                matched += group.total;
            }
        }

        int pages = Math.max(1, (int) Math.ceil(matched / (double) PAGE_SIZE));
        int page = Math.min(pages, parsePage(request.getParameter("page")));
        request.setAttribute("reviews", dao.getReviewPage(rating, reviewStatus, page, PAGE_SIZE));
        request.setAttribute("totalReviews", total);
        request.setAttribute("approvedCount", approved);
        request.setAttribute("awaitingOrRejected", awaitingOrRejected);
        request.setAttribute("approvedAverage",
                approved == 0 ? null : BigDecimal.valueOf(sum).divide(BigDecimal.valueOf(approved), 1, RoundingMode.HALF_UP));
        request.setAttribute("approvedRatingCounts", approvedRatings);
        request.setAttribute("currentPage", page);
        request.setAttribute("totalPages", pages);
        if (pages > 1) {
            String filters = (rating == null ? "" : "&rating=" + rating)
                    + (reviewStatus == null ? "" : "&reviewStatus=" + reviewStatus);
            String pageUrl = request.getContextPath() + "/staff/reviews?page=";
            request.setAttribute("firstPageUrl", pageUrl + 1 + filters);
            request.setAttribute("previousPageUrl", pageUrl + (page - 1) + filters);
            request.setAttribute("nextPageUrl", pageUrl + (page + 1) + filters);
            request.setAttribute("lastPageUrl", pageUrl + pages + filters);
        }
    }

    private int parsePage(String value) {
        try {
            return Math.max(1, Integer.parseInt(value));
        } catch (NumberFormatException ex) {
            return 1;
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        response.sendError(HttpServletResponse.SC_METHOD_NOT_ALLOWED);
    }
}
