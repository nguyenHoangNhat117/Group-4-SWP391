package dao;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import util.ReportPeriod;

public final class RoomOperationsDAO extends OfflineOperationsDAO {
    private static final String INSTALL = "Cần chạy room_operations_v2.sql.";
    private static final String ACTIVE = "b.Status='checked_in' AND d.StayStartedAt IS NOT NULL AND d.StayEndedAt IS NULL AND d.HandedBackAt IS NULL";
    private static final String ROOM = " FROM dbo.BookingDetail d JOIN dbo.Booking b ON b.BookingID=d.BookingID ";
    private static final String TARGET = "(s.AdultQty*COALESCE(d.ActualAdults,d.ActualGuestCount,d.GuestCount)"
            + "+s.ChildQty*COALESCE(d.ActualChildren,0)+s.InfantQty*COALESCE(d.ActualInfants,0)+s.RoomQty+s.BedQty*rt.Beds)";

    static boolean installed(Connection c) throws SQLException {
        return money(c,"SELECT CASE WHEN OBJECT_ID('dbo.RoomOperationTask','U') IS NULL THEN 0 ELSE 1 END").signum()>0;
    }

    // A saved report and a repaired device have independent lifecycles.
    static String availableWithoutIssues(Connection c, String roomAlias) throws SQLException {
        if (!installed(c)) return "";
        return " AND NOT EXISTS (SELECT 1 FROM dbo.RoomOperationEquipmentLine oe JOIN dbo.RoomOperationTask ot ON ot.TaskID=oe.TaskID"
                + " WHERE ot.RoomNumber="+roomAlias+".RoomNumber AND oe.AffectedQty>oe.EscalatedQty AND oe.ResolvedAt IS NULL) ";
    }

    static String repairFlag(Connection c,String roomAlias) throws SQLException {
        return "CAST(CASE WHEN 1=1"+availableWithoutIssues(c,roomAlias)+" THEN 0 ELSE 1 END AS bit)";
    }

    public boolean enabled() throws SQLException {
        try(Connection c=getConnection()) { return installed(c); }
    }

    private static LocalDateTime now() { return LocalDateTime.now(ReportPeriod.HOTEL_ZONE); }
    private static LocalDateTime local(Object value) { return ((Timestamp)value).toLocalDateTime(); }

    private static void staff(Connection c,int actor) throws SQLException {
        require(money(c,"SELECT COUNT(*) FROM dbo.[User] WHERE UserID=? AND Role='staff' AND AccountStatus='active'",actor).signum()==1,
                "Chỉ nhân viên được ghi nhận công việc dọn phòng.");
    }

    private static Map<String,Object> task(Connection c,int id) throws SQLException {
        var result=rows(c,"SELECT t.*,d.BookingID,d.HandedBackAt,d.StayEndedAt,d.CheckOutDate,b.Status AS BookingStatus,"
                +"COALESCE(t.AdultsAtReport,d.ActualAdults) AS ActualAdults,COALESCE(t.ChildrenAtReport,d.ActualChildren) AS ActualChildren,"
                +"COALESCE(t.InfantsAtReport,d.ActualInfants) AS ActualInfants,COALESCE(t.GuestsAtReport,d.ActualGuestCount) AS ActualGuestCount,"
                +"u.DisplayName AS Inspector,CONVERT(varchar(16),CONVERT(binary(8),t.Revision),2) AS VersionKey "
                +"FROM dbo.RoomOperationTask t JOIN dbo.BookingDetail d ON d.BookingDetailID=t.BookingDetailID "
                +"JOIN dbo.Booking b ON b.BookingID=d.BookingID LEFT JOIN dbo.[User] u ON u.UserID=COALESCE(t.CheckedBy,t.CancelledBy) WHERE t.TaskID=?",id);
        require(result.size()==1,"Không tìm thấy công việc dọn phòng.");
        return result.get(0);
    }

    static void capture(Connection c,int booking,Collection<Integer> details,int actor) throws SQLException {
        if(!installed(c)) return;
        for(int detail:details) initialize(c,booking,detail,actor);
    }

    private static void initialize(Connection c,int booking,int detail,Integer actor) throws SQLException {
        if(money(c,"SELECT COUNT(*) FROM dbo.RoomOperationTask WHERE BookingDetailID=? AND Kind='arrival'",detail).signum()>0) return;
        require(money(c,"SELECT COUNT(*) "+ROOM+"WHERE d.BookingID=? AND d.BookingDetailID=? AND "+ACTIVE,booking,detail).signum()==1,
                "Phòng chưa nhận hoặc đã bàn giao.");
        RoomSupplyDAO.requireAllocation(c);
        execute(c,"INSERT dbo.RoomStaySupply(BookingDetailID,SupplyID,ItemName,UnitPrice,AdultQty,ChildQty,InfantQty,RoomQty,BedQty,"
                +"TargetQty,ExpectedQty,IssuedToday,IssueDate) SELECT d.BookingDetailID,s.SupplyID,s.ItemName,s.UnitPrice,"
                +"s.AdultQty,s.ChildQty,s.InfantQty,COALESCE(t.Quantity,0),0,"
                +"CASE WHEN s.AllocationBasis='age' THEN s.AdultQty*COALESCE(d.ActualAdults,d.ActualGuestCount,d.GuestCount)+s.ChildQty*COALESCE(d.ActualChildren,0)+s.InfantQty*COALESCE(d.ActualInfants,0) ELSE COALESCE(t.Quantity,0) END,0,0,? "
                +"FROM dbo.BookingDetail d JOIN dbo.Room r ON r.RoomNumber=d.RoomNumber JOIN dbo.RoomType rt ON rt.RoomTypeID=r.RoomTypeID "
                +"CROSS JOIN dbo.RoomSupply s LEFT JOIN dbo.RoomTypeSupply t ON t.RoomTypeID=rt.RoomTypeID AND t.SupplyID=s.SupplyID AND s.AllocationBasis='room_type' "
                +"WHERE d.BookingDetailID=? AND s.Active=1 AND NOT EXISTS "
                +"(SELECT 1 FROM dbo.RoomStaySupply old WHERE old.BookingDetailID=d.BookingDetailID AND old.SupplyID=s.SupplyID)",
                ReportPeriod.today(),detail);
        execute(c,"INSERT dbo.RoomStayEquipment(BookingDetailID,EquipmentID,EquipmentName,Quantity,HealthyQty,PartialPrice,FullPrice) "
                +"SELECT d.BookingDetailID,e.EquipmentID,e.Name,t.Quantity,t.Quantity,COALESCE(e.PartialCompensation,0),COALESCE(e.MaxCompensation,0) "
                +"FROM dbo.BookingDetail d JOIN dbo.Room r ON r.RoomNumber=d.RoomNumber JOIN dbo.RoomTypeEquipment t ON t.RoomTypeID=r.RoomTypeID "
                +"JOIN dbo.Equipment e ON e.EquipmentID=t.EquipmentID WHERE d.BookingDetailID=? AND NOT EXISTS "
                +"(SELECT 1 FROM dbo.RoomStayEquipment old WHERE old.BookingDetailID=d.BookingDetailID AND old.EquipmentID=e.EquipmentID)",
                detail);
        // Older stays may predate the inspection tables. New and old active stays require final handover.
        execute(c,"INSERT dbo.RoomEquipmentInspection(BookingDetailID) SELECT ? WHERE NOT EXISTS "
                +"(SELECT 1 FROM dbo.RoomEquipmentInspection WHERE BookingDetailID=?)",detail,detail);
        addTask(c,detail,"arrival",now(),now(),actor);
    }

