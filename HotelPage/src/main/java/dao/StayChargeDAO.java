package dao;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import util.ReportPeriod;

/** Charges added by reception during a stay and the associated accounting. */
public class StayChargeDAO extends OfflineOperationsDAO {
    private static final BigDecimal ZERO = BigDecimal.ZERO;
    private static final BigDecimal MAX = new BigDecimal("1000000000");
    private static final String IN_HOUSE = "checked_in";
    private static final String HOTEL_TIME = "CONVERT(varchar(10),DATEADD(MINUTE,420,%s),103)"
            + "+' '+CONVERT(varchar(5),DATEADD(MINUTE,420,%s),108)";

    static boolean installed(Connection c) throws SQLException {
        return money(c, "SELECT CASE WHEN OBJECT_ID(N'dbo.StayCharge',N'U') IS NULL THEN 0 ELSE 1 END").signum() == 1;
    }

    // Keep service accounting compatible with existing databases and distinguish supply lines by FK.
    private static String displayKind(Connection c) throws SQLException {
        return RoomSupplyDAO.installed(c)
                ? "CASE WHEN (EXISTS(SELECT 1 FROM dbo.RoomSupplyInspectionItem si WHERE si.ChargeID=s.ChargeID) "
                  + (RoomOperationsDAO.installed(c) ? " OR EXISTS(SELECT 1 FROM dbo.RoomOperationSupplyLine si WHERE si.ChargeID=s.ChargeID)" : "") + ") "
                  + "THEN 'supply' ELSE s.Kind END AS Kind"
                : "s.Kind";
    }

    public Map<String,Object> checkoutBreakdown(int id,BigDecimal total,BigDecimal received) throws SQLException {
        try(Connection c=getConnection()) {
            var groups=new LinkedHashMap<String,BigDecimal>();
            groups.put("guest",ZERO); groups.put("extension",ZERO); groups.put("late",ZERO);
            groups.put("supply",ZERO); groups.put("damage",ZERO); groups.put("adjustment",ZERO); groups.put("other",ZERO);
            List<Map<String,Object>> lines=new java.util.ArrayList<>();
            if(installed(c)) lines.addAll(rows(c,"SELECT s.Title,"+displayKind(c)+",s.Amount,s.Quantity,s.UnitPrice,d.RoomNumber,"
                    +localTime("s.CreatedAt")+" AS RecordedAt,"
                    +(RoomOperationsDAO.installed(c)?"COALESCE((SELECT TOP 1 TaskID FROM dbo.RoomOperationSupplyLine WHERE ChargeID=s.ChargeID),"
                    +"(SELECT TOP 1 TaskID FROM dbo.RoomOperationEquipmentLine WHERE ChargeID=s.ChargeID))":"CAST(NULL AS int)")+" AS ReportTaskID "
                    +"FROM dbo.StayCharge s LEFT JOIN dbo.BookingDetail d ON d.BookingDetailID=s.BookingDetailID "
                    +"WHERE s.BookingID=? AND s.Status='posted' ORDER BY s.CreatedAt,s.ChargeID",id));
            lines.addAll(rows(c,"SELECT o.Description AS Title,'service' AS Kind,o.Amount,1 AS Quantity,o.Amount AS UnitPrice,"
                    +localTime("o.CreatedAt")+" AS RecordedAt FROM dbo.OfflineCharge o WHERE o.BookingID=? "
                    +"AND NOT EXISTS(SELECT 1 FROM dbo.StayCharge s WHERE s.RequestKey=o.RequestKey)",id));
            lines.addAll(rows(c,"SELECT o.Note AS Title,'extension' AS Kind,o.Amount,1 AS Quantity,o.Amount AS UnitPrice,"
                    +localTime("o.CreatedAt")+" AS RecordedAt FROM dbo.OfflineBookingEvent o WHERE o.BookingID=? AND o.Action='stay_extension' "
                    +"AND NOT EXISTS(SELECT 1 FROM dbo.StayCharge s WHERE s.RequestKey=o.RequestKey OR s.ExtensionGroupID=o.RequestKey)",id));
            BigDecimal extra=ZERO;
            for(var line:lines) {
                String kind=(String)line.get("Kind"), title=java.util.Objects.toString(line.get("Title"),"");
                String group="other";
                if("extra_guest".equals(kind)) group="guest";
                else if(groups.containsKey(kind)) group=kind;
                else if("service".equals(kind)&&(title.startsWith("Trả muộn")||title.startsWith("Phụ phí trả phòng muộn"))) group="late";
                BigDecimal amount=(BigDecimal)line.get("Amount");
                groups.put(group,groups.get(group).add(amount));
                line.put("Group",group);
                extra=extra.add(amount);
            }
            BigDecimal discount=money(c,"SELECT COALESCE(SUM(DiscountAmount),0) FROM dbo.Payment WHERE BookingID=? AND PaymentStatus='paid'",id);
            return Map.of("base",total.subtract(extra).add(discount),"discount",discount,"groups",groups,"lines",lines,
                    "total",total,"received",received,"balance",total.subtract(received));
        }
    }

