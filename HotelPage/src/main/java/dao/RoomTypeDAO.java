package dao;

import db.DBContext;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import model.RoomType;
import util.OnlineStayPolicy;
import util.ReportPeriod;
import util.RoomOccupancySql;

public class RoomTypeDAO extends DBContext {

    private static final String HAS_OPERATING_ROOM = "EXISTS (SELECT 1 FROM Room r "
            + "WHERE r.RoomTypeID=rt.RoomTypeID AND r.Status='available')";
    static final String OPEN_FOR_SALE = "rt.IsActive=1 AND " + HAS_OPERATING_ROOM;

    private static final String ACTIVE_STAY = "d.StayEndedAt IS NULL AND d.MissedAt IS NULL AND (b.Status='checked_in' OR (b.Status IN ('pending','confirmed') AND "
            + RoomOccupancySql.active("b") + " AND d.CheckOutDate>?))";

    private static final String ADMIN_TYPES = "SELECT rt.*, "
            + "(SELECT STRING_AGG(CONVERT(nvarchar(max), CONCAT_WS(N' ', NULLIF(TRIM(p.ProgramName), N''), "
            + "COALESCE(NULLIF(TRIM(p.Code), N''), CONCAT(N'#', p.DiscountID)))), N', ') "
            + "WITHIN GROUP (ORDER BY p.DiscountID) FROM DiscountRoomType dr "
            + "JOIN Discount p ON p.DiscountID=dr.DiscountID WHERE dr.RoomTypeID=rt.RoomTypeID) AS LinkedDiscounts, "
            + "(SELECT COUNT(*) FROM Room WHERE RoomTypeID=rt.RoomTypeID) AS RoomCount, "
            + "CASE WHEN EXISTS (SELECT 1 FROM RoomTypeEquipment e WHERE e.RoomTypeID=rt.RoomTypeID) THEN 1 ELSE 0 END AS HasEquipment, "
            + "usage.BookingCount,usage.ActiveBookingCount FROM RoomType rt OUTER APPLY ("
            + "SELECT COUNT(DISTINCT b.BookingID) AS BookingCount,"
            + "COUNT(DISTINCT CASE WHEN " + ACTIVE_STAY + " THEN b.BookingID END) AS ActiveBookingCount "
            + "FROM BookingDetail d JOIN Booking b ON b.BookingID=d.BookingID "
            + "LEFT JOIN Room r ON r.RoomNumber=d.RoomNumber "
            + "WHERE " + RoomOccupancySql.historicalType("d", "r") + "=rt.RoomTypeID) usage";

    public List<RoomType> getAll() {
        return getAll(false);
    }

    public List<RoomType> getAllActive() {
        return getAll(true);
    }

