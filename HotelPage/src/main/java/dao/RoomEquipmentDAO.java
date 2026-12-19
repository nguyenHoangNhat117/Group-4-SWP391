package dao;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import model.RoomType;

public class RoomEquipmentDAO extends OfflineOperationsDAO {
    private static final String INSTALL = "Cần cập nhật room_equipment_defaults.sql.";
    private static final BigDecimal ZERO = BigDecimal.ZERO;
    private static final BigDecimal MAX_AMOUNT = BigDecimal.valueOf(1_000_000_000L);

    static boolean installed(Connection c) throws SQLException {
        return money(c, "SELECT CASE WHEN OBJECT_ID('dbo.RoomEquipmentInspectionItem','U') IS NULL THEN 0 ELSE 1 END")
                .signum() != 0;
    }

    public Map<String, Object> setup(int type) throws SQLException {
        try (Connection c = getConnection()) {
            require(installed(c), INSTALL);
            List<Map<String, Object>> types = rows(c, "SELECT rt.RoomTypeID,rt.Name,rt.Picture,"
                    + "(SELECT COUNT(*) FROM dbo.RoomTypeEquipment t WHERE t.RoomTypeID=rt.RoomTypeID) AS DeviceCount "
                    + "FROM dbo.RoomType rt ORDER BY rt.IsActive DESC,rt.Name,rt.RoomTypeID");
            types.forEach(room -> room.put("DisplayPicture",
                    RoomType.displayPicture((String) room.get("Name"), (String) room.get("Picture"))));
            require(type == 0 || types.stream().anyMatch(room -> room.get("RoomTypeID").equals(type)), "Không tìm thấy hạng phòng.");
            return Map.of("types", types, "items", type == 0 ? List.of() : rows(c,
                    "SELECT e.EquipmentID,e.Name,b.Name AS Brand,c.Name AS Category,e.MaxCompensation,COALESCE(t.Quantity,0) AS Quantity "
                    + "FROM dbo.Equipment e JOIN dbo.EquipmentBrand b ON b.EquipmentBrandID=e.EquipmentBrandID "
                    + "JOIN dbo.EquipmentCategory c ON c.EquipmentCategoryID=e.EquipmentCategoryID "
                    + "LEFT JOIN dbo.RoomTypeEquipment t ON t.EquipmentID=e.EquipmentID AND t.RoomTypeID=? "
                    + "ORDER BY e.Name,b.Name,e.EquipmentID", type));
        }
    }

    public void saveSetup(int type, Map<Integer, Integer> quantities, Map<Integer, Integer> original) throws SQLException {
        transaction(c -> {
            require(installed(c), INSTALL);
            BookingDAO.lockRoomType(c, type);
            require(money(c, "SELECT COUNT(*) FROM dbo.RoomType WHERE RoomTypeID=?", type).signum() == 1,
                    "Không tìm thấy hạng phòng.");
            Map<Integer, Integer> current = new LinkedHashMap<>();
            for (Map<String, Object> row : rows(c, "SELECT EquipmentID,Quantity FROM dbo.RoomTypeEquipment WHERE RoomTypeID=?", type)) {
                current.put((Integer) row.get("EquipmentID"), (Integer) row.get("Quantity"));
            }
            require(current.equals(original), "Cấu hình đã đổi ở một màn hình khác. Tải lại trước khi lưu.");
            execute(c, "DELETE FROM dbo.RoomTypeEquipment WHERE RoomTypeID=?", type);
            for (Map.Entry<Integer, Integer> item : quantities.entrySet()) {
                require(item.getValue() > 0 && item.getValue() <= 1000, "Số lượng mỗi thiết bị phải từ 1 đến 1.000.");
                int saved = execute(c, "INSERT dbo.RoomTypeEquipment(RoomTypeID,EquipmentID,Quantity) "
                        + "SELECT ?,EquipmentID,? FROM dbo.Equipment WITH(HOLDLOCK) WHERE EquipmentID=? AND MaxCompensation IS NOT NULL",
                        type, item.getValue(), item.getKey());
                require(saved == 1, "Cần nhập mức bồi thường tối đa cho các thiết bị đã chọn.");
            }
            return null;
        });
    }