    public Map<String, Object> view(int id) throws SQLException {
        try (Connection c = getConnection()) {
            if (!installed(c)) return Map.of("unavailable", true);
            List<Map<String, Object>> bookings = rows(c, "SELECT Status,TotalPrice,ExtensionReview,FolioOwner,FolioDue,FolioReason,CreatedByUserID AS Offline,"
                    + "COALESCE((SELECT SUM(p.Amount-p.RefundedAmount) FROM Payment p "
                    + "WHERE p.BookingID=b.BookingID AND p.PaymentStatus='paid'),0) AS Paid "
                    + "FROM Booking b WHERE BookingID=? AND (OnlineDepositPolicy=1 OR CreatedByUserID IS NOT NULL)", id);
            require(!bookings.isEmpty(), "Không tìm thấy hồ sơ lưu trú.");
            Map<String, Object> view = bookings.get(0);
            BigDecimal total = (BigDecimal) view.get("TotalPrice");
            BigDecimal received = (BigDecimal) view.get("Paid");
            view.put("inHouse", IN_HOUSE.equals(view.get("Status")));
            view.put("remaining", total.subtract(received).max(ZERO));
            BigDecimal authorized = refundable(c,id,received,total);
            view.put("refund",authorized);
            BigDecimal awaiting = ZERO;
            view.put("canRefundToWallet", walletCustomer(c, id) != null);
            view.put("canCollectAfterDeparture", departed((String) view.get("Status"))
                    && total.compareTo(received) > 0 && (view.get("FolioOwner") != null || postStayCharges(c, id).compareTo(total.subtract(received)) >= 0));
            view.put("missed",rows(c,"SELECT BookingDetailID,BookedRoomTypeName,PricePerNight*DATEDIFF(day,CheckInDate,CheckOutDate) AS Gross,MissedReduction FROM BookingDetail WHERE BookingID=? AND MissedAt IS NOT NULL",id));
            view.put("waiting",rows(c,"SELECT BookingDetailID,BookedRoomTypeName,DATEADD(MINUTE,420,ArrivalUntil) UntilLocal FROM BookingDetail WHERE BookingID=? AND StayStartedAt IS NULL AND MissedAt IS NULL",id));
            view.put("rooms", rows(c, "SELECT BookingDetailID,RoomNumber,CheckOutDate FROM BookingDetail"
                    + " WHERE BookingID=? AND RoomNumber IS NOT NULL AND IsProvisionalRoom=0 ORDER BY RoomNumber", id));
            boolean inspections = RoomEquipmentDAO.installed(c);
            boolean cancelReview = StayExtensionDAO.reviewInstalled(c);
            view.put("cancelReview",cancelReview);
            view.put("items", rows(c, "SELECT s.ChargeID,s.Title," + displayKind(c) + ",s.Status,s.ExtensionFrom,s.ExtensionTo,d.CheckOutDate,d.StayEndedAt,d.HandedBackAt,s.Note,s.ReviewNote,s.Quantity,s.UnitPrice,"
                    + (cancelReview ? "s.CancelState,s.CancelReason,s.ExtensionRequestType,s.ExtensionRequestAmount,s.CancelRequestKey," : "")
                    + (inspections ? "i.MaxCompensation AS EquipmentDamageCap," : "CAST(NULL AS decimal(12,0)) AS EquipmentDamageCap,")
                    + "s.Amount,s.StockReleased,s.DisputedAt,s.GuestResponse,s.OriginalChargeID,d.RoomNumber,u.DisplayName AS RecordedBy,"
                    + "reviewer.DisplayName AS ReviewedBy," + localTime("s.ReviewedAt") + " AS ReviewedAt,"
                    + localTime("s.CreatedAt") + " AS RecordedAt,"
                    + "s.Amount+COALESCE((SELECT SUM(a.Amount) FROM StayCharge a WHERE a.OriginalChargeID=s.ChargeID),0) AS Balance,"
                    + "CONVERT(varchar(10),s.RentalStart,103) AS RentalFrom,CONVERT(varchar(10),s.RentalEnd,103) AS RentalTo "
                    + "FROM StayCharge s LEFT JOIN BookingDetail d ON d.BookingDetailID=s.BookingDetailID"
                    + " JOIN [User] u ON u.UserID=s.CreatedBy LEFT JOIN [User] reviewer ON reviewer.UserID=s.ReviewedBy"
                    + (inspections ? " LEFT JOIN RoomEquipmentInspectionItem i ON i.ChargeID=s.ChargeID" : "")
                    + " WHERE s.BookingID=? ORDER BY s.ChargeID DESC", id));
            view.put("refunds", rows(c, "SELECT Amount,Method,Reference," + localTime("CreatedAt")
                    + " AS RecordedAt FROM StayChargeRefund WHERE BookingID=? ORDER BY RefundID DESC", id));
            LocalDateTime now = LocalDateTime.now(ReportPeriod.HOTEL_ZONE);
            for (Object entry : (List<?>)view.get("items")) {
                @SuppressWarnings("unchecked")
                Map<String,Object> item = (Map<String,Object>)entry;
                if (!"extension".equals(item.get("Kind"))) continue;
                boolean started = startedExtension(item,now);
                item.put("started",started);
                if ("refund".equals(item.get("ExtensionRequestType")) && !"approved".equals(item.get("CancelState"))) {
                    awaiting=awaiting.add((BigDecimal)item.get("ExtensionRequestAmount"));
                }
                BigDecimal price=((BigDecimal)item.get("Amount")).add(StayExtensionDAO.guestCost(c,item.get("ChargeID")));
                item.put("afterCancel",total.subtract(price));
                item.put("refundOnCancel",StayExtensionDAO.cancellationCredit(total,received,price));
                item.put("originalDate",LocalDate.parse(item.get("ExtensionFrom").toString()).format(LateCheckoutSchedule.DATE));
                item.put("canCancel",!started && item.get("ExtensionTo").equals(item.get("CheckOutDate"))
                        && item.get("StayEndedAt")==null && item.get("HandedBackAt")==null);
            }
            view.put("awaitingRefund",StayExtensionDAO.availableCredit(total,received,authorized,awaiting));
            view.put("otherCharges", rows(c, "SELECT c.Description AS Title,c.Amount FROM OfflineCharge c WHERE c.BookingID=?"
                    + " AND NOT EXISTS (SELECT 1 FROM StayCharge s WHERE s.RequestKey=c.RequestKey)"
                    + " UNION ALL SELECT Note,Amount FROM OfflineBookingEvent WHERE BookingID=? AND Action='stay_extension'", id, id));
            return view;
        }
    }

