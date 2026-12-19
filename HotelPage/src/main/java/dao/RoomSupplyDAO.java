package dao;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import model.RoomType;

/** Configuration and checkout counts use the total quantity in each room. */
public class RoomSupplyDAO extends OfflineOperationsDAO {
    private static final int MAX_PRICE = 1_000_000;

    private static void requireCatalogPhotos(Connection c) throws SQLException {
        require(money(c, "SELECT CASE WHEN COL_LENGTH('dbo.RoomSupply', 'CatalogPhoto') IS NULL THEN 0 ELSE 1 END")
                .signum() > 0, "Cần chạy room_supplies_checkout.sql trước.");
    }
    static boolean installed(Connection c) throws SQLException {
        return money(c, "SELECT CASE WHEN OBJECT_ID('dbo.RoomSupplyInspectionItem','U') IS NULL THEN 0 ELSE 1 END").signum() > 0;
    }

    private static void verifyAdmin(Connection c, int actor) throws SQLException {
        require(installed(c), "Cần chạy room_supplies_checkout.sql trước.");
        require(money(c, "SELECT COUNT(*) FROM dbo.[User] WITH(HOLDLOCK) WHERE UserID=? AND Role='admin' "
                + "AND AccountStatus='active'", actor).signum() > 0, "Chỉ quản trị viên được cấu hình đồ dùng.");
    }

    static void requireAllocation(Connection c) throws SQLException {
        require(money(c, "SELECT CASE WHEN COL_LENGTH('dbo.RoomSupply','AllocationBasis') IS NULL THEN 0 ELSE 1 END")
                .signum()>0,"Cần chạy room_supply_allocation_v3.sql.");
    }

    private static final String CATALOG_FIELDS = "s.SupplyID,s.ItemName,s.DefaultQty,s.UnitPrice,s.Active,"
                + "s.AdultQty,s.ChildQty,s.InfantQty,s.AllocationBasis,s.CatalogImageKey,CAST(CASE WHEN s.CatalogPhoto IS NULL THEN 0 ELSE 1 END AS bit) AS HasPhoto,"
                + "CONVERT(varchar(16),CONVERT(binary(8),s.Revision),2) AS VersionKey";

    private static List<Map<String,Object>> catalog(Connection c, int type) throws SQLException {
        return rows(c, "SELECT " + CATALOG_FIELDS + ",COALESCE(t.Quantity,0) AS Quantity "
                + "FROM dbo.RoomSupply s WITH(HOLDLOCK) LEFT JOIN dbo.RoomTypeSupply t ON s.SupplyID=t.SupplyID AND t.RoomTypeID=? "
                + "WHERE ?=0 OR (s.Active=1 AND s.AllocationBasis='room_type') ORDER BY s.Active DESC,CASE WHEN s.UnitPrice=0 THEN 0 ELSE 1 END,s.ItemName,s.SupplyID",
                type,type);
    }

    public Map<String,Object> page(int type) throws SQLException {
        try (Connection c = getConnection()) {
            require(installed(c), "Cần chạy room_supplies_checkout.sql trước.");
            requireCatalogPhotos(c);
            requireAllocation(c);
            var types = rows(c, "SELECT RoomTypeID,Name,Beds,IsActive,Picture FROM dbo.RoomType ORDER BY IsActive DESC,Name");
            types.forEach(room -> room.put("DisplayPicture",
                    RoomType.displayPicture((String) room.get("Name"), (String) room.get("Picture"))));
            var room = types.stream().filter(t -> t.get("RoomTypeID").equals(type)).findFirst();
            require(type == 0 || room.isPresent(), "Hạng phòng không tồn tại.");
            return Map.of("rooms", types, "selected", room.orElse(Map.of()), "items", catalog(c,type));
        }
    }

    public byte[] photo(int id) throws SQLException {
        try (Connection c = getConnection();
             var statement = c.prepareStatement("SELECT CatalogPhoto FROM dbo.RoomSupply WHERE SupplyID=?")) {
            statement.setInt(1,id);
            try (var result = statement.executeQuery()) {
                return result.next() ? result.getBytes(1) : null;
            }
        }
    }

    public Map<String,Object> catalogItem(int id) throws SQLException {
        try (Connection c = getConnection()) {
            requireCatalogPhotos(c);
            requireAllocation(c);
            var items = rows(c, "SELECT " + CATALOG_FIELDS + " FROM dbo.RoomSupply s WHERE s.SupplyID=?", id);
            return items.isEmpty() ? null : items.get(0);
        }
    }

