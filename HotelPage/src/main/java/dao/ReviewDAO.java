package dao;

import db.DBContext;
import util.RoomOccupancySql;

import java.math.BigDecimal;
import java.math.RoundingMode;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import java.time.LocalDateTime;

import java.util.ArrayList;
import java.util.List;

import model.Booking;
import model.Customer;
import model.Review;
import model.User;

public class ReviewDAO extends DBContext {
    public static final int MAX_COMMENT_LENGTH = 100;
    // Keep historical ratings in storage while using whole-star buckets in Staff views.
    private static final String STAFF_RATING = "CAST(ROUND(r.Star, 0) AS int)";
    private static final String ELIGIBLE_STAY = " AND b.Status IN ('checked_out', 'completed') "
            + "AND b.TotalPrice <= COALESCE((SELECT SUM(p.Amount - COALESCE(p.RefundedAmount, 0))"
            + " FROM Payment p WHERE p.BookingID = b.BookingID AND p.PaymentStatus IN ('paid', 'refunded')), 0) "
            + "AND NOT EXISTS (SELECT 1 FROM Review r WHERE r.BookingID = b.BookingID)";

    public static boolean isReviewableStatus(String status) {
        return "checked_out".equals(status) || "completed".equals(status);
    }

    public static boolean isValidRating(BigDecimal star) {
        return star != null && star.compareTo(BigDecimal.ONE) >= 0
                && star.compareTo(BigDecimal.valueOf(5)) <= 0 && star.stripTrailingZeros().scale() <= 0;
    }

    /*
     * =========================================================
     * 1. ADD REVIEW
     *
     * New review always starts as pending.
     * =========================================================
     */
    public boolean addReview(
            int bookingId,
            int customerId,
            String comment,
            BigDecimal star) {

        if (bookingId <= 0 || customerId <= 0 || comment == null || comment.isBlank()
                || comment.length() > MAX_COMMENT_LENGTH || !isValidRating(star)) {
            return false;
        }

        String checkSql = "SELECT b.BookingID FROM Booking b WITH (UPDLOCK, HOLDLOCK)"
                + " WHERE b.BookingID = ? AND b.CustomerID = ?" + ELIGIBLE_STAY;

        String insertSql
                = "INSERT INTO Review "
                + "(BookingID, Comment, Star, ReviewStatus) "
                + "VALUES (?, ?, ?, 'pending')";

        try (Connection conn = getConnection()) {

            conn.setAutoCommit(false);

            try {
                // Lock booking while validating eligibility.
                boolean eligible;

                try (PreparedStatement ps
                        = conn.prepareStatement(checkSql)) {

                    ps.setInt(1, bookingId);
                    ps.setInt(2, customerId);

                    try (ResultSet rs = ps.executeQuery()) {
                        eligible = rs.next();
                    }
                }

                if (!eligible) {
                    conn.rollback();
                    return false;
                }

                // Create review on the same connection.
                try (PreparedStatement ps
                        = conn.prepareStatement(insertSql)) {

                    ps.setInt(1, bookingId);
                    ps.setString(2, comment.trim());
                    ps.setBigDecimal(3, star);

                    if (ps.executeUpdate() != 1) {
                        conn.rollback();
                        return false;
                    }
                }

                conn.commit();
                return true;

            } catch (SQLException ex) {
                try {
                    conn.rollback();
                } catch (SQLException rollbackEx) {
                    ex.addSuppressed(rollbackEx);
                }

                ex.printStackTrace();
                return false;
            }

        } catch (SQLException ex) {
            ex.printStackTrace();
            return false;
        }
    }


    /*
     * =========================================================
     * 2. CHECK WHETHER BOOKING WAS REVIEWED
     * =========================================================
     */
    public boolean isBookingReviewed(
            int bookingId) {

        String sql
                = "SELECT 1 "
                + "FROM Review "
                + "WHERE BookingID = ?";

        try (Connection conn = getConnection(); PreparedStatement ps
                = conn.prepareStatement(sql)) {

            ps.setInt(
                    1,
                    bookingId
            );

            try (ResultSet rs
                    = ps.executeQuery()) {

                return rs.next();
            }

        } catch (SQLException e) {

            e.printStackTrace();
            return false;
        }
    }