    static void guestsChanged(Connection c,int booking,Collection<Integer> details,int actor) throws SQLException {
        if(!installed(c)) return;
        for(int detail:details) {
            if(money(c,"SELECT COUNT(*) "+ROOM+"WHERE d.BookingID=? AND d.BookingDetailID=? AND "+ACTIVE,booking,detail).signum()==0) continue;
            initialize(c,booking,detail,actor);
            require(money(c,"SELECT COUNT(*) FROM dbo.RoomEquipmentInspection WHERE BookingDetailID=? AND CheckedAt IS NOT NULL",detail).signum()==0,
                    "Phòng đã chốt bàn giao, không thể đổi số khách.");
            execute(c,"UPDATE s SET TargetQty="+TARGET+" FROM dbo.RoomStaySupply s "
                    +"JOIN dbo.BookingDetail d ON d.BookingDetailID=s.BookingDetailID JOIN dbo.Room r ON r.RoomNumber=d.RoomNumber "
                    +"JOIN dbo.RoomType rt ON rt.RoomTypeID=r.RoomTypeID WHERE d.BookingDetailID=?",detail);
            if(money(c,"SELECT COUNT(*) FROM dbo.RoomStaySupply WHERE BookingDetailID=? AND TargetQty<>ExpectedQty",detail).signum()>0
                    && money(c,"SELECT COUNT(*) FROM dbo.RoomOperationTask WHERE BookingDetailID=? AND Kind IN ('arrival','adjust') AND CheckedAt IS NULL AND CancelledAt IS NULL",detail).signum()==0)
                addTask(c,detail,"adjust",now(),now(),actor);
        }
    }

    private static void addTask(Connection c,int detail,String kind,LocalDateTime start,LocalDateTime end,Integer actor) throws SQLException {
        execute(c,"INSERT dbo.RoomOperationTask(BookingDetailID,RoomNumber,Kind,WorkDate,ScheduledStart,ScheduledEnd,CreatedBy) "
                +"SELECT BookingDetailID,RoomNumber,?,?,?,?,? FROM dbo.BookingDetail WHERE BookingDetailID=?",
                kind,start.toLocalDate(),start,end,actor,detail);
    }

    public void prepare(int booking,int actor) throws SQLException {
        prepare(booking,actor,null);
    }

    public void prepare(int booking,int actor,Integer departureDetail) throws SQLException {
        transaction(c->{
            require(installed(c),INSTALL);
            booking(c,booking,true);
            if(departureDetail!=null) {
                staff(c,actor);
                require(money(c,"SELECT COUNT(*) FROM dbo.BookingDetail WHERE BookingID=? AND BookingDetailID=? AND StayStartedAt IS NOT NULL AND StayEndedAt IS NULL",booking,departureDetail).signum()==1,
                        "Phòng không thuộc lượt bàn giao đang xử lý.");
            }
            var records=rows(c,"SELECT d.BookingDetailID FROM dbo.BookingDetail d JOIN dbo.Booking b ON b.BookingID=d.BookingID "
                    +"LEFT JOIN dbo.RoomEquipmentInspection i ON i.BookingDetailID=d.BookingDetailID WHERE d.BookingID=? AND "
                    +ACTIVE+" AND i.CheckedAt IS NULL"+(departureDetail==null?"":" AND d.BookingDetailID=?"),
                    departureDetail==null?new Object[]{booking}:new Object[]{booking,departureDetail});
            for(var record:records) {
                int detail=(int)record.get("BookingDetailID");
                initialize(c,booking,detail,actor);
                if(money(c,"SELECT COUNT(*) FROM dbo.RoomOperationTask WHERE BookingDetailID=? AND Kind='checkout'",detail).signum()==0)
                    addTask(c,detail,"checkout",now(),now(),actor);
            }
            return null;
        });
    }

    private static void ensureSchedule(Connection c) throws SQLException {
        execute(c,"INSERT dbo.RoomCleaningSchedule(FloorNumber,StartTime,EndTime,EffectiveFrom) SELECT f.FloorNumber,"
                +"CASE WHEN f.FloorNumber<=3 THEN '11:00' ELSE '11:30' END,CASE WHEN f.FloorNumber<=3 THEN '11:30' ELSE '12:00' END,? "
                +"FROM dbo.RoomFloor f WHERE NOT EXISTS(SELECT 1 FROM dbo.RoomCleaningSchedule s WITH(UPDLOCK,HOLDLOCK) WHERE s.FloorNumber=f.FloorNumber)",
                ReportPeriod.today());
    }

    private static void ensureDaily(Connection c) throws SQLException {
        ensureSchedule(c);
        var candidates=rows(c,"SELECT d.BookingDetailID,r.FloorNumber,d.StayStartedAt,d.CheckOutDate,s.StartTime,s.EndTime,s.EffectiveFrom "
                +ROOM+"JOIN dbo.Room r ON r.RoomNumber=d.RoomNumber JOIN dbo.RoomCleaningSchedule s ON s.FloorNumber=r.FloorNumber "
                +"LEFT JOIN dbo.RoomEquipmentInspection i ON i.BookingDetailID=d.BookingDetailID WHERE "+ACTIVE+" AND i.CheckedAt IS NULL");
        LocalDate today=ReportPeriod.today();
        for(var row:candidates) {
            int detail=(int)row.get("BookingDetailID");
            LocalDateTime arrived=local(row.get("StayStartedAt")).plusHours(7);
            LocalTime start=LocalTime.parse(row.get("StartTime").toString()),end=LocalTime.parse(row.get("EndTime").toString());
            LocalDate date=arrived.toLocalDate();
            if (!arrived.toLocalTime().isBefore(start)) date=date.plusDays(1);
            LocalDate from=LocalDate.parse(row.get("EffectiveFrom").toString());
            if(date.isBefore(from)) date=from;
            LocalDate due=LocalDate.parse(row.get("CheckOutDate").toString());
            while(!date.isAfter(today)&&date.isBefore(due)) {
                if(money(c,"SELECT COUNT(*) FROM dbo.RoomOperationTask WITH(UPDLOCK,HOLDLOCK) WHERE BookingDetailID=? AND Kind='daily' AND WorkDate=?",detail,date).signum()==0)
                    addTask(c,detail,"daily",date.atTime(start),date.atTime(end),null);
                date=date.plusDays(1);
            }
        }
    }