    private List<RoomType> getAll(boolean activeOnly) {
        List<RoomType> roomTypes = new ArrayList<>();
        String sql = "SELECT rt.* FROM RoomType rt" + (activeOnly ? " WHERE " + OPEN_FOR_SALE : "")
                + " ORDER BY rt.PricePerNight,rt.RoomTypeID";
        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql);
                ResultSet rows = ps.executeQuery()) {
            while (rows.next()) {
                roomTypes.add(mapRoomType(rows));
            }
        } catch (SQLException ex) {
            Logger.getLogger(RoomTypeDAO.class.getName()).log(Level.SEVERE, null, ex);
        }
        return roomTypes;
    }

    public List<RoomType> getAdminRoomTypes(String sort) throws SQLException {
        String order = "rt.RoomTypeID";
        if ("asc".equals(sort) || "desc".equals(sort)) {
            order = "rt.PricePerNight " + ("asc".equals(sort) ? "ASC" : "DESC") + ", " + order;
        }
        List<RoomType> types = new ArrayList<>();
        try (Connection conn = getConnection();
                PreparedStatement ps = conn.prepareStatement(ADMIN_TYPES + " ORDER BY " + order)) {
            ps.setObject(1, ReportPeriod.today());
            try (ResultSet rows = ps.executeQuery()) {
                while (rows.next()) {
                    types.add(mapAdminRoomType(rows));
                }
            }
        }
        return types;
    }

    public int getTotalPages() throws SQLException {
        String sql = "SELECT CEILING(COUNT(*) * 1.0 / 5) FROM RoomType";
        try (Connection conn = getConnection(); Statement statement = conn.createStatement();
                ResultSet rows = statement.executeQuery(sql)) {
            rows.next();
            return rows.getInt(1);
        }
    }

    public List<RoomType> getPage(int index) throws SQLException {
        List<RoomType> roomTypes = new ArrayList<>();
        String sql = ADMIN_TYPES + " ORDER BY rt.RoomTypeID OFFSET ? ROWS FETCH NEXT 5 ROWS ONLY";
        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setObject(1, ReportPeriod.today());
            ps.setLong(2, (index - 1L) * 5);
            try (ResultSet rows = ps.executeQuery()) {
                while (rows.next()) {
                    roomTypes.add(mapAdminRoomType(rows));
                }
            }
        }
        return roomTypes;
    }

    public RoomType getAdminRoomType(int id) throws SQLException {
        String sql = ADMIN_TYPES + " WHERE rt.RoomTypeID=?";
        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setObject(1, ReportPeriod.today());
            ps.setInt(2, id);
            try (ResultSet rows = ps.executeQuery()) {
                return rows.next() ? mapAdminRoomType(rows) : null;
            }
        }
    }

    public enum SaleResult { UPDATED, NO_ROOMS, NO_EQUIPMENT, MISSING_BOTH, NOT_FOUND }

    public SaleResult setActive(int id, boolean active) throws SQLException {
        String inspect = "SELECT CASE WHEN " + HAS_OPERATING_ROOM + " THEN 1 ELSE 0 END, "
                + "CASE WHEN EXISTS (SELECT 1 FROM RoomTypeEquipment e WITH (HOLDLOCK) "
                + "WHERE e.RoomTypeID=rt.RoomTypeID) THEN 1 ELSE 0 END "
                + "FROM RoomType rt WITH (UPDLOCK,HOLDLOCK) WHERE rt.RoomTypeID=?";
        try (Connection conn = getConnection()) {
            conn.setAutoCommit(false);
            try (PreparedStatement read = conn.prepareStatement(inspect);
                    PreparedStatement update = conn.prepareStatement(
                            "UPDATE RoomType SET IsActive=? WHERE RoomTypeID=?")) {
                BookingDAO.lockRoomType(conn, id);
                read.setInt(1, id);
                try (ResultSet rows = read.executeQuery()) {
                    if (!rows.next()) {
                        conn.rollback();
                        return SaleResult.NOT_FOUND;
                    }
                    if (active) {
                        boolean hasRoom = rows.getBoolean(1);
                        boolean hasEquipment = rows.getBoolean(2);
                        if (!hasRoom || !hasEquipment) {
                            conn.rollback();
                            if (!hasRoom && !hasEquipment) return SaleResult.MISSING_BOTH;
                            return hasRoom ? SaleResult.NO_EQUIPMENT : SaleResult.NO_ROOMS;
                        }
                    }
                }
                update.setBoolean(1, active);
                update.setInt(2, id);
                update.executeUpdate();
                conn.commit();
                return SaleResult.UPDATED;
            } catch (SQLException ex) {
                conn.rollback();
                throw ex;
            }
        }
    }

    static void hideIfNoOperatingRoom(Connection conn, int id) throws SQLException {
        try (PreparedStatement update = conn.prepareStatement("UPDATE rt SET IsActive=0 FROM RoomType rt "
                + "WHERE rt.RoomTypeID=? AND rt.IsActive=1 AND NOT " + HAS_OPERATING_ROOM)) {
            update.setInt(1, id);
            update.executeUpdate();
        }
    }

    public enum SaveResult { SAVED, DUPLICATE_NAME, FAILED }

    public static final class CapacityConflict extends SQLException {
        private final List<Integer> bookingIds;

        private final boolean fewerBeds;

        CapacityConflict(Set<Integer> bookingIds, boolean fewerBeds) {
            super("Room type capacity affects upcoming bookings");
            this.bookingIds = List.copyOf(bookingIds);
            this.fewerBeds = fewerBeds;
        }

        public boolean isBedReduction() { return fewerBeds; }
        public List<Integer> getBookingIds() { return bookingIds; }
    }

    public SaveResult saveRoomType(RoomType roomType) throws SQLException {
        return saveRoomType(roomType, ignored -> {});
    }

    public SaveResult saveRoomType(RoomType roomType, java.util.function.Consumer<String> afterCommit) throws SQLException {
        if (roomType.getPricePerNight().signum() <= 0) {
            return SaveResult.FAILED;
        }
        int id = roomType.getId();
        boolean creating = id == 0;
        String sql = creating
                ? "INSERT INTO RoomType(Name,Description,PricePerNight,Beds,IncludedAdults,Capacity,MaxChildren,MaxInfants,"
                + "MaxTotalGuests,ChildSurchargePerNight,Picture,IsActive) VALUES(?,?,?,?,?,?,?,?,?,?,?,0)"
                : "UPDATE RoomType SET Name=?,Description=?,PricePerNight=?,Beds=?,IncludedAdults=?,Capacity=?,MaxChildren=?,MaxInfants=?,MaxTotalGuests=?,ChildSurchargePerNight=?,"
                + "Picture=COALESCE(?,Picture) WHERE RoomTypeID=?";
        try (Connection conn = getConnection()) {
            conn.setAutoCommit(false);
            try (PreparedStatement save = conn.prepareStatement(sql)) {
                String oldPicture = creating ? null : checkCapacityReduction(conn, roomType);
                if (roomTypeNameExists(conn, roomType.getName(), id)) {
                    conn.rollback();
                    return SaveResult.DUPLICATE_NAME;
                }
                save.setNString(1, roomType.getName());
                save.setNString(2, roomType.getDescription());
                save.setBigDecimal(3, roomType.getPricePerNight());
                save.setInt(4, roomType.getBeds());
                save.setInt(5, roomType.getIncludedAdults());
                save.setInt(6, roomType.getCapacity());
                save.setInt(7, roomType.getMaxChildren());
                save.setInt(8, roomType.getMaxInfants());
                save.setInt(9, roomType.getMaxTotalGuests());
                save.setBigDecimal(10, roomType.getChildSurchargePerNight());
                save.setNString(11, roomType.getPicture());
                if (!creating) {
                    save.setInt(12, id);
                }
                if (save.executeUpdate() != 1) {
                    conn.rollback();
                    return SaveResult.FAILED;
                }
                conn.commit();
                if (roomType.getPicture() != null) afterCommit.accept(oldPicture);
                return SaveResult.SAVED;
            } catch (SQLException ex) {
                conn.rollback();
                if (ex.getErrorCode() == 2601 || ex.getErrorCode() == 2627) {
                    return SaveResult.DUPLICATE_NAME;
                }
                throw ex;
            }
        }
    }

    private String checkCapacityReduction(Connection conn, RoomType proposed) throws SQLException {
        RoomType current;
        try (PreparedStatement read = conn.prepareStatement(
                "SELECT * FROM RoomType WITH (UPDLOCK,HOLDLOCK) WHERE RoomTypeID=?")) {
            read.setInt(1, proposed.getId());
            try (ResultSet rows = read.executeQuery()) {
                if (!rows.next()) return null;
                current = mapRoomType(rows);
            }
        }
        Set<Integer> affected = capacityConflicts(conn, current, proposed);
        if (!affected.isEmpty()) throw new CapacityConflict(affected, proposed.getBeds() < current.getBeds());
        return current.getPicture();
    }

    public Set<Integer> capacityConflicts(RoomType current, RoomType proposed) throws SQLException {
        try (Connection conn = getConnection()) {
            return capacityConflicts(conn, current, proposed);
        }
    }

    private Set<Integer> capacityConflicts(Connection conn, RoomType current, RoomType proposed) throws SQLException {
        boolean fewerAdults = proposed.getCapacity() < current.getCapacity();
        boolean fewerChildren = proposed.getMaxChildren() < current.getMaxChildren();
        boolean fewerInfants = proposed.getMaxInfants() < current.getMaxInfants();
        boolean lowerTotal = proposed.getMaxTotalGuests() < current.getMaxTotalGuests();
        boolean fewerBeds = proposed.getBeds() < current.getBeds();
        if (!fewerBeds && !fewerAdults && !fewerChildren && !fewerInfants && !lowerTotal) return Set.of();

        String sql = "SELECT b.BookingID, d.GuestCount, d.BookedAdults, d.BookedChildren, d.BookedInfants, d.ActualAdults,d.ActualChildren,d.ActualInfants,d.StayEndedAt "
                + "FROM BookingDetail d JOIN Booking b ON b.BookingID=d.BookingID "
                + "LEFT JOIN Room r ON r.RoomNumber=d.RoomNumber "
                + "WHERE COALESCE(d.RoomTypeID,r.RoomTypeID)=? AND " + ACTIVE_STAY + " ORDER BY b.BookingID";
        Set<Integer> affected = new LinkedHashSet<>();
        try (PreparedStatement read = conn.prepareStatement(sql)) {
            read.setInt(1, proposed.getId());
            read.setObject(2, ReportPeriod.today());
            try (ResultSet rows = read.executeQuery()) {
                while (rows.next()) {
                    if (fewerBeds) {
                        affected.add(rows.getInt("BookingID"));
                        continue;
                    }
                    Integer adults = rows.getObject("BookedAdults", Integer.class);
                    Integer children = rows.getObject("BookedChildren", Integer.class);
                    boolean incompatible;
                    if (adults != null && children != null) {
                        int infants = rows.getInt("BookedInfants");
                        incompatible = !OnlineStayPolicy.fitsParty(adults, children, infants, proposed.getCapacity(),
                                proposed.getMaxChildren(), proposed.getMaxInfants(), proposed.getMaxTotalGuests());
                    } else {
                        // Older bookings only have a headcount. Require review if it could exceed a reduced limit.
                        int guests = rows.getInt("GuestCount");
                        incompatible = (fewerAdults && guests > proposed.getCapacity())
                                || (lowerTotal && guests > proposed.getMaxTotalGuests())
                                || ((fewerAdults || fewerChildren)
                                    && guests > (long) proposed.getCapacity() + proposed.getMaxChildren())
                                || (fewerInfants && guests - 1 > proposed.getMaxInfants());
                    }
                    if (rows.getObject("StayEndedAt")==null && rows.getInt("ActualAdults")>0) {
                        incompatible |= !OnlineStayPolicy.fitsParty(rows.getInt("ActualAdults"),rows.getInt("ActualChildren"),
                                rows.getInt("ActualInfants"),proposed.getCapacity(),proposed.getMaxChildren(),
                                proposed.getMaxInfants(),proposed.getMaxTotalGuests());
                    }
                    if (incompatible) affected.add(rows.getInt("BookingID"));
                }
            }
        }
        return affected;
    }

    public enum DeleteResult {
        DELETED, IN_USE, LINKED_DISCOUNT, NOT_FOUND, FAILED
    }

    public boolean pictureInUse(String picture) throws SQLException {
        try (Connection conn = getConnection();
                PreparedStatement ps = conn.prepareStatement("SELECT 1 FROM RoomType WHERE Picture=?")) {
            ps.setNString(1, picture);
            try (ResultSet rows = ps.executeQuery()) {
                return rows.next();
            }
        }
    }

    public DeleteResult deleteRoomType(int id, java.util.function.Consumer<String> afterCommit) {
        String lockSql = "SELECT Picture FROM RoomType WITH (XLOCK, HOLDLOCK) WHERE RoomTypeID=?";
        String deleteSql = "DELETE FROM RoomType WHERE RoomTypeID=?";
        try (Connection conn = getConnection()) {
            conn.setAutoCommit(false);
            try (PreparedStatement lock = conn.prepareStatement(lockSql);
                    PreparedStatement delete = conn.prepareStatement(deleteSql)) {
                String oldPicture;
                lock.setInt(1, id);
                try (ResultSet roomType = lock.executeQuery()) {
                    if (!roomType.next()) {
                        conn.rollback();
                        return DeleteResult.NOT_FOUND;
                    }
                    oldPicture = roomType.getString(1);
                }
                try (PreparedStatement discounts = conn.prepareStatement(
                        "SELECT 1 FROM DiscountRoomType WHERE RoomTypeID=?")) {
                    discounts.setInt(1, id);
                    try (ResultSet rows = discounts.executeQuery()) {
                        if (rows.next()) {
                            conn.rollback();
                            return DeleteResult.LINKED_DISCOUNT;
                        }
                    }
                }
                delete.setInt(1, id);
                try {
                    delete.executeUpdate();
                } catch (SQLException ex) {
                    // Other foreign keys may still reference this type.
                    if (ex.getErrorCode() == 547) {
                        conn.rollback();
                        return DeleteResult.IN_USE;
                    }
                    throw ex;
                }
                conn.commit();
                afterCommit.accept(oldPicture);
                return DeleteResult.DELETED;
            } catch (SQLException ex) {
                conn.rollback();
                throw ex;
            }
        } catch (SQLException ex) {
            Logger.getLogger(RoomTypeDAO.class.getName()).log(Level.SEVERE, null, ex);
            return DeleteResult.FAILED;
        }
    }

    public RoomType getRoomTypeById(int id) {
        return getRoomTypeById(id, false);
    }

    public RoomType getActiveRoomTypeById(int id) {
        return getRoomTypeById(id, true);
    }

    private RoomType getRoomTypeById(int id, boolean activeOnly) {
        String sql = "SELECT rt.* FROM RoomType rt WHERE rt.RoomTypeID=?"
                + (activeOnly ? " AND " + OPEN_FOR_SALE : "");
        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rows = ps.executeQuery()) {
                return rows.next() ? mapRoomType(rows) : null;
            }
        } catch (SQLException ex) {
            Logger.getLogger(RoomTypeDAO.class.getName()).log(Level.SEVERE, null, ex);
            return null;
        }
    }

    private static boolean roomTypeNameExists(Connection conn, String name, int id) throws SQLException {
        String sql = "SELECT 1 FROM RoomType WITH (UPDLOCK,HOLDLOCK) "
                + "WHERE Name COLLATE Latin1_General_100_CI_AS=? AND RoomTypeID<>?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setNString(1, name);
            ps.setInt(2, id);
            try (ResultSet rows = ps.executeQuery()) {
                return rows.next();
            }
        }
    }

    static RoomType mapRoomType(ResultSet row) throws SQLException {
        RoomType type = new RoomType(row.getInt("RoomTypeID"), row.getString("Name"), row.getString("Description"),
                row.getBigDecimal("PricePerNight"), row.getInt("Beds"), row.getInt("Capacity"), row.getString("Picture"));
        type.setIncludedAdults(row.getInt("IncludedAdults"));
        type.setMaxChildren(row.getInt("MaxChildren"));
        type.setMaxInfants(row.getInt("MaxInfants"));
        type.setMaxTotalGuests(row.getInt("MaxTotalGuests"));
        type.setActive(row.getBoolean("IsActive"));
        return type;
    }

    private static RoomType mapAdminRoomType(ResultSet row) throws SQLException {
        RoomType type = mapRoomType(row);
        type.setUsage(row.getInt("RoomCount"), row.getInt("BookingCount"), row.getInt("ActiveBookingCount"));
        type.setLinkedDiscounts(row.getString("LinkedDiscounts"));
        type.setEquipmentConfigured(row.getBoolean("HasEquipment"));
        return type;
    }
}
