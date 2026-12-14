package dao;

import db.DBContext;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import model.Equipment;
import model.EquipmentRental;
import util.ReportPeriod;

public class EquipmentDAO extends DBContext {
    private static final String CATALOG = "SELECT e.EquipmentID,e.EquipmentCategoryID,e.EquipmentBrandID,e.Name,"
            + "e.Description,e.StockQuantity,e.DailyRentalPrice,e.IsActive,c.Name AS CategoryName,b.Name AS BrandName,"
            + "CASE WHEN e.PhotoData IS NULL THEN 0 ELSE 1 END AS UploadedPhoto, "
            + "COALESCE(CONVERT(int,e.PhotoSlot), CONVERT(int,c.PhotoSlot), -1) AS DisplayPhotoSlot "
            + "FROM dbo.Equipment e%s JOIN dbo.EquipmentCategory c ON c.EquipmentCategoryID=e.EquipmentCategoryID "
            + "JOIN dbo.EquipmentBrand b ON b.EquipmentBrandID=e.EquipmentBrandID ";
    private static final String ORDER = " ORDER BY c.Name,b.Name,e.Name,e.EquipmentID";

    public List<Equipment> search(String keyword, Integer categoryId, boolean activeOnly) throws SQLException {
        String like = "%" + keyword.replace("~", "~~").replace("%", "~%")
                .replace("_", "~_").replace("[", "~[") + "%";
        try (Connection conn = getConnection();
                PreparedStatement ps = conn.prepareStatement(String.format(CATALOG, "")
                        + "WHERE e.Name COLLATE Latin1_General_100_CI_AI LIKE ? ESCAPE N'~'"
                        + (categoryId == null ? "" : " AND c.EquipmentCategoryID=?")
                        + (activeOnly ? " AND e.IsActive=1" : "") + ORDER)) {
            ps.setNString(1, like);
            if (categoryId != null) {
                ps.setInt(2, categoryId);
            }
            return items(ps);
        }
    }

    public Equipment find(int id) throws SQLException {
        try (Connection conn = getConnection()) {
            return find(conn, id, false);
        }
    }