    /**
     * Fetch a customer's existing review for the specific booking and room,
     * including pending/rejected.
     */
    public Review getCustomerReviewForBooking(int bookingId, int customerId) {
        String sql = "SELECT TOP 1 r.ReviewID, r.Comment, r.Star, r.ReviewDate, r.ReviewStatus "
                + "FROM Review r JOIN Booking b ON b.BookingID = r.BookingID "
                + "WHERE b.BookingID = ? AND b.CustomerID = ? "
                + "ORDER BY r.ReviewID DESC";
        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, bookingId);
            ps.setInt(2, customerId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    Review review = new Review();
                    review.setReviewID(rs.getInt("ReviewID"));
                    review.setComment(rs.getString("Comment"));
                    review.setStar(rs.getBigDecimal("Star"));
                    java.sql.Timestamp date = rs.getTimestamp("ReviewDate");
                    if (date != null) {
                        review.setReviewDate(date.toLocalDateTime());
                    }
                    review.setReviewStatus(rs.getString("ReviewStatus"));
                    return review;
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return null;
    }

    /*
     * =========================================================
     * 3. PUBLIC APPROVED REVIEWS FOR ROOM
     *
     * Important:
     * RoomNumber is now in BookingDetail.
     * Only approved reviews are public.
     * =========================================================
     */
    public List<Review> getReviewsByRoomNumber(
            int roomNumber) {

        List<Review> list
                = new ArrayList<>();

        String sql
                = "SELECT DISTINCT "
                + "r.ReviewID, "
                + "r.Comment, "
                + "r.Star, "
                + "r.ReviewDate, "
                + "r.ReviewStatus, "
                + "b.BookingID, "
                + "b.BookingDate, "
                + "b.Status AS BookingStatus, "
                + "b.TotalPrice, "
                + "b.SpecialRequest, "
                + "b.CancellationDate, "
                + "b.CancellationReason, "
                + "c.CustomerID, "
                + "c.FirstName, "
                + "c.LastName, "
                + "c.Email, "
                + "c.Phone, "
                + "c.Country, "
                + "c.City, "
                + "c.Street, "
                + "c.Avatar, "
                + "u.UserID, "
                + "u.Username, "
                + "u.Password, "
                + "u.Role, "
                + "u.DisplayName "
                + "FROM Review r "
                + "JOIN Booking b "
                + "ON b.BookingID = r.BookingID "
                + "JOIN BookingDetail bd "
                + "ON bd.BookingID = b.BookingID "
                + "JOIN Customer c "
                + "ON c.CustomerID = b.CustomerID "
                + "JOIN [User] u "
                + "ON u.UserID = c.UserID "
                + "WHERE bd.RoomNumber = ? "
                + "AND r.ReviewStatus = 'approved' "
                + "ORDER BY r.ReviewDate DESC, "
                + "r.ReviewID DESC";

        try (Connection conn = getConnection(); PreparedStatement ps
                = conn.prepareStatement(sql)) {

            ps.setInt(
                    1,
                    roomNumber
            );

            try (ResultSet rs
                    = ps.executeQuery()) {

                while (rs.next()) {

                    list.add(
                            mapReview(
                                    conn,
                                    rs
                            )
                    );
                }
            }

        } catch (SQLException e) {

            e.printStackTrace();
        }

        return list;
    }

    public List<Review> getReviewsByRoomTypeId(
            int roomTypeId) {

        List<Review> list
                = new ArrayList<>();

        String sql
                = "SELECT "
                + "r.ReviewID, "
                + "r.Comment, "
                + "r.Star, "
                + "r.ReviewDate, "
                + "r.ReviewStatus, "
                + "b.BookingID, "
                + "b.BookingDate, "
                + "b.Status AS BookingStatus, "
                + "b.TotalPrice, "
                + "b.SpecialRequest, "
                + "b.CancellationDate, "
                + "b.CancellationReason, "
                + "c.CustomerID, "
                + "c.FirstName, "
                + "c.LastName, "
                + "c.Email, "
                + "c.Phone, "
                + "c.Country, "
                + "c.City, "
                + "c.Street, "
                + "c.Avatar, "
                + "u.UserID, "
                + "u.Username, "
                + "u.Password, "
                + "u.Role, "
                + "u.DisplayName "
                + "FROM Review r "
                + "JOIN Booking b "
                + "ON b.BookingID = r.BookingID "
                + "JOIN Customer c "
                + "ON c.CustomerID = b.CustomerID "
                + "JOIN [User] u "
                + "ON u.UserID = c.UserID "
                + "WHERE r.ReviewStatus = 'approved' AND EXISTS ("
                + "SELECT 1 FROM BookingDetail bd LEFT JOIN Room rm ON rm.RoomNumber = bd.RoomNumber "
                + "WHERE bd.BookingID = r.BookingID AND " + RoomOccupancySql.historicalType("bd", "rm") + " = ?) "
                + "ORDER BY r.ReviewDate DESC, "
                + "r.ReviewID DESC";

        try (Connection conn = getConnection(); PreparedStatement ps
                = conn.prepareStatement(sql)) {

            ps.setInt(
                    1,
                    roomTypeId
            );

            try (ResultSet rs
                    = ps.executeQuery()) {

                while (rs.next()) {

                    list.add(
                            mapReview(
                                    conn,
                                    rs
                            )
                    );
                }
            }

        } catch (SQLException e) {

            e.printStackTrace();
        }

        return list;
    }