    private static void ensurePostCheckout(Connection c) throws SQLException {
        var records=rows(c,"SELECT d.BookingDetailID FROM dbo.BookingDetail d JOIN dbo.Room r ON r.RoomNumber=d.RoomNumber "
                +"WHERE d.StayEndedAt IS NOT NULL AND r.NeedsCleaning=1 AND NOT EXISTS "
                +"(SELECT 1 FROM dbo.BookingDetail n WHERE n.RoomNumber=d.RoomNumber AND n.StayStartedAt>d.StayStartedAt) "
                +"AND NOT EXISTS(SELECT 1 FROM dbo.RoomOperationTask t WITH(UPDLOCK,HOLDLOCK) WHERE t.BookingDetailID=d.BookingDetailID AND t.Kind='post_checkout')");
        for(var row:records) {
            LocalDateTime start=now();
            addTask(c,(int)row.get("BookingDetailID"),"post_checkout",start,start.plusMinutes(util.LateCheckoutPolicy.cleaningMinutes()),null);
        }
    }

    public void refresh() throws SQLException {
        transaction(c->{
            if(installed(c)) {
                ensureDaily(c);
                ensurePostCheckout(c);
            }
            return null;
        });
    }

    public Map<String,Object> page(Integer booking,LocalDate date,boolean history) throws SQLException {
        return transaction(c->{
            require(installed(c),INSTALL);
            ensureDaily(c);
            ensurePostCheckout(c);
            String sql="SELECT t.*,d.BookingID,r.FloorNumber,u.DisplayName AS Inspector,"
                    +"CONVERT(varchar(16),CONVERT(binary(8),t.Revision),2) AS VersionKey FROM dbo.RoomOperationTask t "
                    +"JOIN dbo.BookingDetail d ON d.BookingDetailID=t.BookingDetailID LEFT JOIN dbo.Room r ON r.RoomNumber=t.RoomNumber "
                    +"LEFT JOIN dbo.[User] u ON u.UserID=COALESCE(t.CheckedBy,t.CancelledBy) WHERE ";
            List<Map<String,Object>> list;
            String filter=history?"(t.CheckedAt IS NOT NULL OR t.CancelledBy IS NOT NULL)":"t.CheckedAt IS NULL AND t.CancelledAt IS NULL";
            if(booking!=null) list=rows(c,sql+"d.BookingID=? AND "+filter
                    +(history?" ORDER BY COALESCE(t.CheckedAt,t.CancelledAt) DESC,t.TaskID DESC":" ORDER BY t.ScheduledStart,t.RoomNumber"),booking);
            else if(history) list=rows(c,sql+filter+" AND t.WorkDate=? ORDER BY COALESCE(t.CheckedAt,t.CancelledAt) DESC,t.TaskID DESC",date);
            else list=rows(c,sql+filter+" AND t.WorkDate<=? AND t.Kind<>'checkout' ORDER BY t.ScheduledStart,t.RoomNumber",date);
            for(var row:list) decorate(row);
            var schedule=rows(c,"SELECT s.*,f.IsActive FROM dbo.RoomCleaningSchedule s JOIN dbo.RoomFloor f ON f.FloorNumber=s.FloorNumber WHERE f.IsActive=1 ORDER BY s.FloorNumber");
            Map<String,List<String>> grouped=new LinkedHashMap<>();
            for(var floor:schedule) {
                String window=LocalTime.parse(floor.get("StartTime").toString()).format(TIME)+" – "+LocalTime.parse(floor.get("EndTime").toString()).format(TIME);
                grouped.computeIfAbsent(window,k->new ArrayList<>()).add(floor.get("FloorNumber").toString());
            }
            List<Map<String,String>> groups=new ArrayList<>();
            grouped.forEach((window,floors)->groups.add(Map.of("time",window,"floors",String.join(", ",floors))));
            List<Map<String,Object>> repairs=history?List.of():rows(c,"SELECT t.TaskID,t.RoomNumber,r.FloorNumber,d.BookingID,e.EquipmentName,e.Condition,"
                    +"e.AffectedQty-e.EscalatedQty AS OutstandingQty,CONVERT(varchar(10),t.WorkDate,103) AS DateLabel FROM dbo.RoomOperationEquipmentLine e "
                    +"JOIN dbo.RoomOperationTask t ON t.TaskID=e.TaskID JOIN dbo.BookingDetail d ON d.BookingDetailID=t.BookingDetailID "
                    +"JOIN dbo.Room r ON r.RoomNumber=t.RoomNumber WHERE e.ResolvedAt IS NULL AND e.AffectedQty>e.EscalatedQty "
                    +(booking!=null?"AND d.BookingID=? ":"AND t.WorkDate<=? ")+"ORDER BY t.WorkDate,t.RoomNumber,e.EquipmentName",booking!=null?booking:date);
            return Map.of("tasks",list,"schedule",schedule,"scheduleGroups",groups,"repairs",repairs);
        });
    }

    private static final java.time.format.DateTimeFormatter DATE=java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final java.time.format.DateTimeFormatter TIME=java.time.format.DateTimeFormatter.ofPattern("HH:mm");

    private static void decorate(Map<String,Object> row) {
        LocalDateTime start=local(row.get("ScheduledStart")),end=local(row.get("ScheduledEnd"));
        row.put("DateLabel",start.format(DATE));
        row.put("TimeLabel",start.format(TIME)+(start.equals(end)?"":" – "+end.format(TIME)));
        row.put("StartTimeInput",start.format(TIME));
        row.put("EndTimeInput",end.format(TIME));
        row.put("State",state(row));
        row.put("CheckedLabel",row.get("CheckedAt")==null?"":local(row.get("CheckedAt")).plusHours(7).format(DATE)+" "+local(row.get("CheckedAt")).plusHours(7).format(TIME));
    }

    public Map<Integer,Map<String,Object>> readiness(int booking) throws SQLException {
        try(Connection c=getConnection()) {
            Map<Integer,Map<String,Object>> result=new LinkedHashMap<>();
            if(!installed(c)) return result;
            for(var row:rows(c,"SELECT d.BookingDetailID,i.CheckedAt,"
                    +"(SELECT TOP 1 TaskID FROM dbo.RoomOperationTask t WHERE t.BookingDetailID=d.BookingDetailID AND t.Kind='checkout') AS CheckoutTask,"
                    +"(SELECT TOP 1 TaskID FROM dbo.RoomOperationTask t WHERE t.BookingDetailID=d.BookingDetailID AND t.Kind IN ('arrival','adjust') AND t.CheckedAt IS NULL AND t.CancelledAt IS NULL ORDER BY t.TaskID) AS PendingIssue "
                    +"FROM dbo.BookingDetail d LEFT JOIN dbo.RoomEquipmentInspection i ON i.BookingDetailID=d.BookingDetailID WHERE d.BookingID=?",booking))
                result.put((int)row.get("BookingDetailID"),row);
            return result;
        }
    }

    private static String state(Map<String,Object> row) {
        if(row.get("CheckedAt")!=null) return "Đã xác nhận";
        if(row.get("CancelledAt")!=null) return row.get("CancelledBy")!=null?"Hoãn / không dọn":"Đã hủy";
        if(List.of("arrival","adjust","checkout").contains(row.get("Kind"))) return "Chờ xác nhận";
        if(now().isBefore(local(row.get("ScheduledStart")))) return "Chờ dọn";
        if(now().isAfter(local(row.get("ScheduledEnd")))) return "Quá giờ, chưa xác nhận";
        return "Đang dọn phòng";
    }