    static Equipment find(Connection conn, int id, boolean lock) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(String.format(CATALOG, lock ? " WITH (UPDLOCK,HOLDLOCK)" : "")
                + "WHERE e.EquipmentID=?")) {
            ps.setInt(1, id);
            try (ResultSet row = ps.executeQuery()) {
                return row.next() ? item(row) : null;
            }
        }
    }

    private static Equipment item(ResultSet row) throws SQLException {
        return new Equipment(row.getInt("EquipmentID"), row.getInt("EquipmentCategoryID"),
                row.getInt("EquipmentBrandID"), row.getNString("CategoryName"), row.getNString("BrandName"),
                row.getNString("Name"), row.getNString("Description"), row.getInt("StockQuantity"),
                row.getBigDecimal("DailyRentalPrice"), row.getBoolean("IsActive"), row.getInt("DisplayPhotoSlot"),
                row.getBoolean("UploadedPhoto"));
    }

    private static List<Equipment> items(PreparedStatement ps) throws SQLException {
        List<Equipment> result = new ArrayList<>();
        try (ResultSet rows = ps.executeQuery()) {
            while (rows.next()) {
                result.add(item(rows));
            }
        }
        return result;
    }

    public Map<Integer, String> categories() throws SQLException {
        return options("SELECT EquipmentCategoryID,Name FROM dbo.EquipmentCategory ORDER BY Name");
    }

    public Map<Integer, String> brands() throws SQLException {
        return options("SELECT EquipmentBrandID,Name FROM dbo.EquipmentBrand ORDER BY Name");
    }

    public static final class Category {
        private final int id;
        private final String name;
        private final int photoSlot;

        private Category(int id, String name, int photoSlot) {
            this.id = id;
            this.name = name;
            this.photoSlot = photoSlot;
        }

        public int getId() { return id; }
        public String getName() { return name; }
        public int getPhotoSlot() { return photoSlot; }
    }

    public List<Category> catalogCategories(boolean activeOnly) throws SQLException {
        String sql = "SELECT c.EquipmentCategoryID,c.Name,COALESCE(CONVERT(int,c.PhotoSlot),-1) FROM dbo.EquipmentCategory c "
                + (activeOnly ? "WHERE EXISTS (SELECT 1 FROM dbo.Equipment e WHERE e.EquipmentCategoryID=c.EquipmentCategoryID AND e.IsActive=1) " : "")
                + "ORDER BY COALESCE(CONVERT(int,c.PhotoSlot),255),c.Name,c.EquipmentCategoryID";
        List<Category> categories = new ArrayList<>();
        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql);
                ResultSet rows = ps.executeQuery()) {
            while (rows.next()) {
                categories.add(new Category(rows.getInt(1), rows.getNString(2), rows.getInt(3)));
            }
        }
        return categories;
    }

    private Map<Integer, String> options(String sql) throws SQLException {
        Map<Integer, String> options = new LinkedHashMap<>();
        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql);
                ResultSet rows = ps.executeQuery()) {
            while (rows.next()) {
                options.put(rows.getInt(1), rows.getNString(2));
            }
        }
        return options;
    }

    public enum Result { SAVED, DEACTIVATED, MISSING, DUPLICATE, INVALID_REFERENCE, RESERVED_STOCK }

    public Result save(Equipment equipment, byte[] photo) throws SQLException {
        boolean creating = equipment.getId() == 0;
        String fields = "EquipmentCategoryID=?,EquipmentBrandID=?,Name=?,Description=?,StockQuantity=?,DailyRentalPrice=?,IsActive=?,PhotoData=COALESCE(?,PhotoData)";
        String sql = creating
                ? "INSERT dbo.Equipment(EquipmentCategoryID,EquipmentBrandID,Name,Description,StockQuantity,DailyRentalPrice,IsActive,PhotoData) "
                        + "VALUES(?,?,?,?,?,?,?,?)"
                : "UPDATE dbo.Equipment SET " + fields + " WHERE EquipmentID=?";
        try (Connection conn = getConnection()) {
            conn.setAutoCommit(false);
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                if (!creating) {
                    Equipment previous = find(conn, equipment.getId(), true);
                    if (previous == null) {
                        conn.rollback();
                        return Result.MISSING;
                    }
                    if (equipment.getStock() < previous.getStock()
                            && equipment.getStock() < reserved(conn, ReportPeriod.today(), LocalDate.of(9999, 12, 31),
                                    equipment.getId()).getOrDefault(equipment.getId(), 0L)) {
                        conn.rollback();
                        return Result.RESERVED_STOCK;
                    }
                    ps.setInt(9, equipment.getId());
                }
                ps.setInt(1, equipment.getCategoryId());
                ps.setInt(2, equipment.getBrandId());
                ps.setNString(3, equipment.getName());
                ps.setNString(4, equipment.getDescription());
                ps.setInt(5, equipment.getStock());
                ps.setBigDecimal(6, equipment.getDailyPrice());
                ps.setBoolean(7, equipment.isActive());
                ps.setBytes(8, photo);
                ps.executeUpdate();
                conn.commit();
                return Result.SAVED;
            } catch (SQLException ex) {
                conn.rollback();
                if (ex.getErrorCode() == 2627 || ex.getErrorCode() == 2601) {
                    return Result.DUPLICATE;
                }
                if (ex.getErrorCode() == 547) {
                    return Result.INVALID_REFERENCE;
                }
                throw ex;
            }
        }
    }

    public byte[] photo(int id, boolean staff) throws SQLException {
        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(
                "SELECT PhotoData FROM dbo.Equipment WHERE EquipmentID=?" + (staff ? "" : " AND IsActive=1"))) {
            ps.setInt(1, id);
            try (ResultSet row = ps.executeQuery()) {
                return row.next() ? row.getBytes(1) : null;
            }
        }
    }

    public Result delete(int id) throws SQLException {
        try (Connection conn = getConnection()) {
            conn.setAutoCommit(false);
            try {
                if (find(conn, id, true) == null) {
                    conn.rollback();
                    return Result.MISSING;
                }
                boolean stayCharges = StayChargeDAO.installed(conn);
                String sql = "DELETE FROM dbo.Equipment WHERE EquipmentID=?"
                        + " AND NOT EXISTS (SELECT 1 FROM dbo.BookingEquipment WHERE EquipmentID=?)"
                        + (stayCharges ? " AND NOT EXISTS (SELECT 1 FROM dbo.StayCharge WHERE EquipmentID=?)" : "");
                try (PreparedStatement delete = conn.prepareStatement(sql)) {
                    delete.setInt(1, id);
                    delete.setInt(2, id);
                    if (stayCharges) delete.setInt(3, id);
                    if (delete.executeUpdate() == 1) {
                        conn.commit();
                        return Result.SAVED;
                    }
                }
                try (PreparedStatement deactivate = conn.prepareStatement("UPDATE dbo.Equipment SET IsActive=0 WHERE EquipmentID=?")) {
                    deactivate.setInt(1, id);
                    deactivate.executeUpdate();
                }
                conn.commit();
                return Result.DEACTIVATED;
            } catch (SQLException ex) {
                conn.rollback();
                throw ex;
            }
        }
    }

    public static final class Offer {
        private final Equipment item;
        private final int available;

        private Offer(Equipment item, int available) {
            this.item = item;
            this.available = available;
        }

        public static Offer unlisted(EquipmentRental rental) {
            return new Offer(new Equipment(rental.getEquipmentId(), 0, 0, "", "",
                    rental.getName(), "", 0, rental.getDailyPrice(), false), 0);
        }

        public Equipment getItem() { return item; }
        public int getAvailable() { return available; }
    }

    public List<Offer> offers(LocalDate from, LocalDate to) throws SQLException {
        return offers(from, to, Map.of());
    }

    public List<Offer> offers(LocalDate from, LocalDate to, Map<Integer, Long> selected) throws SQLException {
        try (Connection conn = getConnection();
                PreparedStatement ps = conn.prepareStatement(String.format(CATALOG, "") + "WHERE e.IsActive=1" + ORDER)) {
            List<Equipment> items = items(ps);
            Map<Integer, Long> reserved = reserved(conn, from, to, null);
            List<Offer> offers = new ArrayList<>();
            for (Equipment item : items) {
                offers.add(new Offer(item, (int) Math.max(0,
                        available(item, reserved) - selected.getOrDefault(item.getId(), 0L))));
            }
            return offers;
        }
    }

    private static int available(Equipment item, Map<Integer, Long> reserved) {
        return (int) Math.max(0, item.getStock() - reserved.getOrDefault(item.getId(), 0L));
    }

    // Use the peak simultaneous reservations. Disjoint rentals do not compete for the same unit.
    private static Map<Integer, Long> reserved(Connection conn, LocalDate from, LocalDate to, Integer equipmentId)
            throws SQLException {
        String rentals = "SELECT e.EquipmentID,e.RentalStartDate,e.RentalEndDate,e.Quantity,d.BookingID "
                + "FROM dbo.BookingEquipment e JOIN dbo.BookingDetail d ON d.BookingDetailID=e.BookingDetailID WHERE d.StayEndedAt IS NULL AND d.MissedAt IS NULL";
        if (StayChargeDAO.installed(conn)) {
            rentals += " UNION ALL SELECT EquipmentID,RentalStart,RentalEnd,Quantity,BookingID FROM dbo.StayCharge"
                    + " WHERE Kind='rental' AND Status='posted' AND StockReleased=0 AND EXISTS (SELECT 1 FROM BookingDetail bd WHERE bd.BookingDetailID=StayCharge.BookingDetailID AND bd.StayEndedAt IS NULL)";
        }
        String sql = "SELECT e.EquipmentID,e.RentalStartDate,e.RentalEndDate,e.Quantity "
                + "FROM (" + rentals + ") e JOIN dbo.Booking b ON b.BookingID=e.BookingID "
                + "WHERE e.RentalStartDate<? AND e.RentalEndDate>? "
                + "AND (b.Status IN ('confirmed','checked_in') OR (b.Status='pending' AND b.HoldExpiresAt>SYSUTCDATETIME()))"
                + (equipmentId == null ? "" : " AND e.EquipmentID=?");
        Map<Integer, TreeMap<LocalDate, Long>> events = new HashMap<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setObject(1, to);
            ps.setObject(2, from);
            if (equipmentId != null) {
                ps.setInt(3, equipmentId);
            }
            try (ResultSet rows = ps.executeQuery()) {
                while (rows.next()) {
                    LocalDate start = rows.getObject("RentalStartDate", LocalDate.class);
                    LocalDate end = rows.getObject("RentalEndDate", LocalDate.class);
                    long quantity = rows.getInt("Quantity");
                    TreeMap<LocalDate, Long> dates = events.computeIfAbsent(rows.getInt("EquipmentID"), id -> new TreeMap<>());
                    dates.merge(start.isBefore(from) ? from : start, quantity, Long::sum);
                    dates.merge(end.isAfter(to) ? to : end, -quantity, Long::sum);
                }
            }
        }
        Map<Integer, Long> peak = new HashMap<>();
        events.forEach((id, dates) -> {
            long used = 0;
            long highest = 0;
            for (long change : dates.values()) {
                used += change;
                highest = Math.max(highest, used);
            }
            peak.put(id, highest);
        });
        return peak;
    }

    // Product locks are taken in id order and held until the booking and its rental rows commit.
    static String checkAndLock(Connection conn, LocalDate from, LocalDate to, List<EquipmentRental> rentals)
            throws SQLException {
        Map<Integer, Long> quantities = new TreeMap<>();
        Map<Integer, Equipment> items = new HashMap<>();
        for (EquipmentRental rental : rentals) {
            quantities.merge(rental.getEquipmentId(), (long) rental.getQuantity(), Long::sum);
        }
        for (int id : quantities.keySet()) {
            items.put(id, find(conn, id, true));
        }
        for (EquipmentRental rental : rentals) {
            Equipment item = items.get(rental.getEquipmentId());
            if (item == null || !item.isActive() || item.getDailyPrice().compareTo(rental.getDailyPrice()) != 0
                    || !item.getName().equals(rental.getName())) {
                return rental.getName();
            }
        }
        for (Map.Entry<Integer, Long> order : quantities.entrySet()) {
            Equipment item = items.get(order.getKey());
            if (order.getValue() > available(item, reserved(conn, from, to, item.getId()))) {
                return item.getName();
            }
        }
        return null;
    }

    static void saveRentals(Connection conn, int detailId, List<EquipmentRental> rentals) throws SQLException {
        if (rentals.isEmpty()) {
            return;
        }
        String sql = "INSERT dbo.BookingEquipment(BookingDetailID,EquipmentID,EquipmentName,Quantity,DailyRentalPrice,"
                + "RentalStartDate,RentalEndDate) VALUES(?,?,?,?,?,?,?)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            for (EquipmentRental rental : rentals) {
                ps.setInt(1, detailId);
                ps.setInt(2, rental.getEquipmentId());
                ps.setNString(3, rental.getName());
                ps.setInt(4, rental.getQuantity());
                ps.setBigDecimal(5, rental.getDailyPrice());
                ps.setObject(6, rental.getStart());
                ps.setObject(7, rental.getEnd());
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    static Map<Integer, List<EquipmentRental>> bookingRentals(Connection conn, int bookingId) throws SQLException {
        Map<Integer, List<EquipmentRental>> result = new HashMap<>();
        String sql = "SELECT e.* FROM dbo.BookingEquipment e JOIN dbo.BookingDetail d ON d.BookingDetailID=e.BookingDetailID "
                + "WHERE d.BookingID=? ORDER BY e.BookingDetailID,e.EquipmentName,e.EquipmentID";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, bookingId);
            try (ResultSet row = ps.executeQuery()) {
                while (row.next()) {
                    EquipmentRental rental = new EquipmentRental(row.getInt("EquipmentID"), row.getNString("EquipmentName"),
                            row.getInt("Quantity"), row.getBigDecimal("DailyRentalPrice"),
                            row.getObject("RentalStartDate", LocalDate.class), row.getObject("RentalEndDate", LocalDate.class));
                    result.computeIfAbsent(row.getInt("BookingDetailID"), id -> new ArrayList<>()).add(rental);
                }
            }
        }
        return result;
    }
}
