package controller;

import dao.BookingDAO;
import dao.ReviewDAO;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import model.Customer;
import model.Review;
import model.User;
import util.AuthSupport;

@WebServlet(name = "ReviewServlet", urlPatterns = {"/review"})
public class ReviewServlet extends HttpServlet {
    private static final long serialVersionUID = 1L;
    private static final DateTimeFormatter STAY_DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        handleReview(request, response, false);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.setCharacterEncoding("UTF-8");
        handleReview(request, response, true);
    }

    private void handleReview(HttpServletRequest request, HttpServletResponse response, boolean submit)
            throws ServletException, IOException {
        AuthSupport.noStore(response);
        HttpSession session = request.getSession(false);
        if (session == null || !(session.getAttribute("loggedUser") instanceof User)) {
            response.sendRedirect(request.getContextPath() + "/login");
            return;
        }
        User user = (User) session.getAttribute("loggedUser");
        Object account = session.getAttribute("customer");
        if (!"customer".equalsIgnoreCase(user.getRole()) || !(account instanceof Customer)) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        if (submit && !AuthSupport.checkCsrf(request, response)) {
            return;
        }

        Integer bookingId = positiveInt(request.getParameter("booking-id"));
        if (bookingId == null) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST);
            return;
        }
        int customerId = ((Customer) account).getCustomerID();
        Integer historyPage = positiveInt(request.getParameter("page"));
        String history = request.getContextPath() + "/history?view=bookings"
                + (historyPage == null ? "" : "&page=" + historyPage);
        String reviewUrl = request.getContextPath() + "/review?booking-id=" + bookingId
                + (historyPage == null ? "" : "&page=" + historyPage);

        ReviewDAO reviews = new ReviewDAO();
        Review existing = reviews.getCustomerReviewForBooking(bookingId, customerId);
        if (submit && existing != null) {
            response.sendRedirect(reviewUrl);
            return;
        }
        try {
            if (existing == null && !reviews.canCustomerReview(bookingId, customerId)) {
                response.sendRedirect(history + "&message=review-unavailable");
                return;
            }
        } catch (IllegalStateException ex) {
            getServletContext().log("Unable to check review eligibility", ex);
            response.sendError(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
            return;
        }

        if (submit && saveReview(request, response, reviews, bookingId, customerId, reviewUrl)) {
            return;
        }

        AuthSupport.token(session);
        request.setAttribute("bookingId", bookingId);
        request.setAttribute("historyPage", historyPage);
        request.setAttribute("historyUrl", history);
        request.setAttribute("existingReview", existing);
        request.setAttribute("maxCommentLength", ReviewDAO.MAX_COMMENT_LENGTH);
        var rooms = new BookingDAO().getBookingDetails(bookingId);
        if (!rooms.isEmpty()) {
            var firstRoom = rooms.get(0);
            request.setAttribute("roomName", firstRoom.getRoomTypeName());
            request.setAttribute("otherRoomCount", rooms.size() - 1);
            request.setAttribute("stayDates", firstRoom.getCheckInDate().format(STAY_DATE)
                    + " – " + firstRoom.getCheckOutDate().format(STAY_DATE));
        }
        request.getRequestDispatcher("/WEB-INF/review/write-review.jsp").forward(request, response);
    }

    private boolean saveReview(HttpServletRequest request, HttpServletResponse response,
            ReviewDAO reviews, int bookingId, int customerId, String reviewUrl) throws IOException {
        Integer rating = positiveInt(request.getParameter("star"));
        String comment = request.getParameter("comment");
        if (comment != null) {
            comment = comment.replace("\r\n", "\n").replace('\r', '\n');
        }
        request.setAttribute("selectedRating", rating);
        if (comment != null && comment.length() <= ReviewDAO.MAX_COMMENT_LENGTH) {
            request.setAttribute("reviewComment", comment);
        }
        if (rating == null || rating > 5) {
            request.setAttribute("reviewError", "Hãy chọn từ 1 đến 5 sao.");
        } else if (comment == null || comment.isBlank()) {
            request.setAttribute("reviewError", "Hãy viết đánh giá của bạn.");
        } else if (comment.length() > ReviewDAO.MAX_COMMENT_LENGTH) {
            request.setAttribute("reviewError", "Đánh giá tối đa 100 ký tự.");
        } else if (reviews.addReview(bookingId, customerId, comment, BigDecimal.valueOf(rating))) {
            response.sendRedirect(reviewUrl + "&submitted=1");
            return true;
        } else if (reviews.getCustomerReviewForBooking(bookingId, customerId) != null) {
            response.sendRedirect(reviewUrl);
            return true;
        } else {
            request.setAttribute("reviewError", "Chưa thể gửi đánh giá. Vui lòng thử lại.");
            response.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
            return false;
        }
        response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
        return false;
    }

    private Integer positiveInt(String value) {
        try {
            int number = Integer.parseInt(value);
            return number > 0 ? number : null;
        } catch (NumberFormatException ex) {
            return null;
        }
    }
}
