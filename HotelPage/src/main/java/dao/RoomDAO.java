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
import java.util.stream.Collectors;
import java.util.logging.Level;
import java.util.logging.Logger;
import model.HotelRoomLayout;
import model.Room;
import model.RoomType;
import util.ReportPeriod;

public class RoomDAO extends DBContext {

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
            int children, int infants, String sort) throws SQLException {
        List<AvailableType> types = findAvailableTypes(from, to, adults, null, model.RoomPriceBand.ALL, sort);
        model.OnlineBookingDraft.RoomParty party = new model.OnlineBookingDraft.RoomParty(adults, children, infants);
        types.removeIf(type -> !party.fits(type.getType()));
        java.util.Comparator<AvailableType> byPrice = java.util.Comparator.comparing(
                type -> party.nightly(type.getType()));
        if ("price_desc".equals(sort)) {
            byPrice = byPrice.reversed();
        }
        types.sort(byPrice.thenComparingInt(type -> type.getType().getId()));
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
                    RoomType type = RoomTypeDAO.mapRoomType(rs);
                    types.add(new AvailableType(type, available, type.getMaxChildren(),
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
                "SELECT 1 FROM RoomType rt WHERE rt.RoomTypeID=? AND rt.Capacity>=? AND "
                        + RoomTypeDAO.OPEN_FOR_SALE)) {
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

    private static final String SALE_FILTER = RoomTypeDAO.OPEN_FOR_SALE + " AND rt.Capacity>=? "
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
                + RoomOccupancySql.overlaps("b", "d") + "))) AND "
                + RoomOccupancySql.noMaintenance("r", "?", "?");
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, typeId);
            statement.setObject(2, to);
            statement.setObject(3, from);
            statement.setObject(4, to);
            statement.setObject(5, from);
            try (ResultSet rows = statement.executeQuery()) {
                rows.next();
                return rows.getInt(1);
            }
        }
    }

    private static final int PAGE_SIZE = 6;
    private static final String ROOM_HAS_HISTORY = "EXISTS (SELECT 1 FROM BookingDetail d WHERE d.RoomNumber=r.RoomNumber OR d.AssignedRoomNumber=r.RoomNumber)"
            + " OR EXISTS (SELECT 1 FROM RoomServiceEvent e WHERE e.RoomNumber=r.RoomNumber)"
            + " OR EXISTS (SELECT 1 FROM RoomMaintenance m WHERE m.RoomNumber=r.RoomNumber)";

    static String effectiveStatusSql() {
        String today = "CONVERT(date,DATEADD(MINUTE,420,SYSUTCDATETIME()))";
        return "CASE WHEN r.Status='available' AND NOT "
                + RoomOccupancySql.noMaintenance("r", "DATEADD(day,1," + today + ")", today)
                + " THEN 'maintenance' ELSE r.Status END";
    }

    public List<AdminRoom> findAdminRooms(Integer typeId, Integer roomNumber, String status, Integer floor) throws SQLException {
        String sql = "SELECT r.RoomNumber,r.RoomTypeID,roomState.Status,r.NeedsCleaning,r.FloorNumber,"
                + "CASE WHEN EXISTS (SELECT 1 FROM BookingDetail d JOIN Booking b ON b.BookingID=d.BookingID "
                + "WHERE d.RoomNumber=r.RoomNumber AND b.Status='checked_in') THEN 1 ELSE 0 END AS Occupied,"
                + "(SELECT COUNT(DISTINCT d.BookingID) FROM BookingDetail d WHERE d.RoomNumber=r.RoomNumber OR d.AssignedRoomNumber=r.RoomNumber) AS BookingCount,"
                + "(SELECT COUNT(*) FROM RoomServiceEvent e WHERE e.RoomNumber=r.RoomNumber) AS ServiceCount,"
                + "(SELECT COUNT(*) FROM RoomMaintenance m WHERE m.RoomNumber=r.RoomNumber) AS MaintenanceCount FROM Room r"
                + " CROSS APPLY (VALUES (" + effectiveStatusSql() + ")) roomState(Status)"
                + ADMIN_ROOM_FILTER + " AND (? IS NULL OR roomState.Status=?)"
                + " AND (? IS NULL OR COALESCE(r.FloorNumber,0)=?)"
                + " ORDER BY CASE WHEN r.FloorNumber IS NULL THEN 1 ELSE 0 END, r.FloorNumber, r.RoomNumber";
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
        private final int bookingCount;
        private final int serviceCount;
        private final int maintenanceCount;
        private final Integer floorNumber;

        private AdminRoom(ResultSet row) throws SQLException {
            roomNumber = row.getInt("RoomNumber");
            typeId = row.getInt("RoomTypeID");
            status = row.getString("Status");
            needsCleaning = row.getBoolean("NeedsCleaning");
            occupied = row.getBoolean("Occupied");
            bookingCount = row.getInt("BookingCount");
            serviceCount = row.getInt("ServiceCount");
            maintenanceCount = row.getInt("MaintenanceCount");
            floorNumber = row.getObject("FloorNumber", Integer.class);
        }

        public int getRoomNumber() { return roomNumber; }
        public int getTypeId() { return typeId; }
        public String getStatus() { return status; }
        public boolean isNeedsCleaning() { return needsCleaning; }
        public boolean isOccupied() { return occupied; }
        public boolean isHasHistory() { return !isCanDelete(); }
        public boolean isCanDelete() { return bookingCount == 0 && serviceCount == 0 && maintenanceCount == 0; }
        public int getBookingCount() { return bookingCount; }
        public int getServiceCount() { return serviceCount; }
        public int getMaintenanceCount() { return maintenanceCount; }
        public Integer getFloorNumber() { return floorNumber; }
        public boolean isInHotelLayout() { return HotelRoomLayout.contains(floorNumber, roomNumber); }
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
                + ") AND " + RoomOccupancySql.noMaintenance("r", "?", "?") + " "
                + "ORDER BY r.RoomNumber";

        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            /*
             * Existing CheckIn < requested CheckOut
             * Existing CheckOut > requested CheckIn
             */
            ps.setObject(1, checkOutDate);
            ps.setObject(2, checkInDate);
            ps.setObject(3, checkOutDate);
            ps.setObject(4, checkInDate);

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
                + ") AND " + RoomOccupancySql.noMaintenance("r", "?", "?") + " "
                + "ORDER BY r.RoomNumber "
                + "OFFSET ? ROWS "
                + "FETCH NEXT ? ROWS ONLY";

        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setObject(1, checkOutDate);
            ps.setObject(2, checkInDate);
            ps.setObject(3, checkOutDate);
            ps.setObject(4, checkInDate);
            ps.setInt(5, (index - 1) * PAGE_SIZE);
            ps.setInt(6, PAGE_SIZE);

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
                + ") AND " + RoomOccupancySql.noMaintenance("r", "?", "?");

        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setObject(1, checkOutDate);
            ps.setObject(2, checkInDate);
            ps.setObject(3, checkOutDate);
            ps.setObject(4, checkInDate);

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
                + ") AND " + RoomOccupancySql.noMaintenance("r", "?", "?") + " "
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
                + ") AND " + RoomOccupancySql.noMaintenance("r", "?", "?") + " "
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
    public boolean doesRoomExist(int roomNumber) throws SQLException {
        String sql = "SELECT 1 "
                + "FROM Room "
                + "WHERE RoomNumber = ?";

        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, roomNumber);

            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    public List<Integer> create(Map<Integer, List<Integer>> typesByFloor, Map<Integer, Integer> floorVersions)
            throws SQLException {
        String sql = "INSERT INTO Room (RoomNumber, RoomTypeID, Status, FloorNumber) VALUES (?, ?, 'available', ?)";
        try (Connection conn = getConnection()) {
            conn.setAutoCommit(false);
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                lockFloors(conn);
                for (int type : typesByFloor.values().stream().flatMap(List::stream).distinct().sorted().collect(Collectors.toList())) {
                    BookingDAO.lockRoomType(conn, type);
                    verifyRoomType(conn, type);
                }
                Map<Integer, FloorPlan> plans = readFloorPlans(conn);
                List<Integer> created = new ArrayList<>();
                for (Map.Entry<Integer, List<Integer>> entry : typesByFloor.entrySet()) {
                    int floor = entry.getKey();
                    FloorPlan plan = plans.get(floor);
                    List<Integer> types = entry.getValue();
                    if (plan == null) {
                        throw new RoomManagementConflict("invalid-floor");
                    }
                    if (types.size() > plan.getAvailableNumbers().size()) {
                        throw new RoomManagementConflict("floor-full");
                    }
                    if (!Integer.valueOf(plan.getVersion()).equals(floorVersions.get(floor))) {
                        throw new RoomManagementConflict("floor-changed");
                    }
                    for (int index = 0; index < types.size(); index++) {
                        int number = plan.getAvailableNumbers().get(index);
                        ps.setInt(1, number);
                        ps.setInt(2, types.get(index));
                        ps.setInt(3, floor);
                        ps.executeUpdate();
                        created.add(number);
                    }
                }
                conn.commit();
                return created;
            } catch (SQLException ex) {
                conn.rollback();
                if (ex.getErrorCode() == 2601 || ex.getErrorCode() == 2627) {
                    throw new RoomManagementConflict("floor-changed");
                }
                throw ex;
            } catch (RuntimeException ex) {
                conn.rollback();
                throw ex;
            }
        }
    }

    public Map<Integer, FloorPlan> listFloorPlans() throws SQLException {
        try (Connection conn = getConnection()) {
            return readFloorPlans(conn);
        }
    }

    private static Map<Integer, FloorPlan> readFloorPlans(Connection conn) throws SQLException {
        Map<Integer, FloorPlan> plans = new LinkedHashMap<>();
        Set<Integer> occupiedNumbers = new HashSet<>();
        try (Statement statement = conn.createStatement();
                ResultSet rows = statement.executeQuery("SELECT FloorNumber, MaxRooms FROM RoomFloor WHERE IsActive=1 ORDER BY FloorNumber")) {
            while (rows.next()) {
                int floor = rows.getInt(1);
                if (!HotelRoomLayout.roomNumbers(floor).isEmpty()) {
                    plans.put(floor, new FloorPlan(floor, rows.getInt(2)));
                }
            }
        }
        try (Statement statement = conn.createStatement();
                ResultSet rows = statement.executeQuery("SELECT r.RoomNumber,r.FloorNumber," + effectiveStatusSql()
                        + " FROM Room r")) {
            while (rows.next()) {
                occupiedNumbers.add(rows.getInt(1));
                FloorPlan plan = plans.get(rows.getInt(2));
                if (plan != null) {
                    plan.registered++;
                    switch (rows.getString(3)) {
                        case "out_of_service": plan.retired++; break;
                        case "maintenance": plan.maintenance++; break;
                        default: plan.operating++; break;
                    }
                }
            }
        }
        for (FloorPlan plan : plans.values()) {
            List<Integer> numbers = HotelRoomLayout.roomNumbers(plan.floor);
            int capacity = Math.max(0, plan.maxRooms - plan.registered);
            for (int index = 0; index < numbers.size(); index++) {
                int number = numbers.get(index);
                if (occupiedNumbers.contains(number)) {
                    plan.mask |= 1 << index;
                } else if (plan.availableNumbers.size() < capacity) {
                    plan.availableNumbers.add(number);
                }
            }
        }
        return plans;
    }

    public static final class FloorPlan {
        private final int floor;
        private final List<Integer> availableNumbers = new ArrayList<>();
        private int registered;
        private int operating;
        private int maintenance;
        private int retired;
        private int mask;

        private final int maxRooms;

        private FloorPlan(int floor, int maxRooms) {
            this.maxRooms = Math.min(maxRooms, HotelRoomLayout.roomNumbers(floor).size());
            this.floor = floor;
        }

        public int getMaxRooms() { return maxRooms; }
        public int getFloor() { return floor; }
        public int getRegistered() { return registered; }
        public int getOperating() { return operating; }
        public int getMaintenance() { return maintenance; }
        public int getRetired() { return retired; }
        public List<Integer> getAvailableNumbers() { return availableNumbers; }
        public int getVersion() { return ((registered * (HotelRoomLayout.ROOMS_PER_FLOOR + 1) + maxRooms) << HotelRoomLayout.ROOMS_PER_FLOOR) | mask; }
    }

    public List<Floor> listFloors() throws SQLException {
        String sql = "SELECT f.FloorNumber, COUNT(r.RoomNumber) AS RoomCount "
                + "FROM RoomFloor f LEFT JOIN Room r ON r.FloorNumber=f.FloorNumber "
                + "WHERE " + CONFIGURED_FLOOR
                + " GROUP BY f.FloorNumber ORDER BY f.FloorNumber";
        List<Floor> floors = new ArrayList<>();
        try (Connection conn = getConnection(); Statement statement = conn.createStatement();
                ResultSet rows = statement.executeQuery(sql)) {
            while (rows.next()) {
                floors.add(new Floor(rows.getInt("FloorNumber"), rows.getInt("RoomCount")));
            }
        }
        return floors;
    }

    private static void lockFloors(Connection conn) throws SQLException {
        // Serialize catalog edits before taking room-type inventory locks.
        try (Statement statement = conn.createStatement();
                ResultSet rows = statement.executeQuery("SELECT COUNT(*) FROM RoomFloor WITH (UPDLOCK,HOLDLOCK)")) {
            rows.next();
        }
    }

    private static final String CONFIGURED_FLOOR = "f.IsActive=1";

    private static void validateFloor(Connection conn, int floorNumber) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT 1 FROM RoomFloor f WHERE f.FloorNumber=? AND " + CONFIGURED_FLOOR)) {
            ps.setInt(1, floorNumber);
            try (ResultSet rows = ps.executeQuery()) {
                if (!rows.next()) {
                    throw new RoomManagementConflict("invalid-floor");
                }
            }
        }
    }

    public static final class Floor {
        private final int number;
        private final int registered;

        private Floor(int number, int registered) {
            this.number = number;
            this.registered = registered;
        }

        public int getNumber() { return number; }
        public int getRegistered() { return registered; }
    }

    public static final class RoomManagementConflict extends IllegalArgumentException {
        private static final long serialVersionUID = 1L;

        private RoomManagementConflict(String reason) {
            super(reason);
        }
    }

    public int updateType(int roomNumber, int roomTypeId) throws SQLException {
        return changeRoom(roomNumber, null, roomTypeId).count;
    }

    public int setOperating(int roomNumber, boolean operating) throws SQLException {
        return changeOperating(roomNumber, operating).count;
    }

    public static final class RoomChange {
        public final int count;
        public final boolean roomTypeInactive;

        private RoomChange(int count, boolean roomTypeInactive) {
            this.count = count;
            this.roomTypeInactive = roomTypeInactive;
        }
    }

    public RoomChange changeOperating(int roomNumber, boolean operating) throws SQLException {
        return changeRoom(roomNumber, operating ? "available" : "out_of_service", null);
    }

    public static final class RoomHistoryConflict extends IllegalStateException {
        private static final long serialVersionUID = 1L;
    }

    public int delete(int roomNumber) throws SQLException {
        return changeRoom(roomNumber, null, null).count;
    }

    public static final class InventoryConflict extends IllegalArgumentException {
        private static final long serialVersionUID = 1L;
        private final LocalDate from;
        private final LocalDate to;

        private final List<Integer> bookingIds;

        public List<Integer> getBookingIds() { return bookingIds; }

        private InventoryConflict(LocalDate from, LocalDate to, List<Integer> bookingIds) {
            this.bookingIds = List.copyOf(bookingIds);
            this.from = from;
            this.to = to;
        }

        public LocalDate getFrom() { return from; }
        public LocalDate getTo() { return to; }
    }

    private RoomChange changeRoom(int roomNumber, String status, Integer requestedType) throws SQLException {
        try (Connection conn = getConnection()) {
            conn.setAutoCommit(false);
            try {
                lockFloors(conn);
                Integer oldType = currentType(conn, roomNumber);
                if (oldType == null) {
                    conn.rollback();
                    return new RoomChange(0, false);
                }
                int newType = requestedType == null ? oldType : requestedType;
                java.util.Set<Integer> types = new java.util.TreeSet<>();
                types.add(oldType);
                types.add(newType);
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
                            return new RoomChange(0, false);
                        }
                        oldStatus = rows.getString(1);
                    }
                }

                if (requestedType == null && status == null) {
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
                    RoomTypeDAO.hideIfNoOperatingRoom(conn, oldType);
                    conn.commit();
                    return new RoomChange(deleted, false);
                }

                boolean changingType = !oldType.equals(newType);
                if ("available".equals(status) && !"out_of_service".equals(oldStatus)) {
                    throw new RoomManagementConflict("operation-status");
                }
                boolean reopening = "available".equals(status);
                boolean inactive = (requestedType != null || reopening) && !verifyRoomType(conn, newType);
                if ("out_of_service".equals(status) && !listMaintenance(conn, roomNumber).isEmpty()) {
                    throw new RoomManagementConflict("maintenance-open");
                }
                String newStatus = status == null ? oldStatus : status;
                boolean reducing = changingType || (!oldStatus.equals(newStatus) && "out_of_service".equals(newStatus));
                if (reducing) {
                    LocalDate today = ReportPeriod.today();
                    checkFixedBookings(conn, roomNumber, today);
                    if ("available".equals(oldStatus)) {
                        checkRemainingInventory(conn, oldType, roomNumber, today);
                    }
                }

                try (PreparedStatement ps = conn.prepareStatement(
                        "UPDATE Room SET RoomTypeID=?, Status=?" + (reopening ? ", NeedsCleaning=1" : "") + " WHERE RoomNumber=?")) {
                    ps.setInt(1, newType);
                    ps.setString(2, newStatus);
                    ps.setInt(3, roomNumber);
                    int changed = ps.executeUpdate();
                    if (reducing) {
                        RoomTypeDAO.hideIfNoOperatingRoom(conn, oldType);
                    }
                    conn.commit();
                    return new RoomChange(changed, inactive);
                }
            } catch (SQLException | RuntimeException ex) {
                conn.rollback();
                throw ex;
            }
        }
    }

    public List<MaintenancePeriod> listMaintenance(int roomNumber) throws SQLException {
        try (Connection conn = getConnection()) {
            return listMaintenance(conn, roomNumber);
        }
    }

    private static List<MaintenancePeriod> listMaintenance(Connection conn, int roomNumber) throws SQLException {
        String sql = "SELECT MaintenanceID, StartsOn, ReopensOn, Reason FROM RoomMaintenance "
                + "WHERE RoomNumber=? AND ReopensOn>? AND CancelledAt IS NULL AND EndedAt IS NULL ORDER BY StartsOn";
        List<MaintenancePeriod> periods = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, roomNumber);
            ps.setObject(2, ReportPeriod.today());
            try (ResultSet rows = ps.executeQuery()) {
                while (rows.next()) {
                    periods.add(new MaintenancePeriod(rows.getInt(1), rows.getObject(2, LocalDate.class),
                            rows.getObject(3, LocalDate.class), rows.getString(4)));
                }
            }
        }
        return periods;
    }

    public static final class MaintenancePeriod {
        private final int id;
        private final LocalDate start;
        private final LocalDate reopen;
        private final String reason;

        private MaintenancePeriod(int id, LocalDate start, LocalDate reopen, String reason) {
            this.id = id;
            this.start = start;
            this.reopen = reopen;
            this.reason = reason;
        }

        public int getId() { return id; }
        public LocalDate getStart() { return start; }
        public LocalDate getReopen() { return reopen; }
        public String getReason() { return reason; }
    }

    public void scheduleMaintenance(int roomNumber, LocalDate start, LocalDate reopen, String reason)
            throws SQLException {
        saveMaintenance(roomNumber, null, start, reopen, reason);
    }

    public void updateMaintenance(int roomNumber, int periodId, LocalDate reopen, String reason) throws SQLException {
        saveMaintenance(roomNumber, periodId, null, reopen, reason);
    }

    static void validateMaintenance(LocalDate today, boolean editing, LocalDate start, LocalDate reopen, String reason) {
        if (start == null || reopen == null || (!editing && start.isBefore(today))
                || !reopen.isAfter(today) || !reopen.isAfter(start) || reopen.isAfter(today.plusYears(1))
                || reason == null || reason.isBlank() || reason.length() > 250) {
            throw new RoomManagementConflict("maintenance-input");
        }
    }

    private void saveMaintenance(int roomNumber, Integer periodId, LocalDate start, LocalDate reopen, String reason)
            throws SQLException {
        LocalDate today = ReportPeriod.today();
        boolean editing = periodId != null;
        try (Connection conn = getConnection()) {
            conn.setAutoCommit(false);
            try {
                lockFloors(conn);
                Integer type = currentType(conn, roomNumber);
                if (type == null) {
                    throw new RoomManagementConflict("maintenance-unavailable");
                }
                BookingDAO.lockRoomType(conn, type);
                if (editing) {
                    try (PreparedStatement ps = conn.prepareStatement(
                            "SELECT StartsOn FROM RoomMaintenance WITH (UPDLOCK,HOLDLOCK) "
                            + "WHERE RoomNumber=? AND MaintenanceID=? AND ReopensOn>? "
                            + "AND CancelledAt IS NULL AND EndedAt IS NULL")) {
                        ps.setInt(1, roomNumber);
                        ps.setInt(2, periodId);
                        ps.setObject(3, today);
                        try (ResultSet rows = ps.executeQuery()) {
                            if (!rows.next()) throw new RoomManagementConflict("maintenance-changed");
                            start = rows.getObject(1, LocalDate.class);
                        }
                    }
                }
                validateMaintenance(today, editing, start, reopen, reason);
                try (PreparedStatement ps = conn.prepareStatement(
                        "SELECT 1 FROM Room r WHERE r.RoomNumber=? AND r.Status='available' AND "
                        + RoomOccupancySql.noMaintenance("r", "?", "?", editing))) {
                    ps.setInt(1, roomNumber);
                    ps.setObject(2, reopen);
                    ps.setObject(3, start);
                    if (editing) ps.setInt(4, periodId);
                    try (ResultSet rows = ps.executeQuery()) {
                        if (!rows.next()) throw new RoomManagementConflict("maintenance-unavailable");
                    }
                }
                LocalDate from = start.isBefore(today) ? today : start;
                checkMaintenanceBookings(conn, roomNumber, from, reopen, today);
                List<Integer> late = RoomTypeInventory.lateCheckoutConflicts(conn, type, roomNumber, from, reopen);
                if (!late.isEmpty()) throw new InventoryConflict(from, reopen, late);

                String sql = editing
                        ? "UPDATE RoomMaintenance SET ReopensOn=?, Reason=? WHERE RoomNumber=? AND MaintenanceID=?"
                        : "INSERT RoomMaintenance(ReopensOn, Reason, RoomNumber, StartsOn) VALUES (?,?,?,?)";
                try (PreparedStatement ps = conn.prepareStatement(sql)) {
                    ps.setObject(1, reopen);
                    ps.setNString(2, reason);
                    ps.setInt(3, roomNumber);
                    if (editing) ps.setInt(4, periodId);
                    else ps.setObject(4, start);
                    if (ps.executeUpdate() != 1) throw new RoomManagementConflict("maintenance-changed");
                }
                RoomTypeInventory inventory = RoomTypeInventory.load(conn, type, today, null);
                RoomTypeInventory.Stay conflict = inventory.moveHolds(conn);
                if (conflict != null) {
                    throw new InventoryConflict(conflict.from, conflict.to, inventory.affectedBookings(conflict));
                }
                conn.commit();
            } catch (SQLException | RuntimeException ex) {
                conn.rollback();
                throw ex;
            }
        }
    }

    private static void checkMaintenanceBookings(Connection conn, int roomNumber, LocalDate start, LocalDate reopen,
            LocalDate today) throws SQLException {
        String sql = "SELECT b.BookingID,d.CheckInDate," + RoomOccupancySql.endDate("b", "d")
                + " FROM BookingDetail d JOIN Booking b ON b.BookingID=d.BookingID "
                + "WHERE d.RoomNumber=? AND d.IsProvisionalRoom=0 AND b.Status IN ('pending','confirmed','checked_in') AND "
                + "((" + RoomOccupancySql.overlaps("b", "d") + ") "
                + "OR (?=1 AND b.Status='checked_in' AND d.CheckInDate<=?)) ORDER BY d.CheckInDate";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, roomNumber);
            ps.setObject(2, reopen);
            ps.setObject(3, start);
            ps.setBoolean(4, start.equals(today));
            ps.setObject(5, today);
            try (ResultSet rows = ps.executeQuery()) {
                rejectBookingConflicts(rows);
            }
        }
    }

    public boolean closeMaintenance(int roomNumber, int periodId, boolean endEarly) throws SQLException {
        LocalDate today = ReportPeriod.today();
        String state = endEarly ? "EndedAt" : "CancelledAt";
        String timing = endEarly ? "StartsOn<=?" : "StartsOn>?";
        String sql = "UPDATE RoomMaintenance SET " + state + "=SYSUTCDATETIME() "
                + "WHERE RoomNumber=? AND MaintenanceID=? AND ReopensOn>? AND " + timing
                + " AND CancelledAt IS NULL AND EndedAt IS NULL";
        try (Connection conn = getConnection()) {
            conn.setAutoCommit(false);
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, roomNumber);
                ps.setInt(2, periodId);
                ps.setObject(3, today);
                ps.setObject(4, today);
                if (ps.executeUpdate() != 1) {
                    conn.rollback();
                    return false;
                }
                if (endEarly) {
                    try (PreparedStatement markDirty = conn.prepareStatement(
                            "UPDATE Room SET NeedsCleaning=1 WHERE RoomNumber=?")) {
                        markDirty.setInt(1, roomNumber);
                        if (markDirty.executeUpdate() != 1) {
                            throw new SQLException("Could not mark room for cleaning after maintenance");
                        }
                    }
                }
                conn.commit();
                return true;
            } catch (SQLException | RuntimeException ex) {
                conn.rollback();
                throw ex;
            }
        }
    }

    private static void checkRemainingInventory(Connection conn, int typeId, int roomNumber, LocalDate today)
            throws SQLException {
        RoomTypeInventory inventory = RoomTypeInventory.load(conn, typeId, today, roomNumber);
        RoomTypeInventory.Stay conflict = inventory.moveHolds(conn);
        if (conflict != null) {
            throw new InventoryConflict(conflict.from, conflict.to, inventory.affectedBookings(conflict));
        }
    }

    private static boolean verifyRoomType(Connection conn, int type) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("SELECT IsActive FROM RoomType WHERE RoomTypeID=?")) {
            ps.setInt(1, type);
            try (ResultSet rows = ps.executeQuery()) {
                if (!rows.next()) {
                    throw new RoomManagementConflict("invalid-room-type");
                }
                return rows.getBoolean(1);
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

    private static void rejectBookingConflicts(ResultSet rows) throws SQLException {
        if (!rows.next()) return;
        LocalDate from = rows.getObject(2, LocalDate.class);
        LocalDate to = rows.getObject(3, LocalDate.class);
        Set<Integer> ids = new java.util.LinkedHashSet<>();
        do {
            ids.add(rows.getInt(1));
        } while (rows.next());
        throw new InventoryConflict(from, to, List.copyOf(ids));
    }

    private static void checkFixedBookings(Connection conn, int roomNumber, LocalDate today) throws SQLException {
        String sql = "SELECT b.BookingID,d.CheckInDate,d.CheckOutDate FROM BookingDetail d "
                + "JOIN Booking b ON b.BookingID=d.BookingID WHERE d.RoomNumber=? AND "
                + "(b.Status='checked_in' OR (d.IsProvisionalRoom=0 AND b.Status IN ('pending','confirmed') "
                + "AND d.CheckOutDate>? AND " + RoomOccupancySql.active("b") + ")) ORDER BY d.CheckInDate";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, roomNumber);
            ps.setObject(2, today);
            try (ResultSet rows = ps.executeQuery()) {
                rejectBookingConflicts(rows);
            }
        }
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