    public void schedule(int actor,Collection<Integer> floors,LocalTime start,LocalTime end,boolean extra,LocalDate date) throws SQLException {
        schedule(actor,floors,start,end,extra,date,null);
    }

    public void schedule(int actor,Collection<Integer> floors,LocalTime start,LocalTime end,boolean extra,LocalDate date,Integer roomNumber) throws SQLException {
        require((!floors.isEmpty() || extra&&roomNumber!=null) && start.isBefore(end),"Chọn tầng hoặc phòng và khung giờ hợp lệ.");
        require(!extra || !date.isBefore(ReportPeriod.today()),"Chọn ngày dọn bổ sung từ hôm nay.");
        transaction(c->{
            staff(c,actor); ensureSchedule(c);
            Collection<Integer> selected=floors;
            if(extra&&roomNumber!=null) {
                var room=rows(c,"SELECT FloorNumber FROM dbo.Room WHERE RoomNumber=?",roomNumber);
                require(room.size()==1,"Số phòng không tồn tại.");
                selected=List.of(((Number)room.get(0).get("FloorNumber")).intValue());
            }
            int created=0;
            for(int floor:selected) {
                require(money(c,"SELECT COUNT(*) FROM dbo.RoomFloor WHERE FloorNumber=? AND IsActive=1",floor).signum()==1,"Tầng không hoạt động.");
                if(!extra) {
                    execute(c,"UPDATE dbo.RoomCleaningSchedule SET StartTime=?,EndTime=? WHERE FloorNumber=?",start,end,floor);
                    execute(c,"UPDATE t SET ScheduledStart=DATEADD(second,DATEDIFF(second,CAST('00:00' AS time),CAST(? AS time)),CAST(t.WorkDate AS datetime2)),"
                            +"ScheduledEnd=DATEADD(second,DATEDIFF(second,CAST('00:00' AS time),CAST(? AS time)),CAST(t.WorkDate AS datetime2)) "
                            +"FROM dbo.RoomOperationTask t JOIN dbo.Room r ON r.RoomNumber=t.RoomNumber WHERE r.FloorNumber=? AND t.Kind='daily' "
                            +"AND t.WorkDate>=? AND t.CheckedAt IS NULL AND t.CancelledAt IS NULL AND t.ScheduleNote IS NULL",start,end,floor,ReportPeriod.today());
                } else {
                    var candidates=rows(c,"SELECT d.BookingDetailID "+ROOM+"JOIN dbo.Room r ON r.RoomNumber=d.RoomNumber "
                            +"LEFT JOIN dbo.RoomEquipmentInspection i ON i.BookingDetailID=d.BookingDetailID WHERE "+ACTIVE
                            +" AND i.CheckedAt IS NULL AND r.FloorNumber=? AND d.CheckOutDate>? AND (? IS NULL OR r.RoomNumber=?)",floor,date,roomNumber,roomNumber);
                    for(var row:candidates) {
                        int detail=(int)row.get("BookingDetailID");
                        if(money(c,"SELECT COUNT(*) FROM dbo.RoomOperationTask WITH(UPDLOCK,HOLDLOCK) WHERE BookingDetailID=? AND Kind='extra' AND ScheduledStart=? AND ScheduledEnd=?",detail,date.atTime(start),date.atTime(end)).signum()==0) {
                            addTask(c,detail,"extra",date.atTime(start),date.atTime(end),actor);
                            created++;
                        }
                    }
                }
            }
            require(!extra||created>0,"Không có phòng đang lưu trú phù hợp hoặc lượt dọn này đã tồn tại.");
            return null;
        });
    }

    public Map<String,Object> report(int id,boolean readOnly) throws SQLException {
        return transaction(c->{
            require(installed(c),INSTALL);
            var t=task(c,id);
            int detail=(int)t.get("BookingDetailID");
            boolean saved=t.get("CheckedAt")!=null||t.get("CancelledAt")!=null;
            require(!readOnly || saved,"Chỉ xem báo cáo đã gửi.");
            String kind=(String)t.get("Kind");
            if(!saved && !"post_checkout".equals(kind)) {
                int booking=(int)t.get("BookingID");
                booking(c,booking,true);
                initialize(c,booking,detail,null);
            } else if(!saved && "post_checkout".equals(kind)) {
                booking(c,(int)t.get("BookingID"),true);
                seedDepartedEquipment(c,detail);
            }
            decorate(t);
            var supplies=saved?rows(c,"SELECT s.*,s.AfterQty AS ExpectedQty,COALESCE((SELECT SUM(r.Quantity) FROM dbo.RoomOperationRecovery r WHERE r.TaskID=s.TaskID AND r.SupplyID=s.SupplyID),0) AS RecoveredQty FROM dbo.RoomOperationSupplyLine s WHERE TaskID=? ORDER BY UnitPrice,ItemName",id)
                    :rows(c,"SELECT s.*,CONVERT(varchar(16),CONVERT(binary(8),s.Revision),2) AS ItemVersion FROM dbo.RoomStaySupply s WHERE BookingDetailID=? AND (TargetQty>0 OR ExpectedQty>0) ORDER BY UnitPrice,ItemName",detail);
            var equipment=saved?rows(c,"SELECT l.*,CASE l.Condition WHEN 'ok' THEN 0 WHEN 'partial' THEN COALESCE(s.PartialPrice,l.UnitPrice) ELSE COALESCE(s.FullPrice,l.UnitPrice) END AS DisplayPrice "
                    +"FROM dbo.RoomOperationEquipmentLine l LEFT JOIN dbo.RoomStayEquipment s ON s.BookingDetailID=? AND s.EquipmentID=l.EquipmentID WHERE l.TaskID=? ORDER BY l.EquipmentName,l.Condition",detail,id)
                    :rows(c,"SELECT *,CONVERT(varchar(16),CONVERT(binary(8),Revision),2) AS ItemVersion FROM dbo.RoomStayEquipment WHERE BookingDetailID=? ORDER BY EquipmentName",detail);
            BigDecimal chargeTotal=saved?money(c,"SELECT COALESCE((SELECT SUM((BeforeQty-CountedQty)*UnitPrice) FROM dbo.RoomOperationSupplyLine WHERE TaskID=? AND ChargeID IS NOT NULL),0) "
                    +"+COALESCE((SELECT SUM(AffectedQty*UnitPrice) FROM dbo.RoomOperationEquipmentLine WHERE TaskID=? AND ChargeID IS NOT NULL),0)",id,id):BigDecimal.ZERO;
            var issues=rows(c,"SELECT e.*,e.AffectedQty-e.EscalatedQty AS OutstandingQty,t.WorkDate,t.RoomNumber, t.BookingDetailID FROM dbo.RoomOperationEquipmentLine e JOIN dbo.RoomOperationTask t ON t.TaskID=e.TaskID "
                    +"WHERE t.BookingDetailID=? AND e.AffectedQty>e.EscalatedQty AND e.ResolvedAt IS NULL ORDER BY t.TaskID",detail);
            return Map.of("task",t,"supplies",supplies,"equipment",equipment,"issues",issues,"chargeTotal",chargeTotal,
                    "recoveries",rows(c,"SELECT r.*,s.ItemName,u.DisplayName AS Actor FROM dbo.RoomOperationRecovery r "
                            +"JOIN dbo.RoomOperationSupplyLine s ON s.TaskID=r.TaskID AND s.SupplyID=r.SupplyID "
                            +"JOIN dbo.[User] u ON u.UserID=r.ActorID WHERE r.TaskID=? ORDER BY r.RecoveryID",id),"recoveryKey",UUID.randomUUID().toString());
        });
    }

