package dao;

import java.sql.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import util.HotelStayHours;
import util.LateCheckoutPolicy;
import util.ReportPeriod;
import static dao.OfflineOperationsDAO.*;

final class RoomDepartureDAO {
    private static final DateTimeFormatter FMT=DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final String LATEST=" OUTER APPLY (SELECT TOP 1 * FROM dbo.RoomDepartureLog h "
            +"WHERE h.BookingDetailID=d.BookingDetailID AND h.DueDate=d.CheckOutDate ORDER BY h.LogID DESC) x ";
    private static final String ACTIVE=" FROM BookingDetail d JOIN Booking b ON b.BookingID=d.BookingID "
            +"LEFT JOIN BookingLateCheckout l ON l.BookingID=b.BookingID AND l.CheckoutDate=d.CheckOutDate "
            +"LEFT JOIN BookingDepartureFollowUp f ON f.BookingID=b.BookingID AND f.CheckoutDate=d.CheckOutDate AND f.ResolvedByExtension=0 "
            +LATEST;
    private static final String OPEN=" b.Status='checked_in' AND d.StayStartedAt IS NOT NULL AND d.StayEndedAt IS NULL "
            +"AND (d.HandedBackAt IS NULL OR x.Finding IN ('waived','vacant_verified')) AND l.HandedOverAt IS NULL AND f.Finding IS NULL "
            +"AND (b.CreatedByUserID IS NOT NULL OR b.OnlineDepositPolicy=1) ";

    static boolean installed(Connection c) throws SQLException {
        return money(c,"SELECT CASE WHEN OBJECT_ID('dbo.RoomDepartureLog','U') IS NULL THEN 0 ELSE 1 END").signum()>0;
    }

    static List<Map<String,Object>> queue(Connection c,boolean review,LocalDateTime now) throws SQLException {
        String sql="SELECT b.BookingID AS id,d.BookingDetailID AS detail,d.RoomNumber AS room,d.CheckOutDate AS due,d.HandedBackAt AS handed,"
            +"b.CreatedByUserID AS creator,b.ContactName AS guest,b.ContactPhone AS phone,l.ApprovedTime AS approved,"
            +"x.Finding AS finding,x.RequestKey AS version,x.Note AS note,x.ObservedLocal AS observed,"
            +"CASE WHEN "+rentalReturnPredicate(true)+" THEN 1 ELSE 0 END AS hasRental,"
            +StayExtensionDAO.LAST_RATE+" AS rate,n.arrival "+ACTIVE
            +" OUTER APPLY (SELECT MIN(z.CheckInDate) arrival FROM BookingDetail z JOIN Booking a ON a.BookingID=z.BookingID "
            +"WHERE z.BookingID<>d.BookingID AND z.CheckInDate>=d.CheckOutDate AND a.Status IN ('confirmed','pending') "
            +"AND (a.Status='confirmed' OR a.HoldExpiresAt>SYSUTCDATETIME() OR a.CreatedByUserID IS NOT NULL "
            +"OR (a.HoldExpiresAt IS NULL AND a.BookingDate>DATEADD(MINUTE,-30,SYSDATETIME()))) "
            +"AND (z.RoomNumber=d.RoomNumber OR ((z.RoomNumber IS NULL OR z.IsProvisionalRoom=1) AND z.RoomTypeID=d.RoomTypeID))) n "
            +"WHERE "+OPEN+"AND d.RoomNumber IS NOT NULL AND d.IsProvisionalRoom=0 AND d.CheckOutDate<=? "+(review?"AND x.Finding='vacant_unknown' ":"")
            +"ORDER BY CASE WHEN n.arrival IS NULL THEN 1 ELSE 0 END,n.arrival,d.CheckOutDate,d.RoomNumber";
        List<Map<String,Object>> result=new ArrayList<>();
        Map<String,Map<String,Object>> byDetail=new HashMap<>();
        for(var r:rows(c,sql,now.toLocalDate())){
            LocalDate date=LocalDate.parse(r.get("due").toString());
            LocalTime limit=r.get("approved")==null?LateCheckoutPolicy.STANDARD:LocalTime.parse(r.get("approved").toString());
            LocalDateTime deadline=date.atTime(limit);
            if(!now.isAfter(deadline)&&!closed((String)r.get("finding"))) continue;
            r.put("label",label((String)r.get("finding")));
            r.put("deadline",deadline.format(FMT));
            r.put("free",LateCheckoutPolicy.FREE_UNTIL);
            r.put("ready",ready((String)r.get("finding")));
            if(r.get("handed")!=null) r.put("label","Chờ quyết toán");
            if(Boolean.TRUE.equals(r.get("ready"))){
                var actual=((Timestamp)r.get("observed")).toLocalDateTime();
                r.put("fee","waived".equals(r.get("finding"))?java.math.BigDecimal.ZERO:
                    LateCheckoutPolicy.overdue((java.math.BigDecimal)r.get("rate"),date,actual));
            }
            r.put("elapsed",elapsed(Duration.between(deadline,now)));
            r.put("key",UUID.randomUUID().toString());
            r.put("history",new ArrayList<Map<String,Object>>());
            if(r.get("arrival")!=null){
                var next=LocalDate.parse(r.get("arrival").toString()).atTime(HotelStayHours.CHECK_IN);
                r.put("next",next.format(FMT));
                r.put("urgent",urgent(now,next));
            }
            if(r.get("observed")!=null) r.put("observed",((Timestamp)r.get("observed")).toLocalDateTime().format(FMT));
            result.add(r);
            byDetail.put(r.get("detail").toString(),r);
        }
        if(!result.isEmpty()) history(c,byDetail);
        return result;
    }

