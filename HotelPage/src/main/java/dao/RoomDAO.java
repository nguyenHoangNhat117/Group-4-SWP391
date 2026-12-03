package dao;

import util.RoomOccupancySql;

import db.DBContext;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import model.Room;
import model.RoomType;
import util.ReportPeriod;

public class RoomDAO extends DBContext {

    public static final int MAX_HOTEL_FLOORS = 9;
    public static final int MAX_ROOMS_PER_FLOOR = 99;
    public static final int PRESIDENTIAL_FLOOR = 5;
    private static final String ADMIN_ROOM_FILTER = " WHERE (? IS NULL OR r.RoomTypeID = ?)"
            + " AND (? IS NULL OR r.RoomNumber = ?) ";
    public static final class AvailableType {

        private final RoomType type;
        private final int available;
        private final int maxChildren;
        private final int reviewCount;
        private final java.math.BigDecimal rating;
        private final Integer readyNow;

        private AvailableType(RoomType type, int available, int maxChildren, int reviewCount,
                java.math.BigDecimal rating, Integer readyNow) {
            this.type = type;
            this.available = available;
            this.maxChildren = maxChildren;
            this.reviewCount = reviewCount;
            this.rating = rating;
            this.readyNow = readyNow;
        }

        public RoomType getType() {
            return type;
        }

        public int getAvailable() {
            return available;
        }

        public int getMaxChildren() {
            return maxChildren;
        }

        public int getReviewCount() {
            return reviewCount;
        }

        public java.math.BigDecimal getRating() {
            return rating;
        }

        public Integer getReadyNow() {
            return readyNow;
        }

        AvailableType withReadyNow(int count) {
            return new AvailableType(type, available, maxChildren, reviewCount, rating, count);
        }
    }

    public List<AvailableType> findRoomSelectionTypes(LocalDate from, LocalDate to, int adults,
            int children, String sort) throws SQLException {
        List<AvailableType> types = findAvailableTypes(from, to, adults, null, model.RoomPriceBand.ALL, sort);
        types.removeIf(type -> type.getMaxChildren() < children);
        return types;
    }