    public Map<String,Object> save(int actor,int id,String version,Map<String,String[]> form) throws SQLException {
        return transaction(c->{
            staff(c,actor);
            var t=task(c,id);
            int booking=(int)t.get("BookingID"),detail=(int)t.get("BookingDetailID");
            OnlineCheckInDAO.lockRoomTypes(c,booking);
            BookingRow stay=booking(c,booking,true);
            t=task(c,id);
            require(t.get("CheckedAt")==null && t.get("CancelledAt")==null && version.equals(t.get("VersionKey")),
                    "Công việc đã thay đổi. Tải lại trước khi gửi.");
            String kind=(String)t.get("Kind");
            if("post_checkout".equals(kind)) {
                require(t.get("StayEndedAt")!=null,"Khách chưa trả phòng.");
                require("yes".equals(field(form,"ready")),"Xác nhận đã dọn, bổ sung đồ dùng và kiểm tra thiết bị.");
                requireNoIssues(c,detail);
                confirmReady(c,booking,detail,(int)t.get("RoomNumber"),actor);
            } else {
                require("checked_in".equals(stay.status)&&t.get("StayEndedAt")==null&&t.get("HandedBackAt")==null,"Phòng đã bàn giao.");
                require(!LocalDate.parse(t.get("WorkDate").toString()).isAfter(ReportPeriod.today()),"Chỉ ghi nhận công việc từ ngày đã lên lịch.");
                boolean initial="arrival".equals(kind),finalCheck="checkout".equals(kind),adjust="adjust".equals(kind);
                if(!initial) require(money(c,"SELECT COUNT(*) FROM dbo.RoomOperationTask WHERE BookingDetailID=? AND Kind='arrival' AND CheckedAt IS NOT NULL",detail).signum()==1,
                        "Xác nhận đồ dùng ban đầu trước.");
                if(finalCheck) require(money(c,"SELECT COUNT(*) FROM dbo.RoomOperationTask WHERE BookingDetailID=? AND Kind='adjust' AND CheckedAt IS NULL AND CancelledAt IS NULL",detail).signum()==0,
                        "Xác nhận cấp thêm hoặc thu hồi đồ dùng trước khi chốt bàn giao.");
                if(!finalCheck) require(money(c,"SELECT COUNT(*) FROM dbo.RoomEquipmentInspection WHERE BookingDetailID=? AND CheckedAt IS NOT NULL",detail).signum()==0,
                        "Phòng đã chốt bàn giao.");
                require(!finalCheck || money(c,"SELECT COUNT(*) FROM dbo.RoomEquipmentInspection WHERE BookingDetailID=? AND CheckedAt IS NOT NULL",detail).signum()==0,"Phòng đã chốt kiểm tra.");
                saveSupplies(c,stay,booking,detail,actor,id,form,initial,adjust,finalCheck);
                if(!adjust) saveEquipment(c,stay,booking,detail,actor,id,form,initial);
                if(finalCheck) {
                    execute(c,"UPDATE dbo.RoomEquipmentInspection SET CheckedAt=SYSUTCDATETIME(),CheckedBy=? WHERE BookingDetailID=?",actor,detail);
                    execute(c,"UPDATE dbo.RoomOperationTask SET CancelledAt=SYSUTCDATETIME() WHERE BookingDetailID=? AND TaskID<>? AND CheckedAt IS NULL AND CancelledAt IS NULL",detail,id);
                }
            }
            String note=field(form,"note");
            require(note.length()<=500,"Ghi chú tối đa 500 ký tự.");
            require(execute(c,"UPDATE t SET CheckedAt=SYSUTCDATETIME(),CheckedBy=?,Note=?,AdultsAtReport=d.ActualAdults,"
                    +"ChildrenAtReport=d.ActualChildren,InfantsAtReport=d.ActualInfants,GuestsAtReport=d.ActualGuestCount "
                    +"FROM dbo.RoomOperationTask t JOIN dbo.BookingDetail d ON d.BookingDetailID=t.BookingDetailID WHERE t.TaskID=? AND t.CheckedAt IS NULL",actor,note,id)==1,
                    "Công việc đã được xác nhận.");
            event(c,booking,actor,UUID.randomUUID().toString(),"room_operation","Báo cáo phòng #"+t.get("RoomNumber")+" · "+kind,BigDecimal.ZERO);
            return Map.of("booking",booking,"detail",detail,"kind",kind);
        });
    }

    private static void saveSupplies(Connection c,BookingRow stay,int booking,int detail,int actor,int task,Map<String,String[]> form,
                                     boolean initial,boolean adjust,boolean finalCheck) throws SQLException {
        for(var s:rows(c,"SELECT *,CONVERT(varchar(16),CONVERT(binary(8),Revision),2) AS ItemVersion FROM dbo.RoomStaySupply WHERE BookingDetailID=? AND (TargetQty>0 OR ExpectedQty>0) ORDER BY SupplyID",detail)) {
            int id=(int)s.get("SupplyID"),before=(int)s.get("ExpectedQty"),target=(int)s.get("TargetQty");
            require(field(form,"supply-version-"+id).equals(s.get("ItemVersion"))&&number(form,"before-"+id)==before&&number(form,"target-"+id)==target,
                    "Định mức hoặc đồ dùng đã được kiểm tra ở báo cáo khác. Tải lại trước khi gửi.");
            int counted=number(form,"count-"+id),added=finalCheck?0:number(form,"add-"+id),returned=finalCheck?0:number(form,"return-"+id);
            BigDecimal price=(BigDecimal)s.get("UnitPrice");
            require(counted<=before&&returned<=counted&&added<=Math.max(0,target-counted+returned),"Kiểm tra lại số lượng "+s.get("ItemName")+".");
            if(adjust||initial) require(counted==before,"Cấp thêm hoặc thu hồi không thay thế việc kiểm đếm.");
            LocalDate today=ReportPeriod.today();
            int issued=today.equals(LocalDate.parse(s.get("IssueDate").toString()))?(int)s.get("IssuedToday"):0;
            int after=counted+added-returned;
            Integer charge=null;
            if(price.signum()>0 && before>counted) charge=StayChargeDAO.postSupply(c,booking,stay,detail,actor,(String)s.get("ItemName"),before-counted,price);
            execute(c,"INSERT dbo.RoomOperationSupplyLine(TaskID,SupplyID,ItemName,UnitPrice,TargetQty,BeforeQty,CountedQty,AddedQty,ReturnedQty,AfterQty,ChargeID) "
                    +"VALUES(?,?,?,?,?,?,?,?,?,?,?)",task,id,s.get("ItemName"),price,target,before,counted,added,returned,after,charge);
            execute(c,"UPDATE dbo.RoomStaySupply SET ExpectedQty=?,IssuedToday=?,IssueDate=? WHERE BookingDetailID=? AND SupplyID=?",
                    after,issued+added,today,detail,id);
        }
    }