    public Map<String, Object> customerStatement(int bookingId, int customerId) throws SQLException {
        try (Connection c = getConnection()) {
            if (!installed(c)) return Map.of();
            List<Map<String, Object>> charges = rows(c, "SELECT s.ChargeID,s.OriginalChargeID,s.Title," + displayKind(c) + ",s.Amount,d.RoomNumber"
                    + " FROM StayCharge s JOIN Booking b ON b.BookingID=s.BookingID"
                    + " LEFT JOIN BookingDetail d ON d.BookingDetailID=s.BookingDetailID"
                    + " WHERE b.BookingID=? AND b.CustomerID=? AND s.Status='posted' ORDER BY s.ChargeID",
                    bookingId, customerId);
            List<Map<String, Object>> refunds = rows(c, "SELECT r.Method,SUM(r.Amount) AS Amount"
                    + " FROM StayChargeRefund r JOIN Booking b ON b.BookingID=r.BookingID"
                    + " WHERE b.BookingID=? AND b.CustomerID=? GROUP BY r.Method ORDER BY r.Method",
                    bookingId, customerId);
            BigDecimal chargeTotal = charges.stream().map(row -> (BigDecimal) row.get("Amount"))
                    .reduce(ZERO, BigDecimal::add);
            return Map.of("charges", charges, "netCharges", netCharges(charges),
                    "chargeTotal", chargeTotal, "refunds", refunds);
        }
    }

    // Preserve the original item and room, even when a rental and a damage charge share a title.
    static List<Map<String, Object>> netCharges(List<Map<String, Object>> charges) {
        Map<Object, Map<String, Object>> items = new LinkedHashMap<>();
        for (Map<String, Object> row : charges) {
            Object original = row.get("OriginalChargeID");
            Map<String, Object> item = items.get(original);
            if (item == null) {
                // Rows are ordered by ChargeID, so the original precedes its adjustments.
                items.put(row.get("ChargeID"), new LinkedHashMap<>(row));
            } else {
                BigDecimal previous = (BigDecimal) item.get("Amount");
                item.put("Amount", previous.add((BigDecimal) row.get("Amount")));
            }
        }
        items.values().removeIf(item -> ((BigDecimal) item.get("Amount")).signum() == 0);
        return List.copyOf(items.values());
    }

    /** Completed handover reports, classified by recorded compensation across the room's stay. */
    public Map<String, Object> reportQueue(String status) throws SQLException {
        try (Connection c = getConnection()) {
            if (!installed(c)) return Map.of("unavailable", true);
            return Map.of("entries", handoverReports(c, null, status));
        }
    }

    public List<Map<String,Object>> handoverReports(int booking) throws SQLException {
        try (Connection c = getConnection()) {
            if (!installed(c)) return List.of();
            return handoverReports(c, booking, "all");
        }
    }

    private static List<Map<String,Object>> handoverReports(Connection c, Integer booking, String status) throws SQLException {
        if (!RoomEquipmentDAO.installed(c)) return List.of();
        boolean supplies=RoomSupplyDAO.installed(c);
        boolean operations=RoomOperationsDAO.installed(c);
        String supplyCharge=supplies ? " OR EXISTS (SELECT 1 FROM dbo.RoomSupplyInspectionItem si WHERE si.ChargeID=s.ChargeID)" : "";
        if(operations) supplyCharge += " OR EXISTS (SELECT 1 FROM dbo.RoomOperationSupplyLine si WHERE si.ChargeID=s.ChargeID)";
        String oldCount=supplies ? "(SELECT COUNT(*) FROM dbo.RoomSupplyInspectionItem si WHERE si.BookingDetailID=i.BookingDetailID)" : "0";
        String count=operations ? "CASE WHEN t.TaskID IS NOT NULL THEN (SELECT COUNT(*) FROM dbo.RoomOperationSupplyLine l WHERE l.TaskID=t.TaskID) ELSE "+oldCount+" END" : oldCount;
        String task=operations ? "t.TaskID" : "CAST(NULL AS int)";
        String taskJoin=operations ? " OUTER APPLY (SELECT TOP 1 TaskID FROM dbo.RoomOperationTask t WHERE t.BookingDetailID=d.BookingDetailID "
                +"AND t.Kind='checkout' AND t.CheckedAt IS NOT NULL ORDER BY t.TaskID DESC) t" : "";
        String query="WITH reports AS (SELECT d.BookingID,i.BookingDetailID,d.RoomNumber,u.DisplayName,i.CheckedAt,"
                +task+" AS CheckoutTaskID,"+count+" AS SupplyCount,"
                +"CASE WHEN EXISTS (SELECT 1 FROM dbo.StayCharge s WHERE s.BookingDetailID=d.BookingDetailID "
                +"AND s.BookingID=d.BookingID AND s.Status='posted' AND s.Amount>0 AND (s.Kind='damage'"+supplyCharge+")) "
                +"THEN 'with_compensation' ELSE 'without_compensation' END AS ReportStatus "
                +"FROM dbo.RoomEquipmentInspection i JOIN dbo.BookingDetail d ON d.BookingDetailID=i.BookingDetailID "
                +"LEFT JOIN dbo.[User] u ON u.UserID=i.CheckedBy"+taskJoin
                +" WHERE i.CheckedAt IS NOT NULL"+(booking==null?"":" AND d.BookingID=?")+") "
                +"SELECT "+(booking==null?"TOP 50 ":"")+"*,"+localTime("CheckedAt")+" AS CheckedTime FROM reports "
                +"WHERE ?='all' OR ReportStatus=? ORDER BY CheckedAt DESC,BookingID DESC,BookingDetailID DESC";
        return booking==null ? rows(c,query,status,status) : rows(c,query,booking,status,status);
    }