    public void saveItem(int actor, int id, String revision, String name, int qty,
                         int price, boolean active, byte[] photo) throws SQLException {
        require(!name.isBlank() && name.length() <= 250, "Nhập tên đồ dùng tối đa 250 ký tự.");
        require(qty >= 1 && qty <= 1000, "Số lượng từ 1 đến 1.000.");
        require(price >= 0 && price <= MAX_PRICE, "Đơn giá không được vượt quá 1.000.000 ₫.");
        transaction(c -> {
            verifyAdmin(c,actor);
            requireCatalogPhotos(c);
            requireAllocation(c);
            if (photo == null) {
                require(id > 0 && money(c, "SELECT COUNT(*) FROM dbo.RoomSupply WITH(UPDLOCK,HOLDLOCK) "
                        + "WHERE SupplyID=? AND (CatalogPhoto IS NOT NULL OR CatalogImageKey IS NOT NULL)", id)
                        .signum() > 0, "Vui lòng chọn ảnh đồ dùng.");
            }
            try {
                if (id == 0) {
                    execute(c, "INSERT dbo.RoomSupply(ItemName,PerBed,DefaultQty,UnitPrice,CatalogPhoto) VALUES(?,0,?,?,?)",
                            name,qty,price,photo);
                } else {
                    require(execute(c, "UPDATE dbo.RoomSupply SET ItemName=?,DefaultQty=?,UnitPrice=?,Active=?,"
                            + "CatalogPhoto=COALESCE(CAST(? AS varbinary(max)),CatalogPhoto) "
                            + "WHERE SupplyID=? AND CONVERT(varchar(16),CONVERT(binary(8),Revision),2)=?",
                            name,qty,price,active,photo,id,revision) == 1, "Đồ dùng đã thay đổi. Tải lại trước khi sửa.");
                }
            } catch (SQLException e) {
                if (e.getErrorCode() == 2601 || e.getErrorCode() == 2627)
                    throw new IllegalArgumentException("Tên đồ dùng đã tồn tại.",e);
                throw e;
            }
            return null;
        });
    }

    public static final class Allocation {
        private final String basis;
        private final int adults, children, infants;
        private final String revision;

        public Allocation(String basis, int adults, int children, int infants, String revision) {
            this.basis=basis;
            this.adults=adults;
            this.children=children;
            this.infants=infants;
            this.revision=revision;
        }
    }

    public void saveAgeSetup(int actor, Map<Integer,Allocation> allocations) throws SQLException {
        transaction(c -> {
            verifyAdmin(c,actor);
            requireAllocation(c);
            var current=rows(c,"SELECT SupplyID,AllocationBasis,AdultQty,ChildQty,InfantQty,"
                    +"CONVERT(varchar(16),CONVERT(binary(8),Revision),2) AS VersionKey "
                    +"FROM dbo.RoomSupply WITH(UPDLOCK,HOLDLOCK) WHERE Active=1 ORDER BY SupplyID");
            String stale="Danh mục vừa thay đổi. Tải lại trước khi lưu.";
            require(current.size()==allocations.size(),stale);
            for(var row:current){
                int id=(int)row.get("SupplyID");
                Allocation next=allocations.get(id);
                require(next!=null && row.get("VersionKey").equals(next.revision),stale);
                require(List.of("age","room_type").contains(next.basis),"Chọn cách cấp đồ dùng.");
                boolean age="age".equals(next.basis);
                int adults=age?next.adults:0, children=age?next.children:0, infants=age?next.infants:0;
                for(int qty:new int[]{adults,children,infants}) require(qty>=0&&qty<=1000,"Định mức từ 0 đến 1.000.");
                boolean changed=!next.basis.equals(row.get("AllocationBasis"));
                if(changed) execute(c,"DELETE FROM dbo.RoomTypeSupply WHERE SupplyID=?",id);
                if(changed || !row.get("AdultQty").equals(adults) || !row.get("ChildQty").equals(children) || !row.get("InfantQty").equals(infants))
                    execute(c,"UPDATE dbo.RoomSupply SET AllocationBasis=?,AdultQty=?,ChildQty=?,InfantQty=? WHERE SupplyID=?",next.basis,adults,children,infants,id);
            }
            return null;
        });
    }