    private static void saveEquipment(Connection c,BookingRow stay,int booking,int detail,int actor,int task,
                                      Map<String,String[]> form,boolean initial) throws SQLException {
        for(var e:rows(c,"SELECT *,CONVERT(varchar(16),CONVERT(binary(8),Revision),2) AS ItemVersion FROM dbo.RoomStayEquipment WHERE BookingDetailID=? ORDER BY EquipmentID",detail)) {
            int id=(int)e.get("EquipmentID"),before=(int)e.get("HealthyQty");
            require(field(form,"equipment-version-"+id).equals(e.get("ItemVersion"))&&number(form,"healthy-"+id)==before,
                    "Thiết bị đã được kiểm tra ở báo cáo khác. Tải lại trước khi gửi.");
            String condition=field(form,"condition-"+id), extra=field(form,"condition-extra-"+id);
            require(List.of("ok","partial","lost").contains(condition),"Chọn tình trạng "+e.get("EquipmentName")+".");
            int affected=number(form,"affected-"+id);
            require("ok".equals(condition)?affected==0:affected>0,"Nhập số lượng thiết bị bị ảnh hưởng.");
            int second=extra.isEmpty()?0:number(form,"affected-extra-"+id);
            require(extra.isEmpty() || (before>1 && !"ok".equals(condition) && List.of("partial","lost").contains(extra) && !condition.equals(extra) && second>0),
                    "Chọn mức hư hại khác và số lượng phù hợp.");
            require((long)affected+second<=before,"Tổng số thiết bị hư hỏng hoặc mất vượt số lượng cần kiểm tra.");
            String note=field(form,"equipment-note-"+id);
            require(note.length()<=150,"Ghi chú thiết bị tối đa 150 ký tự.");
            if(affected==0) {
                execute(c,"INSERT dbo.RoomOperationEquipmentLine(TaskID,EquipmentID,EquipmentName,BeforeQty,AffectedQty,Condition,UnitPrice,Note) VALUES(?,?,?,?,0,'ok',0,?)",
                        task,id,e.get("EquipmentName"),before,note);
            } else {
                saveDamage(c,stay,booking,detail,actor,task,e,condition,affected,note,initial);
                if(second>0) saveDamage(c,stay,booking,detail,actor,task,e,extra,second,field(form,"equipment-note-extra-"+id),initial);
            }
            execute(c,"UPDATE dbo.RoomStayEquipment SET HealthyQty=? WHERE BookingDetailID=? AND EquipmentID=?",before-affected-second,detail,id);
        }
    }

    private static void saveDamage(Connection c,BookingRow stay,int booking,int detail,int actor,int task,
                                   Map<String,Object> device,String condition,int affected,String note,
                                   boolean initial) throws SQLException {
        int id=(int)device.get("EquipmentID"),before=(int)device.get("HealthyQty");
        require(!note.isBlank()&&note.length()<=150,"Nhập ghi chú thiết bị bị ảnh hưởng (tối đa 150 ký tự).");
        BigDecimal price="partial".equals(condition)?(BigDecimal)device.get("PartialPrice"):(BigDecimal)device.get("FullPrice");
        if(initial) {
            price=BigDecimal.ZERO;
            note="Lỗi kỹ thuật khách sạn · "+note;
        }
        require(price.multiply(BigDecimal.valueOf(affected)).compareTo(new BigDecimal("1000000000"))<=0,"Tổng bồi thường thiết bị vượt giới hạn.");
        Integer charge=price.signum()>0?StayChargeDAO.postEquipment(c,booking,stay,detail,id,actor,
                (String)device.get("EquipmentName"),note,affected,price):null;
        execute(c,"INSERT dbo.RoomOperationEquipmentLine(TaskID,EquipmentID,EquipmentName,BeforeQty,AffectedQty,Condition,UnitPrice,Note,ChargeID) VALUES(?,?,?,?,?,?,?,?,?)",
                task,id,device.get("EquipmentName"),before,affected,condition,price,note,charge);
    }

    private static void seedDepartedEquipment(Connection c,int detail) throws SQLException {
        execute(c,"INSERT dbo.RoomStayEquipment(BookingDetailID,EquipmentID,EquipmentName,Quantity,HealthyQty,PartialPrice,FullPrice) "
                +"SELECT d.BookingDetailID,e.EquipmentID,e.Name,t.Quantity,t.Quantity,COALESCE(e.PartialCompensation,0),COALESCE(e.MaxCompensation,0) "
                +"FROM dbo.BookingDetail d JOIN dbo.Room r ON r.RoomNumber=d.RoomNumber JOIN dbo.RoomTypeEquipment t ON t.RoomTypeID=r.RoomTypeID "
                +"JOIN dbo.Equipment e ON e.EquipmentID=t.EquipmentID WHERE d.BookingDetailID=? AND NOT EXISTS "
                +"(SELECT 1 FROM dbo.RoomStayEquipment old WHERE old.BookingDetailID=d.BookingDetailID AND old.EquipmentID=e.EquipmentID)",detail);
    }

    public void recordMaintenance(int actor,int cleaningTask,int equipment,int affected,String condition,String reason,String version) throws SQLException {
        require(affected>0&&List.of("partial","lost").contains(condition)&&!reason.isBlank()&&reason.length()<=150,"Nhập đủ tình trạng thiết bị, số lượng và ghi chú (tối đa 150 ký tự).");
        transaction(c->{
            staff(c,actor);
            var t=task(c,cleaningTask);
            int detail=(int)t.get("BookingDetailID"),bookingId=(int)t.get("BookingID");
            OnlineCheckInDAO.lockRoomTypes(c,bookingId);
            booking(c,bookingId,true);
            t=task(c,cleaningTask);
            require("post_checkout".equals(t.get("Kind"))&&t.get("CheckedAt")==null&&t.get("StayEndedAt")!=null,
                    "Chỉ ghi nhận sự cố sau bàn giao khi phòng còn chờ dọn.");
            require(money(c,"SELECT COUNT(*) FROM dbo.Room WHERE RoomNumber=? AND NeedsCleaning=1",t.get("RoomNumber")).signum()==1,
                    "Phòng đã sẵn sàng phục vụ.");
            require(money(c,"SELECT COUNT(*) FROM dbo.BookingDetail n JOIN dbo.BookingDetail old ON old.BookingDetailID=? "
                    +"WHERE n.RoomNumber=old.RoomNumber AND n.StayStartedAt>old.StayStartedAt",detail).signum()==0,
                    "Đã có lượt lưu trú mới hơn.");
            seedDepartedEquipment(c,detail);
            var list=rows(c,"SELECT *,CONVERT(varchar(16),CONVERT(binary(8),Revision),2) AS ItemVersion FROM dbo.RoomStayEquipment WHERE BookingDetailID=? AND EquipmentID=?",detail,equipment);
            require(list.size()==1,"Thiết bị không thuộc phòng.");
            var item=list.get(0);
            int before=(int)item.get("HealthyQty");
            require(affected<=before&&version.equals(item.get("ItemVersion")),"Thiết bị đã thay đổi hoặc số lượng không hợp lệ.");
            LocalDateTime start=now();
            int incident=money(c,"INSERT dbo.RoomOperationTask(BookingDetailID,RoomNumber,Kind,WorkDate,ScheduledStart,ScheduledEnd,CreatedBy,CheckedBy,CheckedAt,Note) "
                    +"OUTPUT inserted.TaskID VALUES(?,?,'maintenance',?,?,?,?,?,SYSUTCDATETIME(),?)",
                    detail,t.get("RoomNumber"),start.toLocalDate(),start,start,actor,actor,"Sự cố phát hiện sau khi khách trả phòng").intValueExact();
            execute(c,"INSERT dbo.RoomOperationEquipmentLine(TaskID,EquipmentID,EquipmentName,BeforeQty,AffectedQty,Condition,UnitPrice,Note) VALUES(?,?,?,?,?,?,0,?)",
                    incident,equipment,item.get("EquipmentName"),before,affected,condition,reason);
            execute(c,"UPDATE dbo.RoomStayEquipment SET HealthyQty=? WHERE BookingDetailID=? AND EquipmentID=?",before-affected,detail,equipment);
            return null;
        });
    }