    public List<AvailableType> findAvailableTypes(LocalDate from, LocalDate to, int guests,
            Integer typeId, model.RoomPriceBand band, String sort) throws SQLException {
        String order;
        switch (sort) {
            case "price_asc":
                order = "rt.PricePerNight ASC, rt.RoomTypeID";
                break;
            case "price_desc":
                order = "rt.PricePerNight DESC, rt.RoomTypeID";
                break;
            case "capacity_desc":
                order = "rt.Capacity DESC, rt.PricePerNight, rt.RoomTypeID";
                break;
            default:
                order = "rt.RoomTypeID";
        }
        String sql = "SELECT rt.*,reviews.ReviewCount,reviews.Rating FROM RoomType rt CROSS APPLY ("
                + "SELECT COUNT(*) AS ReviewCount, CAST(AVG(rv.Star) AS DECIMAL(3,1)) AS Rating "
                + "FROM Review rv WHERE rv.ReviewStatus='approved' AND EXISTS ("
                + "SELECT 1 FROM BookingDetail bd LEFT JOIN Room r ON r.RoomNumber=bd.RoomNumber "
                + "WHERE bd.BookingID=rv.BookingID AND COALESCE(bd.RoomTypeID,r.RoomTypeID)=rt.RoomTypeID)"
                + ") reviews WHERE " + SALE_FILTER + " ORDER BY " + order;
        List<AvailableType> types = new ArrayList<>();
        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            bindSaleFilter(ps, guests, typeId, band);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    int id = rs.getInt("RoomTypeID");
                    int available = RoomTypeInventory.load(conn, id, from, null).available(from, to);
                    if (available == 0) {
                        continue;
                    }
                    RoomType type = new RoomType(id, rs.getString("Name"),
                            rs.getString("Description"), rs.getBigDecimal("PricePerNight"),
                            rs.getInt("Beds"), rs.getInt("Capacity"), rs.getString("Picture"));
                    types.add(new AvailableType(type, available, rs.getInt("MaxChildren"),
                            rs.getInt("ReviewCount"), rs.getBigDecimal("Rating"), null));
                }
            }
        }
        return types;
    }

    public int countAvailableRoomsByType(LocalDate from, LocalDate to, int typeId) throws SQLException {
        try (Connection connection = getConnection()) {
            return countAvailableRoomsByType(connection, from, to, typeId, 1);
        }
    }

    static int countAvailableRoomsByType(Connection connection, LocalDate from, LocalDate to,
            int typeId, int guestsPerRoom) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT 1 FROM RoomType WHERE RoomTypeID=? AND IsActive=1 AND Capacity>=?")) {
            ps.setInt(1, typeId);
            ps.setInt(2, guestsPerRoom);
            try (ResultSet rows = ps.executeQuery()) {
                if (!rows.next()) {
                    return 0;
                }
            }
        }
        return RoomTypeInventory.load(connection, typeId, from, null).available(from, to);
    }

    public java.util.Map<String, String> findCalendarAvailability(LocalDate from, LocalDate to,
            int guests, Integer typeId, model.RoomPriceBand band, int quantity) throws SQLException {
        java.util.Map<LocalDate, LocalDate> limits = new java.util.TreeMap<>();
        List<RoomTypeInventory> inventories = new ArrayList<>();
        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(
                "SELECT rt.RoomTypeID FROM RoomType rt WHERE " + SALE_FILTER)) {
            bindSaleFilter(ps, guests, typeId, band);
            try (ResultSet rows = ps.executeQuery()) {
                while (rows.next()) {
                    inventories.add(RoomTypeInventory.load(conn, rows.getInt(1), from, null));
                }
            }
        }
        for (RoomTypeInventory inventory : inventories) {
            for (LocalDate start = from; start.isBefore(to); start = start.plusDays(1)) {
                LocalDate earliest = limits.getOrDefault(start, start);
                long low = earliest.toEpochDay();
                long high = to.toEpochDay();
                while (low < high) {
                    long day = low + (high - low + 1) / 2;
                    LocalDate end = LocalDate.ofEpochDay(day);
                    if (inventory.reserve(start, end, quantity).size() == quantity) {
                        low = day;
                    } else {
                        high = day - 1;
                    }
                }
                if (low > earliest.toEpochDay()) {
                    limits.put(start, LocalDate.ofEpochDay(low));
                }
            }
        }
        java.util.Map<String, String> availability = new java.util.LinkedHashMap<>();
        limits.forEach((start, end) -> availability.put(start.toString(), end.toString()));
        return availability;
    }

    private static final String SALE_FILTER = "rt.IsActive=1 AND rt.Capacity>=? "
            + "AND (? IS NULL OR rt.RoomTypeID=?) AND (? IS NULL OR rt.PricePerNight>=?) "
            + "AND (? IS NULL OR rt.PricePerNight<?)";

    private static void bindSaleFilter(PreparedStatement ps, int guests, Integer typeId,
            model.RoomPriceBand band) throws SQLException {
        ps.setInt(1, guests);
        ps.setObject(2, typeId, Types.INTEGER);
        ps.setObject(3, typeId, Types.INTEGER);
        ps.setBigDecimal(4, band.getMinimum());
        ps.setBigDecimal(5, band.getMinimum());
        ps.setBigDecimal(6, band.getUpperExclusive());
        ps.setBigDecimal(7, band.getUpperExclusive());
    }

    static int countReadyRooms(Connection connection, int typeId, LocalDate from,
            LocalDate to) throws SQLException {
        String sql = "SELECT COUNT(*) FROM Room r WHERE r.RoomTypeID=? "
                + "AND r.Status='available' AND r.NeedsCleaning=0 AND NOT EXISTS ("
                + "SELECT 1 FROM BookingDetail d JOIN Booking b ON b.BookingID=d.BookingID "
                + "WHERE d.RoomNumber=r.RoomNumber AND (b.Status='checked_in' OR ("
                + RoomOccupancySql.overlaps("b", "d") + ")))";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, typeId);
            statement.setObject(2, to);
            statement.setObject(3, from);
            try (ResultSet rows = statement.executeQuery()) {
                rows.next();
                return rows.getInt(1);
            }
        }
    }

    private static final int PAGE_SIZE = 6;
    private static final String ROOM_HAS_HISTORY = "EXISTS (SELECT 1 FROM BookingDetail d WHERE d.RoomNumber=r.RoomNumber)"
            + " OR EXISTS (SELECT 1 FROM RoomServiceEvent e WHERE e.RoomNumber=r.RoomNumber)";

    public List<AdminRoom> findAdminRooms(Integer typeId, Integer roomNumber, String status, Integer floor) throws SQLException {
        String sql = "SELECT r.RoomNumber,r.RoomTypeID,r.Status,r.NeedsCleaning,r.FloorNumber,"
                + "CASE WHEN EXISTS (SELECT 1 FROM BookingDetail d JOIN Booking b ON b.BookingID=d.BookingID "
                + "WHERE d.RoomNumber=r.RoomNumber AND b.Status='checked_in') THEN 1 ELSE 0 END AS Occupied,"
                + "CASE WHEN " + ROOM_HAS_HISTORY + " THEN 1 ELSE 0 END AS HasHistory FROM Room r"
                + ADMIN_ROOM_FILTER + " AND (? IS NULL OR r.Status=?)"
                + " AND (? IS NULL OR COALESCE(r.FloorNumber,0)=?) ORDER BY r.RoomNumber";
        List<AdminRoom> rooms = new ArrayList<>();
        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            bindAdminRoomFilter(ps, typeId, roomNumber);
            ps.setString(5, status);
            ps.setString(6, status);
            ps.setObject(7, floor, Types.INTEGER);
            ps.setObject(8, floor, Types.INTEGER);
            try (ResultSet rows = ps.executeQuery()) {
                while (rows.next()) {
                    rooms.add(new AdminRoom(rows));
                }
            }
        }
        return rooms;
    }

    public static final class AdminRoom {
        private final int roomNumber;
        private final int typeId;
        private final String status;
        private final boolean needsCleaning;
        private final boolean occupied;
        private final boolean hasHistory;
        private final Integer floorNumber;

        private AdminRoom(ResultSet row) throws SQLException {
            roomNumber = row.getInt("RoomNumber");
            typeId = row.getInt("RoomTypeID");
            status = row.getString("Status");
            needsCleaning = row.getBoolean("NeedsCleaning");
            occupied = row.getBoolean("Occupied");
            hasHistory = row.getBoolean("HasHistory");
            floorNumber = row.getObject("FloorNumber", Integer.class);
        }

        public int getRoomNumber() { return roomNumber; }
        public int getTypeId() { return typeId; }
        public String getStatus() { return status; }
        public boolean isNeedsCleaning() { return needsCleaning; }
        public boolean isOccupied() { return occupied; }
        public boolean isHasHistory() { return hasHistory; }
        public Integer getFloorNumber() { return floorNumber; }
        public boolean isNumberMatchesFloor() {
            return floorNumber == null || matchesFloorNumber(roomNumber, floorNumber);
        }
    }

    /*
     * =========================================================
     * 1. GET TOTAL ROOM PAGES
     * Used by Admin Room Management.
     * =========================================================
     */
    public int getTotalPages(Integer roomTypeId, Integer roomNumber) throws SQLException {
        return getTotalPages(roomTypeId, roomNumber, null);
    }

    public int getTotalPages(Integer roomTypeId, Integer roomNumber, String status) throws SQLException {
        String sql = "SELECT COUNT(*) FROM Room r" + ADMIN_ROOM_FILTER + " AND (? IS NULL OR r.Status=?) ";
        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            bindAdminRoomFilter(ps, roomTypeId, roomNumber);
            ps.setString(5, status);
            ps.setString(6, status);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return (int) Math.ceil(rs.getInt(1) / (double) PAGE_SIZE);
            }
        }
    }

    private void bindAdminRoomFilter(PreparedStatement ps, Integer roomTypeId, Integer roomNumber)
            throws SQLException {
        ps.setObject(1, roomTypeId, Types.INTEGER);
        ps.setObject(2, roomTypeId, Types.INTEGER);
        ps.setObject(3, roomNumber, Types.INTEGER);
        ps.setObject(4, roomNumber, Types.INTEGER);
    }

    /*
     * =========================================================
     * 2. GET ALL ROOMS
     * =========================================================
     */
    public List<Room> getAll() {
        List<Room> rooms = new ArrayList<>();

        String sql = "SELECT "
                + "r.RoomNumber, "
                + "r.Status, "
                + "rt.RoomTypeID, "
                + "rt.Name, "
                + "rt.Description, "
                + "rt.PricePerNight, "
                + "rt.Beds, "
                + "rt.Capacity, "
                + "rt.Picture "
                + "FROM Room r "
                + "JOIN RoomType rt "
                + "ON rt.RoomTypeID = r.RoomTypeID "
                + "ORDER BY r.RoomNumber";

        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                rooms.add(mapRoom(rs));
            }
        } catch (SQLException ex) {
            Logger.getLogger(RoomDAO.class.getName()).log(Level.SEVERE, null, ex);
        }

        return rooms;
    }

    /*
     * =========================================================
     * 3. GET PAGINATED ROOM LIST
     * Admin management.
     * =========================================================
     */
    public List<Room> getPage(int index, Integer roomTypeId, Integer roomNumber) throws SQLException {
        return getPage(index, roomTypeId, roomNumber, null, null);
    }

    public List<Room> getPage(int index, Integer roomTypeId, Integer roomNumber, String status, String sort) throws SQLException {
        List<Room> rooms = new ArrayList<>();

        if (index < 1) {
            index = 1;
        }

        String sql = "SELECT "
                + "r.RoomNumber, "
                + "r.Status, "
                + "rt.RoomTypeID, "
                + "rt.Name, "
                + "rt.Description, "
                + "rt.PricePerNight, "
                + "rt.Beds, "
                + "rt.Capacity, "
                + "rt.Picture "
                + "FROM Room r "
                + "JOIN RoomType rt "
                + "ON rt.RoomTypeID = r.RoomTypeID "
                + ADMIN_ROOM_FILTER + " AND (? IS NULL OR r.Status=?) "
                + "ORDER BY " + ("asc".equals(sort) ? "rt.PricePerNight ASC, " : "desc".equals(sort) ? "rt.PricePerNight DESC, " : "") + "r.RoomNumber "
                + "OFFSET ? ROWS "
                + "FETCH NEXT ? ROWS ONLY";

        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            bindAdminRoomFilter(ps, roomTypeId, roomNumber);
            ps.setString(5, status);
            ps.setString(6, status);
            ps.setInt(7, (index - 1) * PAGE_SIZE);
            ps.setInt(8, PAGE_SIZE);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    rooms.add(mapRoom(rs));
                }
            }
        }

        return rooms;
    }

    /*
     * =========================================================
     * 4. GET ALL AVAILABLE ROOMS FOR DATE RANGE
     *
     * Availability rule:
     *
     * room status = available
     * room type is active
     * no non-cancelled BookingDetail overlaps
     * requested date range
     * =========================================================
     */
    public List<Room> getAvailableRooms(LocalDate checkInDate, LocalDate checkOutDate) {
        List<Room> rooms = new ArrayList<>();

        if (!isValidDateRange(checkInDate, checkOutDate)) {
            return rooms;
        }

        String sql = "SELECT "
                + "r.RoomNumber, "
                + "r.Status, "
                + "rt.RoomTypeID, "
                + "rt.Name, "
                + "rt.Description, "
                + "rt.PricePerNight, "
                + "rt.Beds, "
                + "rt.Capacity, "
                + "rt.Picture "
                + "FROM Room r "
                + "JOIN RoomType rt "
                + "ON rt.RoomTypeID = r.RoomTypeID "
                + "WHERE r.Status = 'available' AND r.NeedsCleaning=0 "
                + "AND rt.IsActive = 1 "
                + "AND NOT EXISTS ( "
                + "    SELECT 1 "
                + "    FROM BookingDetail bd "
                + "    JOIN Booking b "
                + "    ON b.BookingID = bd.BookingID "
                + "    WHERE bd.RoomNumber = r.RoomNumber "
                + "    AND " + RoomOccupancySql.overlaps("b", "bd") + " "
                + ") "
                + "ORDER BY r.RoomNumber";

        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            /*
             * Existing CheckIn < requested CheckOut
             * Existing CheckOut > requested CheckIn
             */
            ps.setObject(1, checkOutDate);
            ps.setObject(2, checkInDate);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    rooms.add(mapRoom(rs));
                }
            }
        } catch (SQLException ex) {
            Logger.getLogger(RoomDAO.class.getName()).log(Level.SEVERE, null, ex);
        }

        return rooms;
    }

    /*
     * =========================================================
     * 5. AVAILABLE ROOM PAGINATION
     * =========================================================
     */
    public List<Room> getAvailableRoomPage(int index, LocalDate checkInDate, LocalDate checkOutDate) {
        List<Room> rooms = new ArrayList<>();

        if (index < 1) {
            index = 1;
        }

        if (!isValidDateRange(checkInDate, checkOutDate)) {
            return rooms;
        }

        String sql = "SELECT "
                + "r.RoomNumber, "
                + "r.Status, "
                + "rt.RoomTypeID, "
                + "rt.Name, "
                + "rt.Description, "
                + "rt.PricePerNight, "
                + "rt.Beds, "
                + "rt.Capacity, "
                + "rt.Picture "
                + "FROM Room r "
                + "JOIN RoomType rt "
                + "ON rt.RoomTypeID = r.RoomTypeID "
                + "WHERE r.Status = 'available' AND r.NeedsCleaning=0 "
                + "AND rt.IsActive = 1 "
                + "AND NOT EXISTS ( "
                + "    SELECT 1 "
                + "    FROM BookingDetail bd "
                + "    JOIN Booking b "
                + "    ON b.BookingID = bd.BookingID "
                + "    WHERE bd.RoomNumber = r.RoomNumber "
                + "    AND " + RoomOccupancySql.overlaps("b", "bd") + " "
                + ") "
                + "ORDER BY r.RoomNumber "
                + "OFFSET ? ROWS "
                + "FETCH NEXT ? ROWS ONLY";

        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setObject(1, checkOutDate);
            ps.setObject(2, checkInDate);
            ps.setInt(3, (index - 1) * PAGE_SIZE);
            ps.setInt(4, PAGE_SIZE);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    rooms.add(mapRoom(rs));
                }
            }
        } catch (SQLException ex) {
            Logger.getLogger(RoomDAO.class.getName()).log(Level.SEVERE, null, ex);
        }

        return rooms;
    }

    /*
     * =========================================================
     * 6. COUNT AVAILABLE ROOMS
     *
     * Useful for correct pagination after search.
     * =========================================================
     */
    public int countAvailableRooms(LocalDate checkInDate, LocalDate checkOutDate) {
        if (!isValidDateRange(checkInDate, checkOutDate)) {
            return 0;
        }

        String sql = "SELECT COUNT(*) AS Total "
                + "FROM Room r "
                + "JOIN RoomType rt "
                + "ON rt.RoomTypeID = r.RoomTypeID "
                + "WHERE r.Status = 'available' AND r.NeedsCleaning=0 "
                + "AND rt.IsActive = 1 "
                + "AND NOT EXISTS ( "
                + "    SELECT 1 "
                + "    FROM BookingDetail bd "
                + "    JOIN Booking b "
                + "    ON b.BookingID = bd.BookingID "
                + "    WHERE bd.RoomNumber = r.RoomNumber "
                + "    AND " + RoomOccupancySql.overlaps("b", "bd") + " "
                + ")";

        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setObject(1, checkOutDate);
            ps.setObject(2, checkInDate);

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt("Total");
                }
            }
        } catch (SQLException ex) {
            Logger.getLogger(RoomDAO.class.getName()).log(Level.SEVERE, null, ex);
        }

        return 0;
    }

    /*
     * =========================================================
     * 7. GET ROOM BY ROOM NUMBER
     * =========================================================
     */
    public Room getRoomByNumber(int roomNumber) {
        String sql = "SELECT "
                + "r.RoomNumber, "
                + "r.FloorNumber, "
                + "r.Status, "
                + "rt.RoomTypeID, "
                + "rt.Name, "
                + "rt.Description, "
                + "rt.PricePerNight, "
                + "rt.Beds, "
                + "rt.Capacity, "
                + "rt.Picture "
                + "FROM Room r "
                + "JOIN RoomType rt "
                + "ON rt.RoomTypeID = r.RoomTypeID "
                + "WHERE r.RoomNumber = ?";

        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, roomNumber);

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    Room room = mapRoom(rs);
                    room.setFloorNumber(rs.getObject("FloorNumber", Integer.class));
                    return room;
                }
            }
        } catch (SQLException ex) {
            Logger.getLogger(RoomDAO.class.getName()).log(Level.SEVERE, null, ex);
        }

        return null;
    }

    /*
     * =========================================================
     * 5B. AVAILABLE ROOM PAGINATION WITH FULL UC06 FILTERS
     *
     * BR-14: CheckInDate >= Today AND CheckOutDate > CheckInDate
     * BR-15: Room.Status = 'available', RoomType.IsActive = 1,
     *        RoomType.Capacity >= guestCount, no overlapping non-cancelled BookingDetail
     * BR-16: Optional filter by RoomTypeID and PricePerNight range
     * BR-17: Paginated results
     * =========================================================
     */
    public List<Room> getAvailableRoomPage(
            int index,
            LocalDate checkInDate,
            LocalDate checkOutDate,
            int guestCount,
            Integer roomTypeId,
            java.math.BigDecimal minPrice,
            java.math.BigDecimal maxPrice,
            String sortBy) {

        List<Room> rooms = new ArrayList<>();

        if (index < 1) {
            index = 1;
        }

        if (!isValidDateRange(checkInDate, checkOutDate) || guestCount <= 0) {
            return rooms;
        }

        StringBuilder sql = new StringBuilder(
                "SELECT "
                + "r.RoomNumber, "
                + "r.Status, "
                + "rt.RoomTypeID, "
                + "rt.Name, "
                + "rt.Description, "
                + "rt.PricePerNight, "
                + "rt.Beds, "
                + "rt.Capacity, "
                + "rt.Picture "
                + "FROM Room r "
                + "JOIN RoomType rt ON rt.RoomTypeID = r.RoomTypeID "
                + "WHERE r.Status = 'available' AND r.NeedsCleaning=0 "
                + "AND rt.IsActive = 1 "
                + "AND rt.Capacity >= ? "
                + "AND NOT EXISTS ( "
                + "    SELECT 1 "
                + "    FROM BookingDetail bd "
                + "    JOIN Booking b ON b.BookingID = bd.BookingID "
                + "    WHERE bd.RoomNumber = r.RoomNumber "
                + "    AND " + RoomOccupancySql.overlaps("b", "bd") + " "
                + ") "
        );

        if (roomTypeId != null && roomTypeId > 0) {
            sql.append("AND rt.RoomTypeID = ? ");
        }
        if (minPrice != null) {
            sql.append("AND rt.PricePerNight >= ? ");
        }
        if (maxPrice != null) {
            sql.append("AND rt.PricePerNight <= ? ");
        }

        if ("price_asc".equalsIgnoreCase(sortBy)) {
            sql.append("ORDER BY rt.PricePerNight ASC, r.RoomNumber ASC ");
        } else if ("price_desc".equalsIgnoreCase(sortBy)) {
            sql.append("ORDER BY rt.PricePerNight DESC, r.RoomNumber ASC ");
        } else if ("capacity_desc".equalsIgnoreCase(sortBy)) {
            sql.append("ORDER BY rt.Capacity DESC, rt.PricePerNight ASC, r.RoomNumber ASC ");
        } else {
            sql.append("ORDER BY r.RoomNumber ASC ");
        }

        sql.append("OFFSET ? ROWS FETCH NEXT ? ROWS ONLY");

        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql.toString())) {

            int paramIdx = 1;
            ps.setInt(paramIdx++, guestCount);
            ps.setObject(paramIdx++, checkOutDate);
            ps.setObject(paramIdx++, checkInDate);

            if (roomTypeId != null && roomTypeId > 0) {
                ps.setInt(paramIdx++, roomTypeId);
            }
            if (minPrice != null) {
                ps.setBigDecimal(paramIdx++, minPrice);
            }
            if (maxPrice != null) {
                ps.setBigDecimal(paramIdx++, maxPrice);
            }

            ps.setInt(paramIdx++, (index - 1) * PAGE_SIZE);
            ps.setInt(paramIdx, PAGE_SIZE);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    rooms.add(mapRoom(rs));
                }
            }

        } catch (SQLException ex) {
            Logger.getLogger(RoomDAO.class.getName()).log(Level.SEVERE, null, ex);
        }

        return rooms;
    }

    /*
     * =========================================================
     * 6B. COUNT AVAILABLE ROOMS WITH FULL UC06 FILTERS
     * =========================================================
     */
    public int countAvailableRooms(
            LocalDate checkInDate,
            LocalDate checkOutDate,
            int guestCount,
            Integer roomTypeId,
            java.math.BigDecimal minPrice,
            java.math.BigDecimal maxPrice) {

        if (!isValidDateRange(checkInDate, checkOutDate) || guestCount <= 0) {
            return 0;
        }

        StringBuilder sql = new StringBuilder(
                "SELECT COUNT(*) AS Total "
                + "FROM Room r "
                + "JOIN RoomType rt ON rt.RoomTypeID = r.RoomTypeID "
                + "WHERE r.Status = 'available' AND r.NeedsCleaning=0 "
                + "AND rt.IsActive = 1 "
                + "AND rt.Capacity >= ? "
                + "AND NOT EXISTS ( "
                + "    SELECT 1 "
                + "    FROM BookingDetail bd "
                + "    JOIN Booking b ON b.BookingID = bd.BookingID "
                + "    WHERE bd.RoomNumber = r.RoomNumber "
                + "    AND " + RoomOccupancySql.overlaps("b", "bd") + " "
                + ") "
        );

        if (roomTypeId != null && roomTypeId > 0) {
            sql.append("AND rt.RoomTypeID = ? ");
        }
        if (minPrice != null) {
            sql.append("AND rt.PricePerNight >= ? ");
        }
        if (maxPrice != null) {
            sql.append("AND rt.PricePerNight <= ? ");
        }

        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql.toString())) {

            int paramIdx = 1;
            ps.setInt(paramIdx++, guestCount);
            ps.setObject(paramIdx++, checkOutDate);
            ps.setObject(paramIdx++, checkInDate);

            if (roomTypeId != null && roomTypeId > 0) {
                ps.setInt(paramIdx++, roomTypeId);
            }
            if (minPrice != null) {
                ps.setBigDecimal(paramIdx++, minPrice);
            }
            if (maxPrice != null) {
                ps.setBigDecimal(paramIdx++, maxPrice);
            }

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt("Total");
                }
            }

        } catch (SQLException ex) {
            Logger.getLogger(RoomDAO.class.getName()).log(Level.SEVERE, null, ex);
        }

        return 0;
    }

    /*
     * =========================================================
     * 8. CHECK ROOM EXISTS
     * =========================================================
     */
    public boolean doesRoomExist(int roomNumber) {
        String sql = "SELECT 1 "
                + "FROM Room "
                + "WHERE RoomNumber = ?";

        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, roomNumber);

            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException ex) {
            Logger.getLogger(RoomDAO.class.getName()).log(Level.SEVERE, null, ex);
        }

        return false;
    }

    public void create(String status, int roomTypeId, int floorNumber, List<Integer> roomNumbers)
            throws SQLException {
        String sql = "INSERT INTO Room (RoomNumber, RoomTypeID, Status, FloorNumber) VALUES (?, ?, ?, ?)";
        try (Connection conn = getConnection()) {
            conn.setAutoCommit(false);
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                lockFloors(conn);
                BookingDAO.lockRoomType(conn, roomTypeId);
                validateFloor(conn, floorNumber, roomTypeId, null, roomNumbers.size());
                RoomCapacity capacity = roomCapacity(conn);
                if (roomNumbers.size() > capacity.getRemaining()) {
                    throw new RoomManagementConflict("capacity-limit");
                }
                for (int roomNumber : roomNumbers) {
                    validateRoomNumber(roomNumber, floorNumber);
                    requireUnusedNumber(conn, roomNumber);
                    ps.setInt(1, roomNumber);
                    ps.setInt(2, roomTypeId);
                    ps.setString(3, status);
                    ps.setInt(4, floorNumber);
                    ps.executeUpdate();
                }
                conn.commit();
            } catch (SQLException | RuntimeException ex) {
                conn.rollback();
                throw ex;
            }
        }
    }

    public RoomCapacity roomCapacity() throws SQLException {
        try (Connection conn = getConnection()) {
            return roomCapacity(conn);
        }
    }

    public void updateFloorLimits(List<Integer> limits) throws SQLException {
        if (limits.isEmpty() || limits.size() > MAX_HOTEL_FLOORS) {
            throw new RoomManagementConflict("floor-count");
        }
        int totalLimit = 0;
        for (int index = 0; index < limits.size(); index++) {
            int floor = index + 1;
            int limit = limits.get(index);
            int max = floor == PRESIDENTIAL_FLOOR ? 1 : MAX_ROOMS_PER_FLOOR;
            if (limit < 1 || limit > max) {
                throw new RoomManagementConflict("floor-limit", floor);
            }
            totalLimit += limit;
        }

        try (Connection conn = getConnection()) {
            conn.setAutoCommit(false);
            try {
                lockFloors(conn);
                RoomCapacity current = roomCapacity(conn);
                for (Floor floor : current.configuredFloors) {
                    if (floor.number > limits.size() && floor.registered > 0) {
                        throw new RoomManagementConflict("occupied-floor", floor.number);
                    }
                    if (floor.number <= limits.size() && limits.get(floor.number - 1) < floor.registered) {
                        throw new RoomManagementConflict("floor-below-count", floor.number);
                    }
                }
                if (totalLimit < current.registered) {
                    throw new RoomManagementConflict("hotel-below-count");
                }

                // A zero limit hides the floor but retains its reserved room type for reactivation.
                try (PreparedStatement deactivate = conn.prepareStatement(
                            "UPDATE dbo.RoomFloor SET MaxRooms=0 WHERE FloorNumber>? AND MaxRooms>0");
                        PreparedStatement update = conn.prepareStatement(
                            "UPDATE dbo.RoomFloor SET MaxRooms=? WHERE FloorNumber=?");
                        PreparedStatement insert = conn.prepareStatement(
                            "INSERT dbo.RoomFloor(FloorNumber,MaxRooms) VALUES (?,?)")) {
                    deactivate.setInt(1, limits.size());
                    deactivate.executeUpdate();
                    for (int index = 0; index < limits.size(); index++) {
                        int floor = index + 1;
                        int limit = limits.get(index);
                        update.setInt(1, limit);
                        update.setInt(2, floor);
                        if (update.executeUpdate() == 0) {
                            insert.setInt(1, floor);
                            insert.setInt(2, limit);
                            insert.executeUpdate();
                        }
                    }
                }
                conn.commit();
            } catch (SQLException | RuntimeException ex) {
                conn.rollback();
                throw ex;
            }
        }
    }

    public Map<Integer, List<Integer>> getSelectableRoomNumbers(List<Floor> floors,
            Integer currentRoomNumber) throws SQLException {
        Set<Integer> usedNumbers = new HashSet<>();
        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(
                "SELECT RoomNumber FROM Room WHERE (? IS NULL OR RoomNumber <> ?)")) {
            ps.setObject(1, currentRoomNumber, Types.INTEGER);
            ps.setObject(2, currentRoomNumber, Types.INTEGER);
            try (ResultSet rows = ps.executeQuery()) {
                while (rows.next()) {
                    usedNumbers.add(rows.getInt(1));
                }
            }
        }

        Map<Integer, List<Integer>> numbersByFloor = new LinkedHashMap<>();
        for (Floor floor : floors) {
            List<Integer> numbers = new ArrayList<>();
            for (int number = floor.getFirstRoomNumber(); number <= floor.getLastRoomNumber(); number++) {
                if (!usedNumbers.contains(number)) {
                    numbers.add(number);
                }
            }
            numbersByFloor.put(floor.getNumber(), numbers);
        }
        return numbersByFloor;
    }

    private static RoomCapacity roomCapacity(Connection conn) throws SQLException {
        List<Floor> floors = new ArrayList<>();
        int registered;
        try (Statement statement = conn.createStatement();
                ResultSet rows = statement.executeQuery("SELECT COUNT(*) FROM Room")) {
            rows.next();
            registered = rows.getInt(1);
        }
        String sql = "SELECT f.FloorNumber,f.MaxRooms,f.RequiredRoomTypeID,COUNT(r.RoomNumber) AS RoomCount "
                + "FROM RoomFloor f LEFT JOIN Room r ON r.FloorNumber=f.FloorNumber "
                + "GROUP BY f.FloorNumber,f.MaxRooms,f.RequiredRoomTypeID ORDER BY f.FloorNumber";
        try (Statement statement = conn.createStatement(); ResultSet rows = statement.executeQuery(sql)) {
            while (rows.next()) {
                floors.add(new Floor(rows.getInt("FloorNumber"), rows.getInt("MaxRooms"),
                        rows.getInt("RoomCount"), rows.getObject("RequiredRoomTypeID", Integer.class)));
            }
        }
        return new RoomCapacity(registered, floors);
    }

    private static void lockFloors(Connection conn) throws SQLException {
        // Serialize admin writes that consume floor capacity, including legacy rooms.
        try (Statement statement = conn.createStatement();
                ResultSet rows = statement.executeQuery("SELECT COUNT(*) FROM RoomFloor WITH (UPDLOCK,HOLDLOCK)")) {
            rows.next();
        }
    }

    private static void validateFloor(Connection conn, int floorNumber, int roomTypeId,
            Integer oldRoomNumber, int quantity) throws SQLException {
        String sql = "SELECT f.MaxRooms,f.RequiredRoomTypeID,COUNT(r.RoomNumber) AS RoomCount "
                + "FROM RoomFloor f LEFT JOIN Room r ON r.FloorNumber=f.FloorNumber "
                + "AND (? IS NULL OR r.RoomNumber<>?) WHERE f.FloorNumber=? AND f.MaxRooms>0 "
                + "GROUP BY f.MaxRooms,f.RequiredRoomTypeID";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setObject(1, oldRoomNumber, Types.INTEGER);
            ps.setObject(2, oldRoomNumber, Types.INTEGER);
            ps.setInt(3, floorNumber);
            try (ResultSet rows = ps.executeQuery()) {
                if (!rows.next()) {
                    throw new RoomManagementConflict("invalid-floor");
                }
                Integer requiredType = rows.getObject("RequiredRoomTypeID", Integer.class);
                if (requiredType != null && requiredType != roomTypeId) {
                    throw new RoomManagementConflict("floor-type");
                }
                if (quantity > rows.getInt("MaxRooms") - rows.getInt("RoomCount")) {
                    throw new RoomManagementConflict("floor-full");
                }
            }
        }
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT 1 FROM RoomFloor WHERE RequiredRoomTypeID=? AND FloorNumber<>?")) {
            ps.setInt(1, roomTypeId);
            ps.setInt(2, floorNumber);
            try (ResultSet rows = ps.executeQuery()) {
                if (rows.next()) {
                    throw new RoomManagementConflict("floor-type");
                }
            }
        }
    }

    private static void requireUnusedNumber(Connection conn, int roomNumber) throws SQLException {
        if (currentType(conn, roomNumber) != null) {
            throw new RoomManagementConflict("duplicate-number");
        }
    }

    private static boolean matchesFloorNumber(int roomNumber, int floorNumber) {
        return roomNumber > floorNumber * 100 && roomNumber <= floorNumber * 100 + 99;
    }

    private static void validateRoomNumber(int roomNumber, int floorNumber) {
        if (!matchesFloorNumber(roomNumber, floorNumber)) {
            throw new RoomManagementConflict("number-floor-mismatch");
        }
    }

    public static final class Floor {
        private final int number;
        private final int limit;
        private final int registered;
        private final Integer requiredRoomTypeId;

        private Floor(int number, int limit, int registered, Integer requiredRoomTypeId) {
            this.number = number;
            this.limit = limit;
            this.registered = registered;
            this.requiredRoomTypeId = requiredRoomTypeId;
        }

        public int getNumber() { return number; }
        public int getLimit() { return limit; }
        public int getRegistered() { return registered; }
        public Integer getRequiredRoomTypeId() { return requiredRoomTypeId; }
        public int getFirstRoomNumber() { return number * 100 + 1; }
        public int getLastRoomNumber() { return number * 100 + 99; }
    }

    public static final class RoomCapacity {
        private final int registered;
        private final List<Floor> configuredFloors;
        private final List<Floor> floors;

        private RoomCapacity(int registered, List<Floor> floors) {
            this.registered = registered;
            this.configuredFloors = List.copyOf(floors);
            this.floors = floors.stream().filter(floor -> floor.limit > 0)
                    .collect(java.util.stream.Collectors.toUnmodifiableList());
        }

        public int getRegistered() { return registered; }
        public List<Floor> getFloors() { return floors; }
        public Integer getReservedRoomTypeId() {
            return configuredFloors.stream().map(Floor::getRequiredRoomTypeId)
                    .filter(java.util.Objects::nonNull).findFirst().orElse(null);
        }
        public int getLimit() { return floors.stream().mapToInt(Floor::getLimit).sum(); }
        public int getRemaining() { return Math.max(0, getLimit() - registered); }
    }

    public static final class RoomManagementConflict extends IllegalArgumentException {
        private static final long serialVersionUID = 1L;
        private final Integer floorNumber;

        private RoomManagementConflict(String reason) {
            this(reason, null);
        }

        private RoomManagementConflict(String reason, Integer floorNumber) {
            super(reason);
            this.floorNumber = floorNumber;
        }

        public Integer getFloorNumber() { return floorNumber; }
    }

    public int update(int roomNumber, int newNumber, int floorNumber, String status, int roomTypeId,
            Set<Integer> amenityIds) {
        return isValidRoomStatus(status)
                ? changeRoom(roomNumber, status, new RoomUpdate(newNumber, floorNumber, roomTypeId, amenityIds)) : 0;
    }

    private static final class RoomUpdate {
        private final int number;
        private final int floor;
        private final int type;
        private final Set<Integer> amenities;

        private RoomUpdate(int number, int floor, int type, Set<Integer> amenities) {
            this.number = number;
            this.floor = floor;
            this.type = type;
            this.amenities = amenities;
        }
    }

    public static final class RoomHistoryConflict extends IllegalStateException {
        private static final long serialVersionUID = 1L;
    }

    public int delete(int roomNumber) {
        return changeRoom(roomNumber, null, null);
    }

    public static final class InventoryConflict extends IllegalArgumentException {
        private static final long serialVersionUID = 1L;
        private final LocalDate from;
        private final LocalDate to;

        private InventoryConflict(LocalDate from, LocalDate to) {
            this.from = from;
            this.to = to;
        }

        public LocalDate getFrom() { return from; }
        public LocalDate getTo() { return to; }
    }

    private int changeRoom(int roomNumber, String status, RoomUpdate update) {
        try (Connection conn = getConnection()) {
            conn.setAutoCommit(false);
            try {
                lockFloors(conn);
                Integer newType = update == null ? null : update.type;
                Integer oldType = currentType(conn, roomNumber);
                if (oldType == null) {
                    conn.rollback();
                    return 0;
                }
                java.util.Set<Integer> types = new java.util.TreeSet<>();
                types.add(oldType);
                if (newType != null) {
                    types.add(newType);
                }
                for (int type : types) {
                    BookingDAO.lockRoomType(conn, type);
                }

                String oldStatus;
                try (PreparedStatement ps = conn.prepareStatement(
                        "SELECT Status FROM Room WITH(UPDLOCK,HOLDLOCK) WHERE RoomNumber=? AND RoomTypeID=?")) {
                    ps.setInt(1, roomNumber);
                    ps.setInt(2, oldType);
                    try (ResultSet rows = ps.executeQuery()) {
                        if (!rows.next()) {
                            conn.rollback();
                            return 0;
                        }
                        oldStatus = rows.getString(1);
                    }
                }

                if (newType == null) {
                    int deleted;
                    try (PreparedStatement ps = conn.prepareStatement(
                            "DELETE r FROM Room r WHERE r.RoomNumber=? AND NOT (" + ROOM_HAS_HISTORY + ")")) {
                        ps.setInt(1, roomNumber);
                        deleted = ps.executeUpdate();
                    }
                    if (deleted == 0) {
                        throw new RoomHistoryConflict();
                    }
                    if ("available".equals(oldStatus)) {
                        checkRemainingInventory(conn, oldType, roomNumber, ReportPeriod.today());
                    }
                    conn.commit();
                    return deleted;
                }

                boolean changingType = !oldType.equals(newType);
                validateFloor(conn, update.floor, newType, roomNumber, 1);
                validateRoomNumber(update.number, update.floor);
                if (update.number != roomNumber) {
                    requireUnusedNumber(conn, update.number);
                }
                if (!AmenityDAO.updateRoomAmenities(conn, roomNumber, oldType, update.amenities)) {
                    throw new RoomManagementConflict("invalid-amenity");
                }
                boolean reducing = changingType || ("available".equals(oldStatus) && !"available".equals(status));
                if (reducing) {
                    LocalDate today = ReportPeriod.today();
                    checkFixedBookings(conn, roomNumber, today);
                    if (changingType && hasLegacyBookingWithoutType(conn, roomNumber)) {
                        throw new RoomHistoryConflict();
                    }
                    if ("available".equals(oldStatus)) {
                        checkRemainingInventory(conn, oldType, roomNumber, today);
                    }
                }

                try (PreparedStatement ps = conn.prepareStatement(
                        "UPDATE Room SET RoomTypeID=?, Status=?, FloorNumber=?, RoomNumber=? WHERE RoomNumber=?")) {
                    ps.setInt(1, newType);
                    ps.setString(2, status);
                    ps.setInt(3, update.floor);
                    ps.setInt(4, update.number);
                    ps.setInt(5, roomNumber);
                    int changed = ps.executeUpdate();
                    conn.commit();
                    return changed;
                }
            } catch (SQLException | RuntimeException ex) {
                conn.rollback();
                throw ex;
            }
        } catch (SQLException ex) {
            Logger.getLogger(RoomDAO.class.getName()).log(Level.SEVERE, "Room inventory change failed", ex);
            return 0;
        }
    }

    private static void checkRemainingInventory(Connection conn, int typeId, int roomNumber, LocalDate today)
            throws SQLException {
        RoomTypeInventory inventory = RoomTypeInventory.load(conn, typeId, today, roomNumber);
        RoomTypeInventory.Stay conflict = inventory.moveHolds(conn, roomNumber);
        if (conflict != null) {
            throw new InventoryConflict(conflict.from, conflict.to);
        }
    }

    private static boolean hasLegacyBookingWithoutType(Connection conn, int roomNumber) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT TOP(1) 1 FROM BookingDetail WHERE RoomNumber=? AND RoomTypeID IS NULL")) {
            ps.setInt(1, roomNumber);
            try (ResultSet rows = ps.executeQuery()) {
                return rows.next();
            }
        }
    }

    private static Integer currentType(Connection conn, int roomNumber) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("SELECT RoomTypeID FROM Room WHERE RoomNumber=?")) {
            ps.setInt(1, roomNumber);
            try (ResultSet rows = ps.executeQuery()) {
                return rows.next() ? rows.getInt(1) : null;
            }
        }
    }

    private static void checkFixedBookings(Connection conn, int roomNumber, LocalDate today) throws SQLException {
        String sql = "SELECT TOP(1) d.CheckInDate,d.CheckOutDate FROM BookingDetail d "
                + "JOIN Booking b ON b.BookingID=d.BookingID WHERE d.RoomNumber=? AND "
                + "(b.Status='checked_in' OR (d.IsProvisionalRoom=0 AND b.Status IN ('pending','confirmed') "
                + "AND d.CheckOutDate>? AND " + RoomOccupancySql.active("b") + ")) ORDER BY d.CheckInDate";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, roomNumber);
            ps.setObject(2, today);
            try (ResultSet rows = ps.executeQuery()) {
                if (rows.next()) {
                    throw new InventoryConflict(rows.getObject(1, LocalDate.class), rows.getObject(2, LocalDate.class));
                }
            }
        }
    }

    /*
     * =========================================================
     * 14. CHECK ROOM STATUS
     *
     * Must match HotelDB CHECK constraint:
     *
     * available
     * maintenance
     * out_of_service
     * =========================================================
     */
    private boolean isValidRoomStatus(String status) {
        if (status == null) {
            return false;
        }

        return status.equals("available")
                || status.equals("maintenance")
                || status.equals("out_of_service");
    }

    /*
     * =========================================================
     * 15. DATE VALIDATION
     * =========================================================
     */
    private boolean isValidDateRange(LocalDate checkInDate, LocalDate checkOutDate) {
        if (checkInDate == null || checkOutDate == null) {
            return false;
        }

        return checkOutDate.isAfter(checkInDate);
    }

    /*
     * =========================================================
     * 16. MAP RESULTSET -> ROOM
     * =========================================================
     */
    private Room mapRoom(ResultSet rs) throws SQLException {
        RoomType roomType = new RoomType(
                rs.getInt("RoomTypeID"),
                rs.getString("Name"),
                rs.getString("Description"),
                rs.getBigDecimal("PricePerNight"),
                rs.getInt("Beds"),
                rs.getInt("Capacity"),
                rs.getString("Picture")
        );

        return new Room(
                rs.getInt("RoomNumber"),
                rs.getString("Status"),
                roomType
        );
    }

    /*
     * =========================================================
     * 8A. CHECK IF ROOM EXISTS AND ITS ROOM TYPE IS ACTIVE (UC07)
     *
     * Exception 2a: Room must exist and its RoomType must not be
     * deactivated by an Administrator.
     * =========================================================
     */
    public boolean isRoomViewable(int roomNumber) {
        String sql = "SELECT 1 "
                + "FROM Room r "
                + "JOIN RoomType rt ON rt.RoomTypeID = r.RoomTypeID "
                + "WHERE r.RoomNumber = ? "
                + "AND rt.IsActive = 1";

        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, roomNumber);

            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException ex) {
            Logger.getLogger(RoomDAO.class.getName()).log(Level.SEVERE, null, ex);
        }

        return false;
    }
}