    public BigDecimal compensation(int equipment) throws SQLException {
        try (Connection c = getConnection()) {
            if (!installed(c)) return null;
            List<Map<String, Object>> values = rows(c, "SELECT MaxCompensation FROM dbo.Equipment WHERE EquipmentID=?", equipment);
            return values.isEmpty() ? null : (BigDecimal) values.get(0).get("MaxCompensation");
        }
    }

    public BigDecimal partialCompensation(int equipment) throws SQLException {
        try (Connection c = getConnection()) {
            var list=rows(c,"SELECT PartialCompensation FROM dbo.Equipment WHERE EquipmentID=?",equipment);
            return list.isEmpty()?null:(BigDecimal)list.get(0).get("PartialCompensation");
        }
    }

    public Map<Integer, BigDecimal> compensations() throws SQLException {
        try (Connection c = getConnection()) {
            if (!installed(c)) return Map.of();
            Map<Integer, BigDecimal> values = new LinkedHashMap<>();
            for (Map<String, Object> row : rows(c, "SELECT EquipmentID,MaxCompensation FROM dbo.Equipment WHERE MaxCompensation IS NOT NULL")) {
                values.put((Integer) row.get("EquipmentID"), (BigDecimal) row.get("MaxCompensation"));
            }
            return values;
        }
    }

    public List<Map<String, Object>> defaults(int type) throws SQLException {
        return defaultsByType(List.of(type)).getOrDefault(type, List.of());
    }

    public Map<Integer, List<Map<String, Object>>> defaultsByType(Collection<Integer> types) throws SQLException {
        if (types.isEmpty()) return Map.of();
        try (Connection c = getConnection()) {
            if (!installed(c)) return Map.of();
            String ids = String.join(",", java.util.Collections.nCopies(types.size(), "?"));
            Map<Integer, List<Map<String, Object>>> result = new LinkedHashMap<>();
            for (Map<String, Object> row : rows(c, "SELECT t.RoomTypeID,e.EquipmentID,e.Name,b.Name AS Brand,t.Quantity,"
                    + "COALESCE(CONVERT(int,e.PhotoSlot),CONVERT(int,c.PhotoSlot),-1) AS PhotoSlot,"
                    + "CAST(CASE WHEN e.PhotoData IS NULL THEN 0 ELSE 1 END AS bit) AS UploadedPhoto "
                    + "FROM dbo.RoomTypeEquipment t JOIN dbo.Equipment e ON e.EquipmentID=t.EquipmentID "
                    + "JOIN dbo.EquipmentCategory c ON c.EquipmentCategoryID=e.EquipmentCategoryID "
                    + "JOIN dbo.EquipmentBrand b ON b.EquipmentBrandID=e.EquipmentBrandID "
                    + "WHERE t.RoomTypeID IN (" + ids + ") "
                    + "ORDER BY e.Name,e.EquipmentID", types.toArray())) {
                result.computeIfAbsent((Integer) row.get("RoomTypeID"), id -> new ArrayList<>()).add(row);
            }
            return result;
        }
    }