    @SuppressWarnings("unchecked")
    private static void history(Connection c,Map<String,Map<String,Object>> index)throws SQLException {
        String sql="SELECT h.BookingDetailID,h.ActorID,h.RecordedUTC,h.Finding,h.Note,h.ObservedLocal "
                +"FROM dbo.RoomDepartureLog h JOIN BookingDetail d ON d.BookingDetailID=h.BookingDetailID "
                +"WHERE d.StayEndedAt IS NULL AND h.DueDate=d.CheckOutDate ORDER BY h.LogID DESC";
        try(var ps=c.prepareStatement(sql);var rs=ps.executeQuery()){
            while(rs.next()){
                var r=index.get(rs.getString(1));
                if(r==null) continue;
                String at=rs.getTimestamp(3).toLocalDateTime().atOffset(ZoneOffset.UTC)
                        .atZoneSameInstant(ReportPeriod.HOTEL_ZONE).format(FMT);
                String state=rs.getString(4);
                boolean admin="waived".equals(state)||"recheck".equals(state);
                String observed=admin||rs.getTimestamp(6)==null?"":("vacant_verified".equals(state)
                        ?"Bàn giao lúc ":"Kiểm tra phòng trống lúc ")+rs.getTimestamp(6).toLocalDateTime().format(FMT);
                ((List<Map<String,Object>>)r.get("history")).add(Map.of(
                        "at",at,"actor",(admin?"Quản trị viên #":"Nhân viên #")+rs.getInt(2),
                        "label",label(state),"observed",observed,"note",rs.getString(5)));
            }
        }
    }

    static String elapsed(Duration duration) {
        if(duration.toMinutes()<1) return "dưới 1 phút";
        StringJoiner parts=new StringJoiner(" ");
        if(duration.toDays()>0) parts.add(duration.toDays()+" ngày");
        if(duration.toHoursPart()>0) parts.add(duration.toHoursPart()+" giờ");
        if(duration.toMinutesPart()>0) parts.add(duration.toMinutesPart()+" phút");
        return parts.toString();
    }

    static boolean urgent(LocalDateTime now, LocalDateTime next) {
        return !next.isAfter(now.plusMinutes(LateCheckoutPolicy.cleaningMinutes()));
    }

    static boolean validTime(LocalDateTime observed,LocalDateTime start,LocalDate due,LocalDateTime now) {
        return observed!=null&&!observed.isAfter(now)&&!observed.isBefore(start)&&!observed.toLocalDate().isBefore(due);
    }

    static boolean matchesRevision(String version,Map<String,Object> row,LocalDate due) {
        return Objects.equals(version,row.get("RequestKey")) && due.toString().equals(row.get("due").toString());
    }

    static String label(String state) {
        return Map.of("still_in","Khách vẫn ở","unreachable","Chưa liên hệ được","vacant_unknown","Chờ duyệt",
                "vacant_verified","Đã xác minh","waived","Đã miễn phí","recheck","Cần xác minh lại",
                "extended","Đã gia hạn").getOrDefault(Objects.toString(state,""),"Chưa xử lý");
    }

    static boolean ready(String state) {
        return "waived".equals(state)||"vacant_verified".equals(state);
    }

    static boolean closed(String state){
        return Set.of("vacant_verified","waived","vacant_unknown","recheck").contains(Objects.toString(state,""));
    }