    public void reschedule(int actor,int taskId,String version,LocalTime start,LocalTime end,String note,boolean skip) throws SQLException {
        require(!note.isBlank()&&note.length()<=250,"Nhập lý do hoãn hoặc không dọn.");
        require(skip||start!=null&&end!=null&&start.isBefore(end),"Chọn khung giờ mới hợp lệ.");
        transaction(c->{
            staff(c,actor);
            var t=task(c,taskId);
            booking(c,(int)t.get("BookingID"),true);
            t=task(c,taskId);
            require(List.of("daily","extra").contains(t.get("Kind"))&&t.get("CheckedAt")==null&&t.get("CancelledAt")==null
                    &&version.equals(t.get("VersionKey")),"Chỉ điều chỉnh lượt dọn còn chờ xác nhận.");
            if(skip) execute(c,"UPDATE dbo.RoomOperationTask SET CancelledAt=SYSUTCDATETIME(),CancelledBy=?,ScheduleNote=? WHERE TaskID=?",actor,note,taskId);
            else {
                LocalDate date=LocalDate.parse(t.get("WorkDate").toString());
                require(!date.isBefore(ReportPeriod.today()),"Lượt cũ đã quá ngày. Ghi nhận không dọn và tạo lượt bổ sung hôm nay.");
                execute(c,"UPDATE dbo.RoomOperationTask SET ScheduledStart=?,ScheduledEnd=?,ScheduleNote=? WHERE TaskID=?",date.atTime(start),date.atTime(end),note,taskId);
            }
            return null;
        });
    }

    public void recover(int actor,int taskId,int supply,int quantity,String note,String requestKey) throws SQLException {
        require(quantity>0&&!note.isBlank()&&note.length()<=250,"Nhập số lượng tìm lại và lý do.");
        String token=requestKey(requestKey);
        transaction(c->{
            staff(c,actor);
            var t=task(c,taskId); int detail=(int)t.get("BookingDetailID"),booking=(int)t.get("BookingID");
            BookingRow stay=booking(c,booking,true);
            if(money(c,"SELECT COUNT(*) FROM dbo.RoomOperationRecovery WHERE RequestKey=?",token).signum()>0) return null;
            require(List.of("checked_in","checked_out").contains(stay.status),"Hồ sơ đã hoàn tất. Mở lại tài chính theo quy trình hiện hành.");
            var lines=rows(c,"SELECT s.*,COALESCE((SELECT SUM(r.Quantity) FROM dbo.RoomOperationRecovery r WHERE r.TaskID=s.TaskID AND r.SupplyID=s.SupplyID),0) AS RecoveredQty "
                    +"FROM dbo.RoomOperationSupplyLine s WITH(UPDLOCK,HOLDLOCK) WHERE TaskID=? AND SupplyID=? AND s.ChargeID IS NOT NULL",taskId,supply);
            require(lines.size()==1,"Không có khoản bồi thường đồ dùng để điều chỉnh.");
            var line=lines.get(0);
            int missing=(int)line.get("BeforeQty")-(int)line.get("CountedQty")-(int)line.get("RecoveredQty");
            require(quantity<=missing,"Số lượng tìm lại vượt số đã ghi nhận thiếu.");
            BigDecimal amount=((BigDecimal)line.get("UnitPrice")).multiply(BigDecimal.valueOf(quantity));
            StayChargeDAO.recoverSupply(c,stay,booking,detail,(int)line.get("ChargeID"),actor,amount,note,token);
            execute(c,"INSERT dbo.RoomOperationRecovery(TaskID,SupplyID,Quantity,Note,ActorID,RequestKey) VALUES(?,?,?,?,?,?)",taskId,supply,quantity,note,actor,token);
            if(t.get("StayEndedAt")==null&&t.get("HandedBackAt")==null
                    && money(c,"SELECT COUNT(*) FROM dbo.RoomEquipmentInspection WHERE BookingDetailID=? AND CheckedAt IS NOT NULL",detail).signum()==0)
                execute(c,"UPDATE dbo.RoomStaySupply SET ExpectedQty=ExpectedQty+? WHERE BookingDetailID=? AND SupplyID=?",quantity,detail,supply);
            event(c,booking,actor,UUID.randomUUID().toString(),"room_supply_recovery","Tìm lại "+line.get("ItemName")+" · "+note,amount.negate());
            return null;
        });
    }