    public void saveSetup(int actor, int type, int beds, Map<Integer,Integer> quantities,
                          Map<Integer,String> original) throws SQLException {
        transaction(c -> {
            verifyAdmin(c,actor);
            requireAllocation(c);
            BookingDAO.lockRoomType(c,type);
            String stale = "Danh mục hoặc hạng phòng vừa thay đổi. Tải lại trước khi lưu.";
            require(money(c,"SELECT COUNT(*) FROM dbo.RoomType WITH(HOLDLOCK) WHERE RoomTypeID=? AND Beds=?",type,beds)
                    .signum() == 1, stale);
            var current = catalog(c,type);
            require(current.size() == quantities.size(),stale);
            for (var row : current) {
                int id = (int) row.get("SupplyID");
                require((row.get("VersionKey") + "-" + row.get("Quantity")).equals(original.get(id)),stale);
                int qty = quantities.getOrDefault(id,-1);
                require(qty >= 0 && qty <= 1000, "Nhập số lượng từ 0 đến 1.000 cho từng đồ dùng.");
                if (row.get("Quantity").equals(qty)) continue;
                execute(c,"DELETE FROM dbo.RoomTypeSupply WHERE RoomTypeID=? AND SupplyID=?",type,id);
                if (qty > 0) execute(c,"INSERT dbo.RoomTypeSupply(RoomTypeID,SupplyID,Quantity) VALUES(?,?,?)",type,id,qty);
            }
            return null;
        });
    }

    static void capture(Connection c, int detail) throws SQLException {
        execute(c,"INSERT dbo.RoomSupplyInspectionItem(BookingDetailID,SupplyID,ItemName,PerBed,UnitPrice,Quantity) "
                + "SELECT d.BookingDetailID,s.SupplyID,s.ItemName,s.PerBed,s.UnitPrice,t.Quantity "
                + "FROM dbo.BookingDetail d JOIN dbo.Room r ON r.RoomNumber=d.RoomNumber "
                + "JOIN dbo.RoomTypeSupply t WITH(HOLDLOCK) ON t.RoomTypeID=r.RoomTypeID "
                + "JOIN dbo.RoomSupply s WITH(HOLDLOCK) ON s.SupplyID=t.SupplyID "
                + "WHERE d.BookingDetailID=? AND s.Active=1",detail);
    }

    static Map<Integer,List<Map<String,Object>>> byRoom(Connection c, int booking) throws SQLException {
        Map<Integer,List<Map<String,Object>>> result = new HashMap<>();
        if (!installed(c)) return result;
        for (var item : rows(c,"SELECT s.*,COALESCE((s.Quantity-s.RemainingQty)*s.UnitPrice,0) AS Amount "
                + "FROM dbo.RoomSupplyInspectionItem s JOIN dbo.BookingDetail d ON d.BookingDetailID=s.BookingDetailID "
                + "WHERE d.BookingID=? ORDER BY CASE WHEN s.UnitPrice=0 THEN 0 ELSE 1 END,s.ItemName",booking)) {
            result.computeIfAbsent((Integer)item.get("BookingDetailID"), k -> new ArrayList<>()).add(item);
        }
        return result;
    }

    // Called once under the booking lock, in the same transaction as equipment and CheckedAt.
    static BigDecimal countRoom(Connection c, int booking, int detail, int staff, BookingRow stay,
                                Map<Integer,Integer> remaining) throws SQLException {
        if (!installed(c)) {
            require(remaining.isEmpty(),"Thiếu dữ liệu đồ dùng.");
            return BigDecimal.ZERO;
        }
        var items = rows(c,"SELECT SupplyID,Quantity,UnitPrice,ItemName FROM dbo.RoomSupplyInspectionItem "
                + "WHERE BookingDetailID=? ORDER BY SupplyID",detail);
        require(remaining.size() == items.size(), "Vui lòng kiểm đếm đầy đủ đồ dùng trong phòng.");
        BigDecimal total = BigDecimal.ZERO;
        for (var item : items) {
            int id = (int)item.get("SupplyID");
            int given = (int)item.get("Quantity");
            int left = remaining.getOrDefault(id,-1);
            BigDecimal price = (BigDecimal)item.get("UnitPrice");
            String name = (String)item.get("ItemName");
            require(left >= 0 && left <= given, name + " phải còn từ 0 đến " + given + ".");
            Integer charge = null;
            if (left < given && price.signum() > 0) {
                charge = StayChargeDAO.postSupply(c,booking,stay,detail,staff,name,given-left,price);
                total = total.add(price.multiply(BigDecimal.valueOf(given-left)));
            }
            require(execute(c,"UPDATE dbo.RoomSupplyInspectionItem SET RemainingQty=?,ChargeID=? "
                    + "WHERE BookingDetailID=? AND SupplyID=? AND RemainingQty IS NULL",left,charge,detail,id) == 1,
                    "Đồ dùng đã được chốt. Tải lại để xem báo cáo.");
        }
        return total;
    }
}