    /** Existing financial exceptions, including legacy pending compensation, are handled separately. */
    public List<Map<String,Object>> financeQueue() throws SQLException {
        try (Connection c = getConnection()) {
            if (!installed(c)) return List.of();
            String overdueBalance=RoomDepartureDAO.followUpInstalled(c)
                    ? " OR (b.Status='checked_in' AND b.TotalPrice>(SELECT COALESCE(SUM(p.Amount-COALESCE(p.RefundedAmount,0)),0) FROM dbo.Payment p WHERE p.BookingID=b.BookingID AND p.PaymentStatus='paid') "
                    +"AND EXISTS(SELECT 1 FROM dbo.BookingDetail d WHERE d.BookingID=b.BookingID AND d.HandedBackAt IS NOT NULL AND d.StayEndedAt IS NULL "
                    +"AND EXISTS(SELECT 1 FROM dbo.RoomDepartureLog h WHERE h.BookingDetailID=d.BookingDetailID AND h.DueDate=d.CheckOutDate AND h.Finding IN ('vacant_verified','waived'))) "
                    +"AND NOT EXISTS(SELECT 1 FROM dbo.BookingDetail d WHERE d.BookingID=b.BookingID AND d.StayEndedAt IS NULL AND d.MissedAt IS NULL AND d.HandedBackAt IS NULL))"
                    : "";
            return rows(c,"SELECT b.BookingID,b.Status,b.FolioReason,b.FolioDue,u.DisplayName AS OwnerName,"
                    +"p.PendingCount FROM dbo.Booking b LEFT JOIN dbo.[User] u ON u.UserID=b.FolioOwner "
                    +"CROSS APPLY (SELECT COUNT(*) AS PendingCount FROM dbo.StayCharge s WHERE s.BookingID=b.BookingID "
                    +"AND s.Kind='damage' AND s.Status='pending') p "
                    +"WHERE (b.OnlineDepositPolicy=1 OR b.CreatedByUserID IS NOT NULL) "
                    +"AND (p.PendingCount>0 OR b.FolioReason IS NOT NULL OR b.Status='checked_out'"+overdueBalance+") "
                    +"ORDER BY CASE WHEN p.PendingCount>0 THEN 0 ELSE 1 END, b.FolioDue,b.BookingID DESC");
        }
    }

    public void service(int id, int staff, String key, Integer detailId, String title, int quantity, BigDecimal price)
            throws SQLException {
        String label = title(title);
        BigDecimal amount = amount(quantity, price);
        write(id, staff, key, "stay_service", "staff", null, (c, b, token) -> {
            requireInHouse(b);
            if (detailId != null) activeRoom(c, id, detailId);
            post(c, id, b, amount, () -> add(c, id, detailId, null, null, "service", "posted",
                    label, null, quantity, price, amount, null, null, staff, token, ZERO, offset(c, id, b, amount)));
            return new Entry(label, amount);
        });
    }

    static int postSupply(Connection c, int booking, BookingRow stay, int detail, int staff,
                          String name, int quantity, BigDecimal price) throws SQLException {
        String token = UUID.randomUUID().toString();
        BigDecimal amount = price.multiply(BigDecimal.valueOf(quantity));
        post(c, booking, stay, amount, () -> add(c,booking,detail,null,null,"service","posted",
                name,"Bồi thường đồ dùng phòng",quantity,price,amount,null,null,staff,token,ZERO,
                offset(c,booking,stay,amount)));
        // Subsequent lines in this same checkout must see the updated total and available credit.
        stay.total = stay.total.add(amount);
        return money(c,"SELECT ChargeID FROM dbo.StayCharge WHERE RequestKey=?",token).intValueExact();
    }

    static void recoverSupply(Connection c,BookingRow stay,int booking,int detail,int original,int staff,
                              BigDecimal reduction,String note,String token) throws SQLException {
        requireSettledPayments(c,booking);
        BigDecimal balance=money(c,"SELECT s.Amount+COALESCE((SELECT SUM(a.Amount) FROM dbo.StayCharge a WHERE a.OriginalChargeID=s.ChargeID),0) "
                +"FROM dbo.StayCharge s WHERE s.BookingID=? AND s.ChargeID=? AND s.Status='posted'",booking,original);
        require(reduction.signum()>0&&reduction.compareTo(balance)<=0,"Khoản bồi thường đã được điều chỉnh.");
        BigDecimal received=paid(c,booking),next=stay.total.subtract(reduction);
        BigDecimal credit=received.subtract(next).max(ZERO).subtract(received.subtract(stay.total).max(ZERO));
        add(c,booking,detail,null,original,"adjustment","posted","Tìm lại đồ dùng",note,1,reduction,reduction.negate(),null,null,staff,token,credit,ZERO);
        execute(c,"UPDATE dbo.Booking SET TotalPrice=? WHERE BookingID=?",next,booking);
        stay.total=next;
    }