    static boolean allowed(String before,String finding){
        if(!Set.of("unreachable","still_in","vacant_unknown","vacant_verified").contains(finding)) return false;
        if("vacant_unknown".equals(before)) return "vacant_verified".equals(finding);
        return !closed(before)||("recheck".equals(before)&&finding.startsWith("vacant_"));
    }

    static void record(Connection c,int id,int detail,int actor,String token,String version,String action,
                       String finding,String reason,LocalDateTime observed,LocalDate due,LocalDateTime now)throws SQLException {
        boolean admin=!"record".equals(action);
        require(money(c,"SELECT COUNT(*) FROM [User] WITH(HOLDLOCK) WHERE UserID=? AND Role=? AND AccountStatus='active'",
                actor,admin?"admin":"staff").signum()==1,"Không có quyền xử lý.");
        require("checked_in".equals(booking(c,id,true).status),"Đơn không còn lưu trú.");
        require(installed(c),"Cần cập nhật room_departure.sql.");
        var data=rows(c,"SELECT d.CheckOutDate AS due,l.ApprovedTime,d.StayStartedAt,x.Finding,x.RequestKey,x.ObservedLocal "
                +ACTIVE+"WHERE "+OPEN+" AND d.HandedBackAt IS NULL AND d.BookingID=? AND d.BookingDetailID=? AND d.RoomNumber IS NOT NULL "
                +"AND d.IsProvisionalRoom=0 AND (b.StayExtensionExpiresAt IS NULL OR b.StayExtensionExpiresAt<=SYSUTCDATETIME())",id,detail);
        require(data.size()==1,"Phòng đã thay đổi hoặc đang giữ gia hạn.");
        var row=data.get(0);
        String before=(String)row.get("Finding");
        if(token.equals(row.get("RequestKey"))) return;
        require(matchesRevision(version,row,due),
                "Hồ sơ đã thay đổi. Tải lại danh sách.");
        LocalTime limit=row.get("ApprovedTime")==null?LateCheckoutPolicy.STANDARD:LocalTime.parse(row.get("ApprovedTime").toString());
        if(admin){
            require("vacant_unknown".equals(before)&&Set.of("waive","recheck").contains(action),"Yêu cầu đã xử lý.");
            finding="waive".equals(action)?"waived":"recheck";
            observed=((Timestamp)row.get("ObservedLocal")).toLocalDateTime();
        }else{
            require(now.isAfter(due.atTime(limit)),"Chưa quá hạn.");
            require(allowed(before,finding),
                    "Phòng đã xác nhận trống.");
            if(finding.startsWith("vacant_")){
                var start=((Timestamp)row.get("StayStartedAt")).toLocalDateTime().atOffset(ZoneOffset.UTC)
                        .atZoneSameInstant(ReportPeriod.HOTEL_ZONE).toLocalDateTime().withSecond(0).withNano(0);
                require(validTime(observed,start,due,now),
                        "Kiểm tra thời gian xác minh.");
                if(closed(before))
                    require(!observed.isAfter(((Timestamp)row.get("ObservedLocal")).toLocalDateTime()),"Giờ bàn giao sau giờ xác nhận trống.");
            } else observed=null;
        }
        execute(c,"INSERT dbo.RoomDepartureLog(BookingDetailID,DueDate,Finding,ObservedLocal,Note,ActorID,RequestKey) VALUES(?,?,?,?,?,?,?)",
                detail,due,finding,observed,note(reason),actor,token);
    }

    static Map<String,Object> current(Connection c,int detail,LocalDate due)throws SQLException{
        if(!installed(c)) return Map.of();
        var list=rows(c,"SELECT TOP 1 Finding,ObservedLocal,RequestKey FROM dbo.RoomDepartureLog WHERE BookingDetailID=? AND DueDate=? ORDER BY LogID DESC",detail,due);
        return list.isEmpty()?Map.of():list.get(0);
    }

    static void guard(Connection c,int id,LocalDate date,Set<Integer> rooms)throws SQLException{
        if(!installed(c)) return;
        for(var row:rows(c,"SELECT d.RoomNumber,x.Finding FROM BookingDetail d "+LATEST
                +"WHERE d.BookingID=? AND d.CheckOutDate=? AND d.StayEndedAt IS NULL AND x.Finding IS NOT NULL",id,date)){
            if(rooms==null||rooms.contains(((Number)row.get("RoomNumber")).intValue()))
                require(!closed((String)row.get("Finding")),"Phòng đã xác nhận trống. Xử lý tại Quá hạn chưa bàn giao.");
        }
    }
}