    public void escalate(int actor,int taskId,int equipment,int quantity,String note) throws SQLException {
        require(quantity>0&&!note.isBlank()&&note.length()<=150,
                "Nhập số lượng và lý do thay đổi tình trạng (tối đa 150 ký tự).");
        transaction(c->{
            staff(c,actor);
            var t=task(c,taskId); int detail=(int)t.get("BookingDetailID"),bookingId=(int)t.get("BookingID");
            OnlineCheckInDAO.lockRoomTypes(c,bookingId);
            BookingRow stay=booking(c,bookingId,true);
            require(t.get("StayEndedAt")==null&&t.get("HandedBackAt")==null&&"checked_in".equals(stay.status),
                    "Phòng đã bàn giao. Ghi nhận sửa chữa/thay thế trước khi mở phòng.");
            var issueRows=rows(c,"SELECT e.*,s.FullPrice FROM dbo.RoomOperationEquipmentLine e WITH(UPDLOCK,HOLDLOCK) "
                    +"JOIN dbo.RoomStayEquipment s ON s.BookingDetailID=? AND s.EquipmentID=e.EquipmentID "
                    +"WHERE e.TaskID=? AND e.EquipmentID=? AND e.Condition='partial' AND e.ResolvedAt IS NULL",detail,taskId,equipment);
            require(issueRows.size()==1,"Sự cố đã xử lý hoặc không còn ở mức bị hư hại.");
            var issue=issueRows.get(0);
            int remaining=(int)issue.get("AffectedQty")-(int)issue.get("EscalatedQty");
            require(quantity<=remaining,"Số lượng vượt số thiết bị còn bị hư hại.");
            boolean hotelIssue="arrival".equals(t.get("Kind")) || String.valueOf(issue.get("Note")).startsWith("Lỗi kỹ thuật khách sạn · ");
            BigDecimal price=hotelIssue?BigDecimal.ZERO:((BigDecimal)issue.get("FullPrice")).subtract((BigDecimal)issue.get("UnitPrice")).max(BigDecimal.ZERO);
            require(price.multiply(BigDecimal.valueOf(quantity)).compareTo(new BigDecimal("1000000000"))<=0,"Tổng bồi thường thiết bị vượt giới hạn.");
            String basis="Chuyển mức hư hại hoàn toàn hoặc bị mất · "+note;
            LocalDateTime start=now();
            int incident=money(c,"INSERT dbo.RoomOperationTask(BookingDetailID,RoomNumber,Kind,WorkDate,ScheduledStart,ScheduledEnd,CreatedBy,CheckedBy,CheckedAt,Note) "
                    +"OUTPUT inserted.TaskID VALUES(?,?,'maintenance',?,?,?,?,?,SYSUTCDATETIME(),?)",
                    detail,t.get("RoomNumber"),start.toLocalDate(),start,start,actor,actor,basis).intValueExact();
            Integer charge=price.signum()>0?StayChargeDAO.postEquipment(c,bookingId,stay,detail,equipment,actor,
                    (String)issue.get("EquipmentName"),basis,quantity,price):null;
            execute(c,"INSERT dbo.RoomOperationEquipmentLine(TaskID,EquipmentID,EquipmentName,BeforeQty,AffectedQty,Condition,UnitPrice,Note,ChargeID) VALUES(?,?,?,?,?,'lost',?,?,?)",
                    incident,equipment,issue.get("EquipmentName"),remaining,quantity,price,basis,charge);
            execute(c,"UPDATE dbo.RoomOperationEquipmentLine SET EscalatedQty=EscalatedQty+?,ResolvedAt=CASE WHEN AffectedQty=EscalatedQty+? THEN SYSUTCDATETIME() ELSE NULL END,"
                    +"ResolvedBy=CASE WHEN AffectedQty=EscalatedQty+? THEN ? ELSE NULL END,ResolutionNote=CASE WHEN AffectedQty=EscalatedQty+? THEN N'Đã chuyển mức hư hại hoàn toàn hoặc bị mất' ELSE ResolutionNote END "
                    +"WHERE TaskID=? AND EquipmentID=? AND Condition='partial'",quantity,quantity,quantity,actor,quantity,taskId,equipment);
            execute(c,"UPDATE dbo.RoomStayEquipment SET HealthyQty=HealthyQty WHERE BookingDetailID=? AND EquipmentID=?",detail,equipment);
            return null;
        });
    }

    public void resolve(int actor,int taskId,int equipment,String condition,String note) throws SQLException {
        require(!note.isBlank()&&note.length()<=150,"Nhập kết quả sửa chữa hoặc thay thế (tối đa 150 ký tự).");
        transaction(c->{
            staff(c,actor);
            var t=task(c,taskId); int detail=(int)t.get("BookingDetailID");
            OnlineCheckInDAO.lockRoomTypes(c,(int)t.get("BookingID"));
            booking(c,(int)t.get("BookingID"),true);
            var found=rows(c,"SELECT AffectedQty-EscalatedQty AS OutstandingQty FROM dbo.RoomOperationEquipmentLine WITH(UPDLOCK,HOLDLOCK) "
                    +"WHERE TaskID=? AND EquipmentID=? AND Condition=? AND AffectedQty>0 AND ResolvedAt IS NULL",taskId,equipment,condition);
            require(found.size()==1,"Sự cố đã xử lý.");
            int quantity=(int)found.get(0).get("OutstandingQty");
            execute(c,"UPDATE dbo.RoomOperationEquipmentLine SET ResolvedAt=SYSUTCDATETIME(),ResolvedBy=?,ResolutionNote=? WHERE TaskID=? AND EquipmentID=? AND Condition=?",
                    actor,note,taskId,equipment,condition);
            execute(c,"UPDATE dbo.RoomStayEquipment SET HealthyQty=HealthyQty+? WHERE BookingDetailID=? AND EquipmentID=?",quantity,detail,equipment);
            return null;
        });
    }

    static void requireNoIssues(Connection c,int detail) throws SQLException {
        if(installed(c)) require(money(c,"SELECT COUNT(*) FROM dbo.RoomOperationEquipmentLine e JOIN dbo.RoomOperationTask t ON t.TaskID=e.TaskID "
                +"WHERE t.RoomNumber=(SELECT RoomNumber FROM dbo.BookingDetail WHERE BookingDetailID=?) AND e.AffectedQty>e.EscalatedQty AND e.ResolvedAt IS NULL",detail).signum()==0,"Phải sửa hoặc thay thế thiết bị trước khi mở lại phòng.");
    }

    private static void confirmReady(Connection c,int booking,int detail,int room,int actor) throws SQLException {
        require(money(c,"SELECT COUNT(*) FROM dbo.Room r WITH(UPDLOCK,HOLDLOCK) WHERE r.RoomNumber=? AND r.NeedsCleaning=1 "
                +"AND NOT EXISTS(SELECT 1 FROM dbo.BookingDetail n JOIN dbo.Booking b ON b.BookingID=n.BookingID "
                +"WHERE n.RoomNumber=r.RoomNumber AND b.Status='checked_in' AND n.StayStartedAt IS NOT NULL AND n.StayEndedAt IS NULL)",room).signum()==1,"Phòng đã được dọn hoặc đang có khách.");
        require(money(c,"SELECT COUNT(*) FROM dbo.BookingDetail n JOIN dbo.BookingDetail old ON old.BookingDetailID=? "
                +"WHERE n.RoomNumber=old.RoomNumber AND n.StayStartedAt>old.StayStartedAt",detail).signum()==0,"Đã có lượt lưu trú mới hơn.");
        execute(c,"UPDATE dbo.Room SET NeedsCleaning=0 WHERE RoomNumber=?",room);
        execute(c,"INSERT dbo.RoomServiceEvent(RoomNumber,ActorUserID) VALUES(?,?)",room,actor);
        event(c,booking,actor,UUID.randomUUID().toString(),"clean","Đã dọn và kiểm tra phòng #"+room,BigDecimal.ZERO);
    }

    private static int number(Map<String,String[]> form,String key) {
        String value=field(form,key);
        require(value.matches("[0-9]{1,8}"),"Nhập số lượng nguyên không âm.");
        return Integer.parseInt(value);
    }

    private static String field(Map<String,String[]> form,String key) {
        String[] values=form.get(key);
        return values==null||values.length!=1?"":values[0].trim();
    }
}