    static int postEquipment(Connection c,int booking,BookingRow stay,int detail,int equipment,int staff,
                             String name,String note,int quantity,BigDecimal price) throws SQLException {
        String token=UUID.randomUUID().toString();
        BigDecimal amount=price.multiply(BigDecimal.valueOf(quantity));
        post(c,booking,stay,amount,()->add(c,booking,detail,equipment,null,"damage","posted",
                name,note,quantity,price,amount,null,null,staff,token,ZERO,offset(c,booking,stay,amount)));
        stay.total=stay.total.add(amount);
        return money(c,"SELECT ChargeID FROM dbo.StayCharge WHERE RequestKey=?",token).intValueExact();
    }

    public void resolveExtension(int id,int admin,String key,String reason) throws SQLException {
        String basis = note(reason);
        write(id,admin,key,"extension_resolved","admin",null,(c,b,token) -> {
            require(execute(c,"UPDATE Booking SET ExtensionReview=0,StayExtensionKey=NULL,StayExtensionFrom=NULL,StayExtensionTo=NULL,StayExtensionAmount=NULL,StayExtensionExpiresAt=NULL,FolioOwner=COALESCE(FolioOwner,?),FolioDue=COALESCE(FolioDue,?),FolioReason=CASE WHEN FolioReason=N'Đối soát tiền gia hạn quá hạn' THEN N'Đã xác minh tiền gia hạn' ELSE FolioReason END WHERE BookingID=? AND ExtensionReview=1 AND StayExtensionExpiresAt<=SYSUTCDATETIME()",
                    admin,ReportPeriod.today(),id)==1,"Không có khoản gia hạn đang chờ.");
            return new Entry(basis,ZERO);
        });
    }

    public void reconcileMissed(int id, int admin, String key, int detail, BigDecimal reduction, String reason) throws SQLException {
        String basis = note(reason);
        require(basis.length()<=300 && moneyValue(reduction) && reduction.signum()>=0, "Kiểm tra lý do và số tiền giảm.");
        write(id,admin,key,"missed_review","admin",null,(c,b,token) -> {
            require(IN_HOUSE.equals(b.status) || "checked_out".equals(b.status), "Chỉ chốt sau khi đoàn nhận phòng hoặc đã trả phòng.");
            requireSettledPayments(c,id);
            BigDecimal next = b.total.subtract(reduction);
            require(next.signum()>=0, "Số tiền giảm vượt tổng đơn.");
            BigDecimal received = paid(c,id);
            BigDecimal credit = received.subtract(next).max(ZERO).subtract(received.subtract(b.total).max(ZERO));
            require(execute(c,"UPDATE BookingDetail SET MissedReduction=?,MissedCredit=? WHERE BookingID=? AND BookingDetailID=? AND MissedAt IS NOT NULL AND MissedReduction IS NULL "
                    + "AND PricePerNight*DATEDIFF(day,CheckInDate,CheckOutDate)>=?",reduction,credit,id,detail,reduction)==1,
                    "Phòng đã đối soát hoặc số tiền vượt giá trị kỳ ở.");
            execute(c,"UPDATE Booking SET TotalPrice=?,FolioOwner=COALESCE(FolioOwner,?),FolioDue=COALESCE(FolioDue,?) WHERE BookingID=?",next,admin,ReportPeriod.today(),id);
            return new Entry("Phòng vắng #" + detail + " · " + basis,reduction.negate());
        });
    }

    public void extendArrival(int id, int admin, String key, int detail, LocalDateTime until, String reason) throws SQLException {
        String basis = note(reason);
        require(basis.length()<=250, "Lý do tối đa 250 ký tự.");
        write(id,admin,key,"arrival_hold","admin",null,(c,b,token) -> {
            require("confirmed".equals(b.status) || IN_HOUSE.equals(b.status), "Đơn không còn chờ nhận.");
            LocalDateTime now = LocalDateTime.now(ReportPeriod.HOTEL_ZONE);
            List<Map<String,Object>> line = rows(c,"SELECT CheckInDate,CheckOutDate FROM BookingDetail WHERE BookingID=? AND BookingDetailID=? AND StayStartedAt IS NULL AND MissedAt IS NULL",id,detail);
            require(!line.isEmpty(), "Phòng không còn chờ nhận.");
            LocalDateTime deadline = LocalDate.parse(line.get(0).get("CheckInDate").toString()).plusDays(1).atTime(12,0);
            LocalDateTime end = LocalDate.parse(line.get(0).get("CheckOutDate").toString()).atTime(util.HotelStayHours.CHECK_OUT);
            require(until.isAfter(deadline) && until.isAfter(now) && !until.isAfter(end), "Hạn giữ phải sau trưa hôm sau và trong kỳ ở.");
            LocalDateTime utc = until.atZone(ReportPeriod.HOTEL_ZONE).withZoneSameInstant(java.time.ZoneOffset.UTC).toLocalDateTime();
            require(execute(c,"UPDATE BookingDetail SET ArrivalUntil=? WHERE BookingID=? AND BookingDetailID=? AND (ArrivalUntil>SYSUTCDATETIME() OR ?=1)",utc,id,detail,now.isBefore(deadline)?1:0)==1,"Đã hết hạn giữ.");
            return new Entry("Giữ dòng #" + detail + " đến " + until + " · " + basis,ZERO);
        });
    }

    public void manageFolio(int id, int admin, String key, String reason, LocalDate due) throws SQLException {
        String basis = note(reason);
        require(basis.length()<=300 && due != null && !due.isBefore(ReportPeriod.today()), "Kiểm tra lý do và hạn xử lý.");
        write(id,admin,key,"folio_open","admin",null,(c,b,token) -> {
            require(IN_HOUSE.equals(b.status) || departed(b.status), "Hồ sơ chưa nhận phòng.");
            execute(c,"UPDATE Booking SET FolioOwner=?,FolioDue=?,FolioReason=?,Status=CASE WHEN Status='completed' THEN 'checked_out' ELSE Status END WHERE BookingID=?",
                    admin,due,basis,id);
            return new Entry("Theo dõi đến " + due + " · " + basis, ZERO);
        });
    }