    static void capture(Connection c, int booking, Collection<Integer> details) throws SQLException {
        if (!installed(c)) return;
        if (RoomOperationsDAO.installed(c)) {
            for (int detail : details)
                execute(c,"INSERT dbo.RoomEquipmentInspection(BookingDetailID) SELECT ? WHERE NOT EXISTS "
                        +"(SELECT 1 FROM dbo.RoomEquipmentInspection WHERE BookingDetailID=?)",detail,detail);
            return;
        }
        boolean supplies = RoomSupplyDAO.installed(c);
        for (int detail : details) {
            int inserted = execute(c, "INSERT dbo.RoomEquipmentInspection(BookingDetailID) "
                    + "SELECT d.BookingDetailID FROM dbo.BookingDetail d JOIN dbo.Room r ON r.RoomNumber=d.RoomNumber "
                    + "WHERE d.BookingID=? AND d.BookingDetailID=? AND (?=1 OR EXISTS "
                    + "(SELECT 1 FROM dbo.RoomTypeEquipment t WHERE t.RoomTypeID=r.RoomTypeID))", booking, detail, supplies);
            if (inserted == 1) {
                if (supplies) RoomSupplyDAO.capture(c,detail);
                execute(c, "INSERT dbo.RoomEquipmentInspectionItem(BookingDetailID,EquipmentID,EquipmentName,Quantity) "
                        + "SELECT d.BookingDetailID,e.EquipmentID,e.Name,t.Quantity FROM dbo.BookingDetail d "
                        + "JOIN dbo.Room r ON r.RoomNumber=d.RoomNumber JOIN dbo.RoomTypeEquipment t ON t.RoomTypeID=r.RoomTypeID "
                        + "JOIN dbo.Equipment e ON e.EquipmentID=t.EquipmentID WHERE d.BookingDetailID=?", detail);
            }
        }
    }

    static void requireChecked(Connection c, int booking, Integer detail) throws SQLException {
        if (!installed(c)) return;
        String query = "SELECT COUNT(*) FROM dbo.RoomEquipmentInspection i "
                + "JOIN dbo.BookingDetail d ON d.BookingDetailID=i.BookingDetailID WHERE d.BookingID=? AND i.CheckedAt IS NULL";
        BigDecimal remaining = detail == null ? money(c, query, booking)
                : money(c, query + " AND d.BookingDetailID=?", booking, detail);
        require(remaining.signum() == 0, "Chốt đồ dùng và thiết bị của phòng trước khi trả phòng hoặc hoàn tất hồ sơ.");
    }

