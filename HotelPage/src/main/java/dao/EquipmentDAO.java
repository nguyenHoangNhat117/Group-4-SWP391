package dao;

import db.DBContext;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import model.Equipment;

public class EquipmentDAO extends DBContext {
    private static final String CATALOG = "SELECT e.EquipmentID,e.EquipmentCategoryID,e.EquipmentBrandID,e.Name,"
            + "e.Description,e.StockQuantity,e.IsActive,c.Name AS CategoryName,b.Name AS BrandName,"
            + "CASE WHEN e.PhotoData IS NULL THEN 0 ELSE 1 END AS UploadedPhoto, "
            + "COALESCE(CONVERT(int,e.PhotoSlot), CONVERT(int,c.PhotoSlot), -1) AS DisplayPhotoSlot "
            + "FROM dbo.Equipment e%s JOIN dbo.EquipmentCategory c ON c.EquipmentCategoryID=e.EquipmentCategoryID "
            + "JOIN dbo.EquipmentBrand b ON b.EquipmentBrandID=e.EquipmentBrandID ";
    private static final String ORDER = " ORDER BY c.Name,b.Name,e.Name,e.EquipmentID";
    private static final Pattern SEARCH_DIACRITICS = Pattern.compile("[\\p{M}đĐ]");

    public List<Equipment> search(String keyword, Integer categoryId, boolean activeOnly) throws SQLException {
        String query = Normalizer.normalize(keyword, Normalizer.Form.NFC);
        boolean matchDiacritics = SEARCH_DIACRITICS.matcher(Normalizer.normalize(query, Normalizer.Form.NFD)).find();
        String collation = matchDiacritics ? "Vietnamese_100_CI_AS" : "Latin1_General_100_CI_AI";
        String like = "%" + query.replace("~", "~~").replace("%", "~%")
                .replace("_", "~_").replace("[", "~[") + "%";
        try (Connection conn = getConnection();
                PreparedStatement ps = conn.prepareStatement(String.format(CATALOG, "")
                        + "WHERE e.Name COLLATE " + collation + " LIKE ? ESCAPE N'~'"
                        + (categoryId == null ? "" : " AND c.EquipmentCategoryID=?")
                        + (activeOnly ? " AND e.IsActive=1" : "") + ORDER)) {
            ps.setNString(1, like);
            if (categoryId != null) {
                ps.setInt(2, categoryId);
            }
            return items(ps);
        }
    }

    public List<Equipment> findRelated(int categoryId, int excludedId, int limit) throws SQLException {
        try (Connection conn = getConnection();
                PreparedStatement ps = conn.prepareStatement(String.format(CATALOG, "")
                        + "WHERE e.EquipmentCategoryID=? AND e.EquipmentID<>?" + ORDER
                        + " OFFSET 0 ROWS FETCH NEXT ? ROWS ONLY")) {
            ps.setInt(1, categoryId);
            ps.setInt(2, excludedId);
            ps.setInt(3, limit);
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
                row.getBoolean("IsActive"), row.getInt("DisplayPhotoSlot"),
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

    public enum Result { SAVED, DEACTIVATED, MISSING, DUPLICATE, INVALID_REFERENCE, CONFIGURED }

    public Result save(Equipment equipment, byte[] photo, BigDecimal compensation, BigDecimal partial) throws SQLException {
        boolean creating = equipment.getId() == 0;
        String sql = creating
                ? "INSERT dbo.Equipment(EquipmentCategoryID,EquipmentBrandID,Name,Description,PhotoData,MaxCompensation,PartialCompensation,"
                        + "StockQuantity,IsActive) VALUES(?,?,?,?,?,?,?,0,0)"
                : "UPDATE dbo.Equipment SET EquipmentCategoryID=?,EquipmentBrandID=?,Name=?,Description=?,"
                        + "PhotoData=COALESCE(?,PhotoData),MaxCompensation=?,PartialCompensation=? WHERE EquipmentID=?";
        try (Connection conn = getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, equipment.getCategoryId());
            ps.setInt(2, equipment.getBrandId());
            ps.setNString(3, equipment.getName());
            ps.setNString(4, equipment.getDescription());
            ps.setBytes(5, photo);
            ps.setBigDecimal(6, compensation);
            ps.setBigDecimal(7, partial);
            if (!creating) ps.setInt(8, equipment.getId());
            return ps.executeUpdate() == 1 ? Result.SAVED : Result.MISSING;
        } catch (SQLException ex) {
            if (ex.getErrorCode() == 2627 || ex.getErrorCode() == 2601) return Result.DUPLICATE;
            if (ex.getErrorCode() == 547) return Result.INVALID_REFERENCE;
            throw ex;
        }
    }

    public byte[] photo(int id, boolean staff) throws SQLException {
        try (Connection conn = getConnection()) {
            String sql = "SELECT e.PhotoData FROM dbo.Equipment e WHERE e.EquipmentID=?";
            if (!staff) {
                String configuredForSale = RoomEquipmentDAO.installed(conn)
                        ? " OR EXISTS (SELECT 1 FROM dbo.RoomTypeEquipment t JOIN dbo.RoomType rt ON rt.RoomTypeID=t.RoomTypeID"
                                + " WHERE t.EquipmentID=e.EquipmentID AND " + RoomTypeDAO.OPEN_FOR_SALE + ")"
                        : "";
                sql += " AND (e.IsActive=1" + configuredForSale + ")";
            }
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, id);
                try (ResultSet row = ps.executeQuery()) {
                    return row.next() ? row.getBytes(1) : null;
                }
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
                boolean inspections = RoomEquipmentDAO.installed(conn);
                if (inspections && OfflineOperationsDAO.money(conn,
                        "SELECT COUNT(*) FROM dbo.RoomTypeEquipment WHERE EquipmentID=?", id).signum() > 0) {
                    conn.rollback();
                    return Result.CONFIGURED;
                }
                boolean stayCharges = StayChargeDAO.installed(conn);
                String sql = "DELETE FROM dbo.Equipment WHERE EquipmentID=?"
                        + (stayCharges ? " AND NOT EXISTS (SELECT 1 FROM dbo.StayCharge WHERE EquipmentID=?)" : "")
                        + (inspections ? " AND NOT EXISTS (SELECT 1 FROM dbo.RoomEquipmentInspectionItem WHERE EquipmentID=?)" : "");
                try (PreparedStatement delete = conn.prepareStatement(sql)) {
                    delete.setInt(1, id);
                    if (stayCharges) delete.setInt(2, id);
                    if (inspections) delete.setInt(stayCharges ? 3 : 2, id);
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
}