    public void dispute(int id, int staff, String key, int charge, String response) throws SQLException {
        String basis = note(response);
        require(basis.length()<=250, "Phản hồi tối đa 250 ký tự.");
        write(id,staff,key,"damage_dispute","staff",null,(c,b,token) -> {
            require(execute(c,"UPDATE StayCharge SET DisputedAt=SYSUTCDATETIME(),GuestResponse=? WHERE ChargeID=? AND BookingID=? AND Kind='damage' AND Status='pending' AND DisputedAt IS NULL",
                    basis,charge,id)==1,"Khoản đang tranh chấp hoặc đã xử lý.");
            return new Entry("Tranh chấp #" + charge + " · " + basis,ZERO);
        });
    }

    public void review(int id, int reviewer, String key, int chargeId, boolean approve, BigDecimal value,
            String reason, boolean notified) throws SQLException {
        String basis = note(reason);
        require(!approve || notified, "Xác nhận đã thông báo căn cứ và số tiền cho khách.");
        write(id, reviewer, key, "stay_damage_review", "admin", null, (c, b, token) -> {
            require(damageEligible(b.status), "Hồ sơ không còn đủ điều kiện xử lý.");
            List<Map<String, Object>> incident = rows(c, "SELECT Quantity FROM StayCharge"
                    + " WHERE BookingID=? AND ChargeID=? AND Kind='damage' AND Status='pending'", id, chargeId);
            require(!incident.isEmpty(), "Sự cố đã được xử lý hoặc không thuộc đơn này.");
            BigDecimal cap = RoomEquipmentDAO.compensationCap(c, chargeId);
            require(!approve || cap == null || RoomEquipmentDAO.validPrice(value, cap),
                    "Đơn giá duyệt phải trong mức bồi thường tối đa của thiết bị.");
            BigDecimal amount = approve ? amount((Integer) incident.get(0).get("Quantity"), value) : ZERO;
            int changed = execute(c, "UPDATE StayCharge SET Status=?,UnitPrice=?,Amount=?,ReviewedBy=?,"
                    + "ReviewedAt=SYSUTCDATETIME(),ReviewNote=?,PostedAfterCheckout=?,CreditUsed=?"
                    + " WHERE BookingID=? AND ChargeID=? AND Kind='damage' AND Status='pending'",
                    approve ? "posted" : "rejected", approve ? value : ZERO, amount, reviewer, basis, approve && departed(b.status),
                    approve ? offset(c, id, b, amount) : ZERO, id, chargeId);
            require(changed == 1, "Sự cố đã được xử lý hoặc không thuộc đơn này.");
            if (approve) post(c, id, b, amount, () -> {});
            return new Entry(basis, amount);
        });
    }

    private static boolean startedExtension(Map<String,Object> row, LocalDateTime now) {
        return !now.isBefore(LocalDate.parse(row.get("ExtensionFrom").toString()).atTime(util.HotelStayHours.CHECK_OUT));
    }

    public void adjust(int id, int user, String key, int chargeId, BigDecimal reduction, String reason,
            boolean releaseEquipment) throws SQLException {
        String basis = note(reason);
        BigDecimal decrease = releaseEquipment && ZERO.compareTo(reduction) == 0 ? ZERO : amount(1, reduction);
        Integer equipmentId = releaseEquipment ? rentalEquipment(id, chargeId) : null;
        write(id, user, key, "stay_charge_adjustment", null, equipmentId, (c, b, token) -> {
            boolean admin = userHasRole(c, user, "admin");
            require(admin && (IN_HOUSE.equals(b.status) || departed(b.status)), "Chỉ quản trị viên được điều chỉnh khoản đã ghi.");
            requireSettledPayments(c, id);
            List<Map<String, Object>> records = rows(c, "SELECT s.BookingDetailID,s.Title,s.Kind,s.ExtensionFrom,s.StockReleased,s.EquipmentID,"
                    + "s.Amount+COALESCE((SELECT SUM(a.Amount) FROM StayCharge a WHERE a.OriginalChargeID=s.ChargeID),0) AS Balance"
                    + " FROM StayCharge s WHERE s.BookingID=? AND s.ChargeID=? AND s.Status='posted' AND s.Kind<>'adjustment'",
                    id, chargeId);
            require(!records.isEmpty(), "Chọn khoản đã ghi nhận trên đơn.");
            Map<String, Object> original = records.get(0);
            require(!"extension".equals(original.get("Kind")), "Duyệt giảm phí gia hạn tại Ngoại lệ lưu trú.");
            BigDecimal balance = (BigDecimal) original.get("Balance");
            require(decrease.compareTo(balance) <= 0, "Mức giảm vượt số tiền còn lại của khoản gốc.");
            BigDecimal received = paid(c, id);
            BigDecimal next = b.total.subtract(decrease);
            require(admin || decrease.signum() == 0 || next.compareTo(received) >= 0,
                    "Khoản đã thu cần quản trị viên duyệt điều chỉnh.");
            BigDecimal credit = received.subtract(next).max(ZERO).subtract(received.subtract(b.total).max(ZERO));
            if (releaseEquipment) {
                require(equipmentId != null && equipmentId.equals(original.get("EquipmentID"))
                        && !Boolean.TRUE.equals(original.get("StockReleased")) && decrease.compareTo(balance) == 0,
                        "Chỉ trả tồn kho khi hủy toàn bộ tiền thuê còn lại của thiết bị chưa giao.");
                execute(c, "UPDATE StayCharge SET StockReleased=1 WHERE ChargeID=?", chargeId);
            }
            if (decrease.signum() == 0) return new Entry(basis, ZERO);
            add(c, id, (Integer) original.get("BookingDetailID"), null, chargeId, "adjustment", "posted",
                    (String) original.get("Title"), basis, 1, decrease, decrease.negate(), null, null, user, token, credit, ZERO);
            execute(c, "UPDATE Booking SET TotalPrice=? WHERE BookingID=?", next, id);
            return new Entry(basis, decrease.negate());
        });
    }