    public Collection<Map<String, Object>> inspections(int booking) throws SQLException {
        try (Connection c = getConnection()) {
            if (!installed(c)) return List.of();
            var supplies = RoomSupplyDAO.byRoom(c,booking);
            Map<Integer, Map<String, Object>> rooms = new LinkedHashMap<>();
            Map<Integer, List<Map<String, Object>>> items = new LinkedHashMap<>();
            for (Map<String, Object> row : rows(c, "SELECT d.BookingDetailID,d.RoomNumber,i.CheckedAt,u.DisplayName AS Inspector,"
                    + "s.EquipmentID,s.EquipmentName,s.Quantity,s.Condition,s.AffectedQuantity,s.Note,s.ProposedUnitPrice,s.ChargeID,"
                    + "COALESCE(s.MaxCompensation,e.MaxCompensation) AS MaxCompensation,sc.Status AS ChargeStatus "
                    + "FROM dbo.RoomEquipmentInspection i JOIN dbo.BookingDetail d ON d.BookingDetailID=i.BookingDetailID "
                    + "LEFT JOIN dbo.[User] u ON u.UserID=i.CheckedBy "
                    + "LEFT JOIN dbo.RoomEquipmentInspectionItem s ON s.BookingDetailID=i.BookingDetailID "
                    + "LEFT JOIN dbo.Equipment e ON e.EquipmentID=s.EquipmentID LEFT JOIN dbo.StayCharge sc ON sc.ChargeID=s.ChargeID "
                    + "WHERE d.BookingID=? " + (RoomOperationsDAO.installed(c) ? "AND NOT EXISTS(SELECT 1 FROM dbo.RoomOperationTask t WHERE t.BookingDetailID=d.BookingDetailID AND t.Kind='arrival') " : "")
                    + "ORDER BY d.RoomNumber,s.EquipmentName,s.EquipmentID", booking)) {
                int detail = (Integer) row.get("BookingDetailID");
                if (!rooms.containsKey(detail)) {
                    items.put(detail, new ArrayList<>());
                    Map<String, Object> room = new LinkedHashMap<>();
                    room.put("id", detail);
                    room.put("number", row.get("RoomNumber"));
                    room.put("checked", row.get("CheckedAt") != null);
                    room.put("items", items.get(detail));
                    var inventory = supplies.getOrDefault(detail,List.of());
                    room.put("supplies", inventory);
                    room.put("supplyTotal", inventory.stream().map(s -> (BigDecimal)s.get("Amount"))
                            .reduce(ZERO,BigDecimal::add));
                    room.put("inspector", row.get("Inspector"));
                    room.put("damage", false);
                    room.put("pendingDamage", false);
                    room.put("approvedDamage", false);
                    if (row.get("CheckedAt") != null) {
                        room.put("checkedTime", ((java.sql.Timestamp)row.get("CheckedAt")).toLocalDateTime()
                                .plusHours(7).format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")));
                    }
                    rooms.put(detail, room);
                }
                if (row.get("EquipmentID") != null) items.get(detail).add(row);
                if (row.get("ChargeStatus") != null) rooms.get(detail).put("damage",true);
                if ("pending".equals(row.get("ChargeStatus"))) rooms.get(detail).put("pendingDamage",true);
                if ("posted".equals(row.get("ChargeStatus"))) rooms.get(detail).put("approvedDamage",true);
            }
            return rooms.values();
        }
    }

    public static final class InspectionResult {
        private final String condition;
        private final int quantity;
        private final BigDecimal price;
        private final BigDecimal quotedMaximum;
        private final String note;

        public InspectionResult(String condition, int quantity, BigDecimal price, BigDecimal quotedMaximum, String note) {
            this.condition = condition;
            this.quantity = quantity;
            this.price = price;
            this.quotedMaximum = quotedMaximum;
            this.note = note;
        }
    }

    public void inspect(int booking, int detail, int staff, Map<Integer, InspectionResult> results,
                        Map<Integer,Integer> remaining) throws SQLException {
        transaction(c -> {
            require(installed(c), INSTALL);
            require(!RoomOperationsDAO.installed(c), "Mở báo cáo kiểm tra bàn giao mới.");
            require(money(c, "SELECT COUNT(*) FROM dbo.[User] WITH(HOLDLOCK) WHERE UserID=? "
                    + "AND Role='staff' AND AccountStatus='active'", staff).signum() == 1, "Chỉ lễ tân được kiểm tra thiết bị.");
            BookingRow stay = booking(c, booking, true);
            require("checked_in".equals(stay.status), "Chỉ kiểm tra thiết bị cho phòng đang lưu trú.");
            List<Map<String, Object>> room = rows(c, "SELECT i.CheckedAt FROM dbo.RoomEquipmentInspection i "
                    + "JOIN dbo.BookingDetail d ON d.BookingDetailID=i.BookingDetailID WHERE d.BookingID=? "
                    + "AND d.BookingDetailID=? AND d.StayStartedAt IS NOT NULL AND d.StayEndedAt IS NULL", booking, detail);
            require(!room.isEmpty(), "Không tìm thấy checklist của phòng đang lưu trú.");
            require(room.get(0).get("CheckedAt") == null, "Phòng đã được chốt. Vui lòng xem báo cáo đã lưu.");

            List<Map<String, Object>> items = rows(c, "SELECT s.EquipmentID,s.EquipmentName,s.Quantity,e.MaxCompensation "
                    + "FROM dbo.RoomEquipmentInspectionItem s JOIN dbo.Equipment e WITH(HOLDLOCK) ON e.EquipmentID=s.EquipmentID "
                    + "WHERE s.BookingDetailID=? ORDER BY s.EquipmentID", detail);
            require(items.size() == results.size(), "Vui lòng kiểm tra đầy đủ thiết bị của phòng.");
            for (Map<String, Object> item : items) {
                int equipment = (Integer) item.get("EquipmentID");
                int available = (Integer) item.get("Quantity");
                BigDecimal maximum = (BigDecimal) item.get("MaxCompensation");
                String name = (String) item.get("EquipmentName");
                InspectionResult result = results.get(equipment);
                require(result != null && result.condition != null && List.of("ok", "wear", "partial", "lost").contains(result.condition),
                        "Chọn tình trạng của " + name + ".");
                boolean damage = "partial".equals(result.condition) || "lost".equals(result.condition);
                require(result.note.length() <= 250, "Ghi chú tối đa 250 ký tự.");
                Integer charge = null;
                int affected = 0;
                BigDecimal price = ZERO;
                if (damage) {
                    require(maximum != null && result.quotedMaximum != null && maximum.compareTo(result.quotedMaximum) == 0,
                            "Giá bồi thường đã đổi. Tải lại checklist trước khi gửi.");
                    affected = result.quantity;
                    require(affected >= 1 && affected <= available, "Số lượng hư hại của " + name + " phải từ 1 đến " + available + ".");
                    require(!result.note.isBlank(), "Ghi rõ tình trạng và căn cứ đề xuất của " + name + ".");
                    if ("lost".equals(result.condition)) {
                        price = maximum;
                    } else {
                        price = result.price;
                        require(validPrice(price, maximum) && price.signum() > 0,
                                "Mức đề xuất của " + name + " phải là số nguyên từ 1 ₫ đến mức bồi thường tối đa.");
                    }
                    require(price.multiply(BigDecimal.valueOf(affected)).compareTo(MAX_AMOUNT) <= 0,
                            "Tổng bồi thường của " + name + " không được vượt quá 1.000.000.000 ₫.");
                    List<Map<String, Object>> saved = rows(c, "INSERT dbo.StayCharge(BookingID,BookingDetailID,EquipmentID,"
                            + "Kind,Status,Title,Note,Quantity,UnitPrice,Amount,CreatedBy,RequestKey) OUTPUT inserted.ChargeID "
                            + "VALUES(?,?,?,'damage','pending',?,?,?,?,0,?,?)", booking, detail, equipment, name,
                            result.note, affected, price, staff, UUID.randomUUID().toString());
                    charge = (Integer) saved.get(0).get("ChargeID");
                }
                execute(c, "UPDATE dbo.RoomEquipmentInspectionItem SET Condition=?,AffectedQuantity=?,Note=?,"
                        + "ProposedUnitPrice=?,MaxCompensation=?,ChargeID=? WHERE BookingDetailID=? AND EquipmentID=?",
                        result.condition, affected, result.note, price, maximum, charge, detail, equipment);
            }
            BigDecimal total = RoomSupplyDAO.countRoom(c,booking,detail,staff,stay,remaining);
            execute(c, "UPDATE dbo.RoomEquipmentInspection SET CheckedAt=SYSUTCDATETIME(),CheckedBy=? WHERE BookingDetailID=?",
                    staff, detail);
            event(c, booking, staff, UUID.randomUUID().toString(), "equipment_inspection",
                    "Đã kiểm tra đồ dùng và thiết bị phòng #" + money(c, "SELECT RoomNumber FROM dbo.BookingDetail WHERE BookingDetailID=?", detail),
                    total);
            return null;
        });
    }

    static boolean validPrice(BigDecimal value, BigDecimal cap) {
        return value != null && value.signum() >= 0 && value.stripTrailingZeros().scale() <= 0 && value.compareTo(cap) <= 0;
    }

    static BigDecimal compensationCap(Connection c, int charge) throws SQLException {
        if (!installed(c)) return null;
        List<Map<String, Object>> items = rows(c, "SELECT MaxCompensation FROM dbo.RoomEquipmentInspectionItem WHERE ChargeID=?", charge);
        return items.isEmpty() ? null : (BigDecimal) items.get(0).get("MaxCompensation");
    }

}