    /*
     * =========================================================
     * 4. AVERAGE STAR FOR ROOM
     *
     * Only approved reviews count.
     * =========================================================
     */
    public BigDecimal getAverageStarByRoomNumber(
            int roomNumber) {

        String sql
                = "SELECT AVG(r.Star) AS AvgStar "
                + "FROM Review r "
                + "JOIN Booking b "
                + "ON b.BookingID = r.BookingID "
                + "JOIN BookingDetail bd "
                + "ON bd.BookingID = b.BookingID "
                + "WHERE bd.RoomNumber = ? "
                + "AND r.ReviewStatus = 'approved'";

        try (Connection conn = getConnection(); PreparedStatement ps
                = conn.prepareStatement(sql)) {

            ps.setInt(
                    1,
                    roomNumber
            );

            try (ResultSet rs
                    = ps.executeQuery()) {

                if (rs.next()) {

                    BigDecimal avg
                            = rs.getBigDecimal(
                                    "AvgStar"
                            );

                    if (avg != null) {

                        return avg.setScale(
                                1,
                                RoundingMode.HALF_UP
                        );
                    }
                }
            }

        } catch (SQLException e) {

            e.printStackTrace();
        }

        return BigDecimal.ZERO
                .setScale(1);
    }

    /**
     * Loads all reviews.
     *
     * Returns an empty list only when the query succeeds without results.
     * Database failures are propagated to the calling servlet.
     */
    public List<Review> getReviewPage(Integer rating, String reviewStatus, int page, int pageSize) {
        List<Review> reviews = new ArrayList<>();

        String sql
                = "SELECT "
                + "r.ReviewID, "
                + "r.Comment, "
                + STAFF_RATING + " AS Star, "
                + "r.ReviewDate, "
                + "r.ReviewStatus, "
                + "b.BookingID, "
                + "b.BookingDate, "
                + "b.Status AS BookingStatus, "
                + "b.TotalPrice, "
                + "b.SpecialRequest, "
                + "b.CancellationDate, "
                + "b.CancellationReason, "
                + "c.CustomerID, "
                + "c.FirstName, "
                + "c.LastName, "
                + "c.Email, "
                + "c.Phone, "
                + "c.Country, "
                + "c.City, "
                + "c.Street, "
                + "c.Avatar, "
                + "u.UserID, "
                + "u.Username, "
                + "u.Password, "
                + "u.Role, "
                + "u.DisplayName "
                + "FROM Review r "
                + "JOIN Booking b ON b.BookingID = r.BookingID "
                + "JOIN Customer c ON c.CustomerID = b.CustomerID "
                + "LEFT JOIN [User] u ON u.UserID = c.UserID "
                + "WHERE (? IS NULL OR " + STAFF_RATING + " = ?) AND (? IS NULL OR r.ReviewStatus = ?) "
                + "ORDER BY "
                + "CASE r.ReviewStatus "
                + "    WHEN 'pending' THEN 1 "
                + "    WHEN 'approved' THEN 2 "
                + "    WHEN 'rejected' THEN 3 "
                + "    ELSE 4 "
                + "END, "
                + "r.ReviewDate DESC, "
                + "r.ReviewID DESC OFFSET ? ROWS FETCH NEXT ? ROWS ONLY";

        try (Connection connection = getConnection(); PreparedStatement statement
                = connection.prepareStatement(sql)) {
            statement.setObject(1, rating, java.sql.Types.INTEGER);
            statement.setObject(2, rating, java.sql.Types.INTEGER);
            statement.setString(3, reviewStatus);
            statement.setString(4, reviewStatus);
            statement.setLong(5, (long) (page - 1) * pageSize);
            statement.setInt(6, pageSize);
            try (ResultSet rs = statement.executeQuery()) {

                while (rs.next()) {
                    reviews.add(mapReview(connection, rs));
                }

                return reviews;
            }

        } catch (SQLException ex) {
            throw new IllegalStateException(
                    "Unable to load review records.",
                    ex
            );
        }
    }