    public void confirmRefund(int id, int staff, String key, String method, String referenceText, BigDecimal expected)
            throws SQLException {
        boolean wallet = "e_wallet".equals(method);
        String bankRef = wallet ? null : reference(method, referenceText);
        write(id, staff, key, "stay_charge_refund", "staff", null, (c, b, token) -> {
            require(IN_HOUSE.equals(b.status) || departed(b.status), "Hồ sơ không còn khoản được hoàn theo UC-28.");
            requireSettledPayments(c, id);
            BigDecimal amount = refundable(c, id, paid(c, id), b.total);
            require(amount.signum() > 0 && amount.compareTo(expected) == 0, "Khoản hoàn đã thay đổi. Tải lại bảng kê.");
            recordRefund(c,id,staff,token,method,bankRef,amount);
            return new Entry(bankRef == null ? method : bankRef, amount);
        });
    }

    // Called only inside the locked approval transaction. Never sweep unrelated refund credits.
    static void refundApprovedExtension(Connection c, int id, int admin, String token,
            BigDecimal amount, BigDecimal newTotal) throws SQLException {
        require(amount.signum()>0 && refundable(c,id,paid(c,id),newTotal).compareTo(amount)>=0,
                "Số tiền được hoàn đã thay đổi. Vui lòng kiểm tra lại.");
        recordRefund(c,id,admin,token,"e_wallet",null,amount);
    }

    private static void recordRefund(Connection c, int id, int actor, String token, String method,
            String bankRef, BigDecimal amount) throws SQLException {
        if ("e_wallet".equals(method)) {
            Integer customer = walletCustomer(c, id);
            require(customer != null, "Đơn chưa liên kết tài khoản khách hàng đang hoạt động.");
            require(amount.stripTrailingZeros().scale() <= 0, "Số tiền hoàn vào ví phải là số nguyên VND.");
            BookingDAO.creditStayChargeRefund(c, id, customer, amount);
        }
        allocateCounterRefund(c, id, amount);
        require(execute(c, "INSERT StayChargeRefund(BookingID,Amount,Method,Reference,CreatedBy,RequestKey) VALUES(?,?,?,?,?,?)",
                id, amount, method, bankRef, actor, token)==1, "Không thể lưu phiếu hoàn tiền.");
    }

    private static Integer walletCustomer(Connection c, int id) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT customer.CustomerID FROM Booking b JOIN Customer customer ON customer.CustomerID=b.CustomerID"
                + " JOIN [User] u ON u.UserID=customer.UserID AND u.Role='customer' AND u.AccountStatus='active'"
                + " WHERE b.BookingID=?")) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : null;
            }
        }
    }

    public void collectAfterCheckout(int id, int staff, String key, String method, String referenceText, BigDecimal expected)
            throws SQLException {
        String bankRef = reference(method, referenceText);
        write(id, staff, key, "stay_charge_collection", "staff", null, (c, b, token) -> {
            require(departed(b.status), "Đơn đang lưu trú dùng màn thanh toán tại quầy.");
            requireSettledPayments(c, id);
            BigDecimal amount = b.total.subtract(paid(c, id));
            require(amount.signum() > 0 && amount.compareTo(expected) == 0 && (postStayCharges(c, id).compareTo(amount) >= 0 || money(c,"SELECT COUNT(*) FROM Booking WHERE BookingID=? AND FolioOwner IS NOT NULL",id).signum()>0),
                    "Khoản bồi thường cần thu đã thay đổi. Tải lại bảng kê.");
            execute(c, "INSERT Payment(BookingID,PaymentDate,Amount,PaymentMethod,PaymentStatus,TransactionCode,"
                    + "CollectedByUserID,CounterRequestKey,CounterReference) VALUES(?,SYSDATETIME(),?,?,'paid',?,?,?,?)",
                    id, amount, method, "COUNTER-" + token, staff, token, bankRef);
            return new Entry(bankRef == null ? method : bankRef, amount);
        });
    }

    private void write(int id, int user, String key, String action, String role, Integer equipmentId, Change work)
            throws SQLException {
        String token = requestKey(key);
        transaction(c -> {
            require(installed(c), "Cần chạy migration stay_charges.sql.");
            require(role == null ? userHasRole(c, user, "staff") || userHasRole(c, user, "admin")
                    : userHasRole(c, user, role), "Tài khoản không có quyền thực hiện thao tác này.");
            if (equipmentId != null) EquipmentDAO.find(c, equipmentId, true);
            BookingRow b = booking(c, id, true);
            if (!already(c, id, user, token, action)) {
                require(!"completed".equals(b.status) || "folio_open".equals(action),
                        "Quản trị viên cần mở lại tài chính trước khi ghi phát sinh.");
                Entry entry = work.apply(c, b, token);
                event(c, id, user, token, action, entry.note, entry.amount);
            }
            return null;
        });
    }

    private static void add(Connection c, int booking, Integer detail, Integer equipment, Integer original,
            String kind, String status, String label, String note, int quantity, BigDecimal price, BigDecimal amount,
            LocalDate start, LocalDate end, int actor, String token, BigDecimal credit, BigDecimal offset) throws SQLException {
        execute(c, "INSERT StayCharge(BookingID,BookingDetailID,EquipmentID,OriginalChargeID,Kind,Status,Title,Note,"
                + "Quantity,UnitPrice,Amount,RentalStart,RentalEnd,CreatedBy,RequestKey,RefundCredit,CreditUsed)"
                + " VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
                booking, detail, equipment, original, kind, status, label, note, quantity, price, amount, start, end,
                actor, token, credit, offset);
    }

    private static void post(Connection c, int id, BookingRow b, BigDecimal amount, WriteCharge save) throws SQLException {
        requireSettledPayments(c, id);
        save.run();
        if (amount.signum() != 0) {
            execute(c, "UPDATE Booking SET TotalPrice=? WHERE BookingID=?", b.total.add(amount), id);
        }
    }

    private static BigDecimal offset(Connection c, int id, BookingRow b, BigDecimal amount) throws SQLException {
        BigDecimal received = paid(c, id);
        return refundable(c, id, received, b.total).min(amount);
    }

    static BigDecimal refundable(Connection c, int id, BigDecimal received, BigDecimal total) throws SQLException {
        BigDecimal credit = money(c, "SELECT COALESCE(SUM(RefundCredit-CreditUsed),0) FROM StayCharge WHERE BookingID=?", id);
        BigDecimal refunded = money(c, "SELECT COALESCE(SUM(Amount),0) FROM StayChargeRefund WHERE BookingID=?", id);
        credit = credit.add(money(c,"SELECT COALESCE(SUM(MissedCredit),0) FROM BookingDetail WHERE BookingID=?",id));
        return credit.subtract(refunded).max(ZERO).min(received.subtract(total).max(ZERO));
    }

    private static BigDecimal postStayCharges(Connection c, int id) throws SQLException {
        return money(c, "SELECT COALESCE(SUM(Amount),0) FROM StayCharge WHERE BookingID=? AND PostedAfterCheckout=1", id);
    }

    private Integer rentalEquipment(int id, int charge) throws SQLException {
        try (Connection c = getConnection()) {
            require(installed(c), "Cần chạy migration stay_charges.sql.");
            List<Map<String, Object>> found = rows(c, "SELECT EquipmentID FROM StayCharge"
                    + " WHERE BookingID=? AND ChargeID=? AND Kind='rental'", id, charge);
            require(!found.isEmpty(), "Chọn khoản thuê thiết bị để trả tồn kho.");
            return (Integer) found.get(0).get("EquipmentID");
        }
    }

    private static LocalDate activeRoom(Connection c,int id,int detail) throws SQLException {
        require(money(c,"SELECT COUNT(*) FROM BookingDetail WHERE BookingID=? AND BookingDetailID=? AND StayStartedAt IS NOT NULL AND HandedBackAt IS NULL AND StayEndedAt IS NULL",id,detail).signum()>0,
                "Chỉ ghi dịch vụ cho phòng đang ở.");
        return room(c,id,detail);
    }

    private static LocalDate room(Connection c, int booking, int detail) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("SELECT CheckOutDate FROM BookingDetail WHERE BookingID=?"
                + " AND BookingDetailID=? AND RoomNumber IS NOT NULL AND IsProvisionalRoom=0")) {
            bind(ps, booking, detail);
            try (ResultSet rs = ps.executeQuery()) {
                require(rs.next(), "Chọn phòng đã xếp thuộc đơn này.");
                return rs.getObject(1, LocalDate.class);
            }
        }
    }

    private static boolean userHasRole(Connection c, int id, String role) throws SQLException {
        return money(c, "SELECT COUNT_BIG(*) FROM [User] WITH(HOLDLOCK) WHERE UserID=? AND Role=?"
                + " AND AccountStatus='active'", id, role).signum() == 1;
    }

    private static boolean departed(String status) {
        return "checked_out".equals(status) || "completed".equals(status);
    }

    private static boolean damageEligible(String status) {
        return IN_HOUSE.equals(status) || departed(status);
    }

    private static void requireInHouse(BookingRow b) {
        require(IN_HOUSE.equals(b.status), "Chỉ ghi thêm khi khách đang lưu trú.");
    }

    private static BigDecimal amount(int quantity, BigDecimal price) {
        require(quantity > 0 && quantity <= 1000 && moneyValue(price) && price.signum() > 0,
                "Nhập số lượng từ 1 đến 1.000 và đơn giá nguyên VND hợp lệ.");
        BigDecimal amount = price.multiply(BigDecimal.valueOf(quantity));
        require(moneyValue(amount), "Số tiền tối đa là 1 tỷ VND.");
        return amount;
    }

    private static boolean moneyValue(BigDecimal value) {
        return value != null && value.compareTo(MAX) <= 0 && value.stripTrailingZeros().scale() <= 0;
    }

    private static String title(String value) {
        String text = note(value);
        require(text.length() <= 250, "Nội dung tối đa 250 ký tự.");
        return text;
    }

    private static String localTime(String column) {
        return String.format(HOTEL_TIME, column, column);
    }

    @FunctionalInterface
    private interface Change {
        Entry apply(Connection c, BookingRow booking, String key) throws SQLException;
    }

    @FunctionalInterface
    private interface WriteCharge {
        void run() throws SQLException;
    }

    private static final class Entry {
        final String note;
        final BigDecimal amount;

        Entry(String note, BigDecimal amount) {
            this.note = note;
            this.amount = amount;
        }
    }
}