    public List<RatingCount> getRatingCounts() {
        String sql = "SELECT r.ReviewStatus, " + STAFF_RATING + " AS Star, COUNT(*) AS Total"
                + " FROM Review r GROUP BY r.ReviewStatus, " + STAFF_RATING;
        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql);
                ResultSet rs = ps.executeQuery()) {
            List<RatingCount> counts = new ArrayList<>();
            while (rs.next()) {
                counts.add(new RatingCount(rs.getString("ReviewStatus"), rs.getInt("Star"),
                        rs.getInt("Total")));
            }
            return counts;
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to load review counts.", ex);
        }
    }

    public static final class RatingCount {
        public final String status;
        public final int rating;
        public final int total;

        private RatingCount(String status, int rating, int total) {
            this.status = status;
            this.rating = rating;
            this.total = total;
        }
    }

    /*
     * =========================================================
     * 6. APPROVE REVIEW
     * =========================================================
     */
    public boolean approveReview(
            int reviewId) {

        return updateReviewStatus(
                reviewId,
                "approved"
        );
    }

    /*
     * =========================================================
     * 7. REJECT REVIEW
     * =========================================================
     */
    public boolean rejectReview(
            int reviewId) {

        return updateReviewStatus(
                reviewId,
                "rejected"
        );
    }

    /*
     * =========================================================
     * 8. UPDATE REVIEW STATUS
     * =========================================================
     */
    public boolean updateReviewStatus(
            int reviewId,
            String status) {

        if (!isValidReviewStatus(
                status)) {

            return false;
        }

        String sql
                = "UPDATE Review "
                + "SET ReviewStatus = ? "
                + "WHERE ReviewID = ? "
                + "AND ReviewStatus = 'pending'";

        try (Connection conn = getConnection(); PreparedStatement ps
                = conn.prepareStatement(sql)) {

            ps.setString(
                    1,
                    status
            );

            ps.setInt(
                    2,
                    reviewId
            );

            return ps.executeUpdate() > 0;

        } catch (SQLException e) {

            e.printStackTrace();
            return false;
        }
    }

    /*
     * =========================================================
     * 9. CHECK REVIEW OWNERSHIP / ELIGIBILITY
     *
     * Customer may review only:
     * - their own booking
     * - fully paid booking after checkout
     * - no existing review
     * =========================================================
     */
    public boolean canCustomerReview(int bookingId, int customerId) {
        String sql = "SELECT 1 FROM Booking b WHERE b.BookingID = ? AND b.CustomerID = ?" + ELIGIBLE_STAY;
        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, bookingId);
            ps.setInt(2, customerId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to check review eligibility.", ex);
        }
    }

    /*
     * =========================================================
     * 10. MAP REVIEW
     * =========================================================
     */
    private Review mapReview(
            Connection conn,
            ResultSet rs)
            throws SQLException {

        User user
                = new User(
                        rs.getInt(
                                "UserID"
                        ),
                        rs.getString(
                                "Username"
                        ),
                        rs.getString(
                                "Password"
                        ),
                        rs.getString(
                                "Role"
                        )
                );

        user.setDisplayName(
                rs.getString(
                        "DisplayName"
                )
        );

        Customer customer
                = new Customer(
                        rs.getInt(
                                "CustomerID"
                        ),
                        rs.getString(
                                "FirstName"
                        ),
                        rs.getString(
                                "LastName"
                        ),
                        rs.getString(
                                "Email"
                        ),
                        rs.getString(
                                "Phone"
                        ),
                        rs.getString(
                                "Country"
                        ),
                        rs.getString(
                                "City"
                        ),
                        rs.getString(
                                "Street"
                        ),
                        rs.getString(
                                "Avatar"
                        ),
                        user
                );

        Booking booking
                = new Booking();

        booking.setId(
                rs.getInt(
                        "BookingID"
                )
        );

        booking.setCustomer(
                customer
        );

        if (rs.getTimestamp(
                "BookingDate") != null) {

            booking.setBookingDate(
                    rs.getTimestamp(
                            "BookingDate"
                    ).toLocalDateTime()
            );
        }

        booking.setStatus(
                rs.getString(
                        "BookingStatus"
                )
        );

        booking.setTotalPrice(
                rs.getBigDecimal(
                        "TotalPrice"
                )
        );

        booking.setSpecialRequest(
                rs.getString(
                        "SpecialRequest"
                )
        );

        if (rs.getTimestamp(
                "CancellationDate") != null) {

            booking.setCancellationDate(
                    rs.getTimestamp(
                            "CancellationDate"
                    ).toLocalDateTime()
            );
        }

        booking.setCancellationReason(
                rs.getString(
                        "CancellationReason"
                )
        );

        booking.setDetails(
                getBookingDetails(
                        conn,
                        booking.getId()
                )
        );

        Review review
                = new Review();

        review.setReviewID(
                rs.getInt(
                        "ReviewID"
                )
        );

        review.setBooking(
                booking
        );

        review.setComment(
                rs.getString(
                        "Comment"
                )
        );

        review.setStar(
                rs.getBigDecimal(
                        "Star"
                )
        );

        if (rs.getTimestamp(
                "ReviewDate") != null) {

            review.setReviewDate(
                    rs.getTimestamp(
                            "ReviewDate"
                    ).toLocalDateTime()
            );
        }

        review.setReviewStatus(
                rs.getString(
                        "ReviewStatus"
                )
        );

        return review;
    }

    /*
     * Avoid opening a second connection
     * while mapping review.
     */
    private List<model.BookingDetail>
            getBookingDetails(
                    Connection conn,
                    int bookingId)
            throws SQLException {

        List<model.BookingDetail> list
                = new ArrayList<>();

        String sql = "SELECT d.BookingDetailID,d.BookingID,CASE WHEN d.IsProvisionalRoom=0 THEN COALESCE(d.AssignedRoomNumber,d.RoomNumber) END AS RoomNumber,d.CheckInDate,d.CheckOutDate,"
                + "d.PricePerNight,d.GuestCount,d.SpecialRequest,d.BookedRoomTypeName AS RoomTypeName "
                + "FROM BookingDetail d "
                + "WHERE d.BookingID=? ORDER BY d.BookingDetailID";

        try (PreparedStatement ps
                = conn.prepareStatement(sql)) {

            ps.setInt(
                    1,
                    bookingId
            );

            try (ResultSet rs
                    = ps.executeQuery()) {

                while (rs.next()) {

                    model.BookingDetail detail
                            = new model.BookingDetail();

                    detail.setId(
                            rs.getInt(
                                    "BookingDetailID"
                            )
                    );

                    detail.setBookingId(
                            rs.getInt(
                                    "BookingID"
                            )
                    );

                    detail.setRoomNumber(rs.getObject("RoomNumber", Integer.class));
                    detail.setRoomTypeName(rs.getString("RoomTypeName"));

                    detail.setCheckInDate(
                            rs.getObject(
                                    "CheckInDate",
                                    java.time.LocalDate.class
                            )
                    );

                    detail.setCheckOutDate(
                            rs.getObject(
                                    "CheckOutDate",
                                    java.time.LocalDate.class
                            )
                    );

                    detail.setPricePerNight(
                            rs.getBigDecimal(
                                    "PricePerNight"
                            )
                    );

                    detail.setGuestCount(
                            rs.getInt(
                                    "GuestCount"
                            )
                    );

                    detail.setSpecialRequest(
                            rs.getString(
                                    "SpecialRequest"
                            )
                    );

                    list.add(
                            detail
                    );
                }
            }
        }

        return list;
    }

    private boolean isValidReviewStatus(
            String status) {

        return "pending".equals(status)
                || "approved".equals(status)
                || "rejected".equals(status);
    }

    public String getReviewStatusById(int reviewId) {

        if (reviewId <= 0) {
            return null;
        }

        String sql = "SELECT ReviewStatus "
                + "FROM Review "
                + "WHERE ReviewID = ?";

        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, reviewId);

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getString("ReviewStatus");
                }
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return null;
    }

    public String getApprovedReviewAvatar(int reviewId) {
        String sql
                = "SELECT c.Avatar "
                + "FROM Review r "
                + "JOIN Booking b ON r.BookingID = b.BookingID "
                + "JOIN Customer c ON b.CustomerID = c.CustomerID "
                + "WHERE r.ReviewID = ? "
                + "AND r.ReviewStatus = 'approved'";

        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, reviewId);

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getString("Avatar");
                }
            }

        } catch (SQLException e) {
            throw new IllegalStateException(
                    "Unable to load review avatar", e);
        }

        return null;
    }

}
