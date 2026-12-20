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
    private static final DateTimeFormatter INPUT=DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");
    private static final int REMINDER_MINUTES=30;
    private static final String LATEST=" OUTER APPLY (SELECT TOP 1 * FROM dbo.RoomDepartureLog h "
            +"WHERE h.BookingDetailID=d.BookingDetailID AND h.DueDate=d.CheckOutDate ORDER BY h.LogID DESC) x ";
    private static final String ACTIVE=" FROM BookingDetail d JOIN Booking b ON b.BookingID=d.BookingID "
            +"LEFT JOIN BookingLateCheckout l ON l.BookingID=b.BookingID AND l.CheckoutDate=d.CheckOutDate "
            +"LEFT JOIN BookingDepartureFollowUp f ON f.BookingID=b.BookingID AND f.CheckoutDate=d.CheckOutDate AND f.ResolvedByExtension=0 "
            +LATEST;
    private static final String OPEN=" b.Status='checked_in' AND d.StayStartedAt IS NOT NULL AND d.StayEndedAt IS NULL "
            +"AND (d.HandedBackAt IS NULL OR x.Finding IN ('waived','vacant_verified','vacant_pending','vacant_assessed','vacant_no_basis')) AND l.HandedOverAt IS NULL AND f.Finding IS NULL "
            +"AND (b.CreatedByUserID IS NOT NULL OR b.OnlineDepositPolicy=1) ";
    // Only an independently recorded vacant-room check is an upper bound on the guest's departure.
    private static final String VACANCY_EVIDENCE="EXISTS(SELECT 1 FROM dbo.RoomDepartureLog h WHERE h.BookingDetailID=d.BookingDetailID "
            +"AND h.DueDate=d.CheckOutDate AND h.Finding IN ('vacant_unknown','recheck') AND h.LogID>COALESCE((SELECT MAX(z.LogID) "
            +"FROM dbo.RoomDepartureLog z WHERE z.BookingDetailID=d.BookingDetailID AND z.DueDate=d.CheckOutDate "
            +"AND z.Finding IN ('unreachable','still_in')),0))";

    static boolean installed(Connection c) throws SQLException {
        return money(c,"SELECT CASE WHEN OBJECT_ID('dbo.RoomDepartureLog','U') IS NULL THEN 0 ELSE 1 END").signum()>0;
    }

    static boolean followUpInstalled(Connection c) throws SQLException {
        return money(c,"SELECT CASE WHEN COL_LENGTH('dbo.RoomDepartureLog','AssignedTo') IS NULL THEN 0 ELSE 1 END").signum()>0;
    }

    static List<Map<String,Object>> queue(Connection c,boolean review,LocalDateTime now) throws SQLException {
        boolean roomOperations=RoomOperationsDAO.installed(c);
        boolean inspections=RoomEquipmentDAO.installed(c);
        String sql="SELECT b.BookingID AS id,d.BookingDetailID AS detail,d.RoomNumber AS room,d.CheckOutDate AS due,d.HandedBackAt AS handed,"
            +"b.CreatedByUserID AS creator,b.ContactName AS guest,b.ContactPhone AS phone,l.ApprovedTime AS approved,"
            +"CASE WHEN d.CheckOutDate=(SELECT MIN(z.CheckOutDate) FROM dbo.BookingDetail z WHERE z.BookingID=b.BookingID "
            +"AND z.StayStartedAt IS NOT NULL AND z.StayEndedAt IS NULL AND z.HandedBackAt IS NULL) THEN 1 ELSE 0 END AS lateGroup,"
            +"x.Finding AS finding,x.RequestKey AS version,x.Note AS note,x.ObservedLocal AS observed,"
            +"x.ContactState AS contact,x.RoomState AS roomState,x.CheckedLocal AS checked,x.NextCheckLocal AS nextCheck,"
            +"CASE WHEN "+VACANCY_EVIDENCE+" THEN 1 ELSE 0 END AS vacancyEvidence,"
            +"COALESCE(assignee.DisplayName,lastStaff.DisplayName) AS responsible,"
            +"CASE WHEN EXISTS(SELECT 1 FROM dbo.RoomDepartureLog h WHERE h.BookingDetailID=d.BookingDetailID AND h.DueDate=d.CheckOutDate AND h.Finding='recheck') THEN 1 ELSE 0 END AS recheckUsed,"
            +"b.TotalPrice-COALESCE((SELECT SUM(p.Amount-COALESCE(p.RefundedAmount,0)) FROM dbo.Payment p WHERE p.BookingID=b.BookingID AND p.PaymentStatus='paid'),0) AS balance,"
            +"CASE WHEN b.FolioOwner IS NOT NULL AND b.FolioDue>=? THEN 1 ELSE 0 END AS folioOpen,"
            +(inspections?"CASE WHEN i.CheckedAt IS NOT NULL THEN 1 ELSE 0 END":"1")+" AS inspected,"
            +(roomOperations?"(SELECT TOP 1 t.TaskID FROM dbo.RoomOperationTask t WHERE t.BookingDetailID=d.BookingDetailID AND t.Kind='checkout' AND t.CheckedAt IS NOT NULL)":"CAST(NULL AS int)")+" AS reportTask,"
            +"CASE WHEN "+rentalReturnPredicate(true)+" THEN 1 ELSE 0 END AS hasRental,"
            +StayExtensionDAO.LAST_RATE+" AS rate,n.arrival "+ACTIVE
            +" LEFT JOIN dbo.[User] assignee ON assignee.UserID=x.AssignedTo LEFT JOIN dbo.[User] lastStaff ON lastStaff.UserID=x.ActorID AND lastStaff.Role='staff' "
            +(inspections?" LEFT JOIN dbo.RoomEquipmentInspection i ON i.BookingDetailID=d.BookingDetailID ":"")
            +" OUTER APPLY (SELECT MIN(z.CheckInDate) arrival FROM BookingDetail z JOIN Booking a ON a.BookingID=z.BookingID "
            +"WHERE z.BookingID<>d.BookingID AND z.CheckInDate>=d.CheckOutDate AND a.Status IN ('confirmed','pending') "
            +"AND (a.Status='confirmed' OR a.HoldExpiresAt>SYSUTCDATETIME() OR a.CreatedByUserID IS NOT NULL "
            +"OR (a.HoldExpiresAt IS NULL AND a.BookingDate>DATEADD(MINUTE,-30,SYSDATETIME()))) "
            +"AND (z.RoomNumber=d.RoomNumber OR ((z.RoomNumber IS NULL OR z.IsProvisionalRoom=1) AND z.RoomTypeID=d.RoomTypeID))) n "
            +"WHERE "+OPEN+"AND d.RoomNumber IS NOT NULL AND d.IsProvisionalRoom=0 AND d.CheckOutDate<=? "+(review?"AND x.Finding IN ('vacant_unknown','recheck') ":"")
            +"ORDER BY CASE WHEN n.arrival IS NULL THEN 1 ELSE 0 END,n.arrival,d.CheckOutDate,d.RoomNumber";
        List<Map<String,Object>> result=new ArrayList<>();
        Map<String,Map<String,Object>> byDetail=new HashMap<>();
        for(var r:rows(c,sql,now.toLocalDate(),now.plusMinutes(REMINDER_MINUTES).toLocalDate())){
            LocalDate date=LocalDate.parse(r.get("due").toString());
            LocalTime limit=r.get("approved")==null?LateCheckoutPolicy.STANDARD:LocalTime.parse(r.get("approved").toString());
            LocalDateTime deadline=date.atTime(limit);
            String finding=(String)r.get("finding");
            r.put("note",displayFeeNote((String)r.get("note")));
            if(!withinReminder(now,deadline)&&!closed(finding)) continue;
            boolean upcoming=now.isBefore(deadline);
            r.put("upcoming",upcoming);
            r.put("contact",contactState((String)r.get("contact"),finding));
            r.put("roomState",roomState((String)r.get("roomState"),finding));
            r.put("contactLabel",contactLabel((String)r.get("contact")));
            r.put("roomLabel",roomLabel((String)r.get("roomState")));
            r.put("label",caseLabel(finding,(String)r.get("roomState"),(String)r.get("contact"),upcoming));
            r.put("status",r.get("handed")!=null?"settlement":finding==null?(upcoming?"upcoming":"new"):
                    "vacant_pending".equals(finding)?"vacant_unknown":Set.of("vacant_assessed","vacant_no_basis").contains(Objects.toString(finding,""))?"vacant_verified":
                    "still_in".equals(finding)?"still_in":"unreachable".equals(finding)?("unreachable".equals(r.get("contact"))?"unreachable":"checking"):finding);
            r.put("deadline",deadline.format(FMT));
            r.put("free",LateCheckoutPolicy.FREE_UNTIL);
            r.put("ready",ready(finding));
            r.put("roomOperations",roomOperations);
            boolean inspectionDone=Integer.valueOf(1).equals(r.get("inspected"));
            r.put("inspectionLocked",inspections&&inspectionDone&&closed(finding));
            r.put("inspected",inspectionDone&&(!roomOperations||r.get("reportTask")!=null));
            r.put("canCorrect",r.get("handed")==null&&!Set.of("waived","vacant_pending","vacant_assessed","vacant_no_basis").contains(Objects.toString(finding,"")));
            r.put("feePending","vacant_pending".equals(finding));
            r.put("canLate",date.equals(now.toLocalDate())&&r.get("approved")==null&&Integer.valueOf(1).equals(r.get("lateGroup")));
            r.put("dueToday",date.equals(now.toLocalDate()));
            r.put("nowInput",now.truncatedTo(java.time.temporal.ChronoUnit.SECONDS).format(INPUT));
            r.put("nextDefault",now.plusMinutes(15).withSecond(0).withNano(0).format(INPUT));
            LocalDateTime checked=checkedTime(r.get("checked"),r.get("observed"),finding);
            r.put("checkedLabel",format(checked));
            r.put("checkedInput",checked==null?"":checked.format(INPUT));
            r.put("knownMax",checked!=null&&Integer.valueOf(1).equals(r.get("vacancyEvidence"))?checked.format(INPUT):"");
            LocalDateTime nextCheck=timestamp(r.get("nextCheck"));
            if(r.get("approved")!=null&&nextCheck!=null&&!closed(finding)&&nextCheck.isBefore(deadline.minusMinutes(REMINDER_MINUTES))) {
                nextCheck=deadline.minusMinutes(REMINDER_MINUTES);
            }
            r.put("nextCheckLabel",format(nextCheck));
            r.put("followUpLate",nextCheck!=null&&!nextCheck.isAfter(now));
            if(r.get("handed")!=null) r.put("label","Chờ quyết toán");
            if(Boolean.TRUE.equals(r.get("ready"))){
                var actual=timestamp(r.get("observed"));
                var fee=!"vacant_verified".equals(finding)?java.math.BigDecimal.ZERO:
                    LateCheckoutPolicy.overdue((java.math.BigDecimal)r.get("rate"),date,actual);
                r.put("fee",fee);
                r.put("expectedBalance",((java.math.BigDecimal)r.get("balance")).add(r.get("handed")==null?fee:java.math.BigDecimal.ZERO));
            }
            r.put("elapsed",elapsed(Duration.between(deadline,now)));
            r.put("key",UUID.randomUUID().toString());
            r.put("assessKey",UUID.randomUUID().toString());
            r.put("deferKey",UUID.randomUUID().toString());
            r.put("feeWaiveKey",UUID.randomUUID().toString());
            r.put("noBasisKey",UUID.randomUUID().toString());
            if(review) {
                r.put("verifyKey",UUID.randomUUID().toString());
                r.put("waiveKey",UUID.randomUUID().toString());
                r.put("recheckKey",UUID.randomUUID().toString());
            }
            r.put("history",new ArrayList<Map<String,Object>>());
            if(r.get("arrival")!=null){
                var next=LocalDate.parse(r.get("arrival").toString()).atTime(HotelStayHours.CHECK_IN);
                r.put("next",next.format(FMT));
                r.put("urgent",urgent(now,next));
            }
            r.put("observedInput","vacant_verified".equals(finding)?timestamp(r.get("observed")).format(INPUT):"");
            r.put("observed","vacant_verified".equals(finding)?format(timestamp(r.get("observed"))):"");
            result.add(r);
            byDetail.put(r.get("detail").toString(),r);
        }
        if(review) {
            for(var r:rows(c,"SELECT b.BookingID AS id,d.BookingDetailID AS detail,d.RoomNumber AS room,d.CheckOutDate AS due,"
                    +"b.ContactName AS guest,b.ContactPhone AS phone,b.CreatedByUserID AS creator,"
                    +"x.Finding AS finding,x.RequestKey AS version,x.Note AS note,x.CheckedLocal AS checked,"
                    +"x.NextCheckLocal AS nextCheck,x.ContactState AS contact,x.RoomState AS roomState,"
                    +"u.DisplayName AS responsible,"+StayExtensionDAO.LAST_RATE+" AS rate,"
                    +"b.TotalPrice-COALESCE((SELECT SUM(p.Amount-COALESCE(p.RefundedAmount,0)) FROM Payment p WHERE p.BookingID=b.BookingID AND p.PaymentStatus='paid'),0) AS balance "
                    +"FROM BookingDetail d JOIN Booking b ON b.BookingID=d.BookingID "+LATEST
                    +"LEFT JOIN dbo.[User] u ON u.UserID=x.AssignedTo WHERE x.Finding='vacant_pending'")) {
                r.put("feePending",true);
                r.put("note",displayFeeNote((String)r.get("note")));
                r.put("label","Chờ chốt phụ phí");
                r.put("status","vacant_unknown");
                r.put("deadline",LocalDate.parse(r.get("due").toString()).format(DateTimeFormatter.ofPattern("dd/MM/yyyy")));
                r.put("checkedLabel",format(timestamp(r.get("checked"))));
                r.put("checkedInput",timestamp(r.get("checked")).format(INPUT));
                r.put("free",LateCheckoutPolicy.FREE_UNTIL);
                r.put("nextCheckLabel",format(timestamp(r.get("nextCheck"))));
                r.put("followUpLate",r.get("nextCheck")!=null&&!timestamp(r.get("nextCheck")).isAfter(now));
                r.put("contactLabel",contactLabel(contactState((String)r.get("contact"),"vacant_pending")));
                r.put("roomLabel",roomLabel("vacant"));
                r.put("key",UUID.randomUUID().toString());
                r.put("assessKey",UUID.randomUUID().toString());
                r.put("deferKey",UUID.randomUUID().toString());
                r.put("feeWaiveKey",UUID.randomUUID().toString());
                r.put("noBasisKey",UUID.randomUUID().toString());
                r.put("nowInput",now.format(INPUT));
                r.put("history",new ArrayList<Map<String,Object>>());
                result.add(r);
                byDetail.put(r.get("detail").toString(),r);
            }
        }
        if(!result.isEmpty()) history(c,byDetail);
        result.sort(Comparator.<Map<String,Object>,Boolean>comparing(r->!Boolean.TRUE.equals(r.get("urgent")))
                .thenComparing(r->!Boolean.TRUE.equals(r.get("followUpLate"))));
        return result;
    }

    @SuppressWarnings("unchecked")
    private static void history(Connection c,Map<String,Map<String,Object>> index)throws SQLException {
        String sql="SELECT h.BookingDetailID,h.ActorID,h.RecordedUTC,h.Finding,h.Note,h.ObservedLocal,"
                +"h.ContactState,h.RoomState,h.CheckedLocal,h.NextCheckLocal,u.DisplayName,u.Role "
                +"FROM dbo.RoomDepartureLog h JOIN BookingDetail d ON d.BookingDetailID=h.BookingDetailID "
                +"JOIN dbo.[User] u ON u.UserID=h.ActorID "
                +"WHERE h.DueDate=d.CheckOutDate ORDER BY h.LogID DESC";
        try(var ps=c.prepareStatement(sql);var rs=ps.executeQuery()){
            while(rs.next()){
                var r=index.get(rs.getString(1));
                if(r==null) continue;
                String at=rs.getTimestamp(3).toLocalDateTime().atOffset(ZoneOffset.UTC)
                        .atZoneSameInstant(ReportPeriod.HOTEL_ZONE).format(FMT);
                String state=rs.getString(4);
                String observed="vacant_verified".equals(state)&&rs.getTimestamp(6)!=null?"Bàn giao lúc "+format(timestamp(rs.getTimestamp(6))):"";
                LocalDateTime checked=checkedTime(rs.getTimestamp(9),rs.getTimestamp(6),state);
                ((List<Map<String,Object>>)r.get("history")).add(Map.of(
                        "at",at,"actor",Objects.toString(rs.getString(11),"#"+rs.getInt(2)),
                        "label",caseLabel(state,roomState(rs.getString(8),state),contactState(rs.getString(7),state),false),
                        "observed",observed,"checked",format(checked),"next",format(timestamp(rs.getTimestamp(10))),
                        "contact",contactLabel(contactState(rs.getString(7),state)),"room",roomLabel(roomState(rs.getString(8),state)),"note",displayFeeNote(rs.getString(5))));
            }
        }
    }

    static String displayFeeNote(String note) {
        if(note==null) return "";
        var match=java.util.regex.Pattern.compile("^(Phụ phí theo chính sách |Chốt phụ phí )(\\d+(?:\\.\\d{1,2})?)(đ:)").matcher(note);
        if(!match.find()) return note;
        var format=java.text.NumberFormat.getNumberInstance(Locale.forLanguageTag("vi-VN"));
        format.setMaximumFractionDigits(0);
        return match.group(1)+format.format(new java.math.BigDecimal(match.group(2)))+match.group(3)+note.substring(match.end());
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

    static boolean validTime(LocalDateTime observed,LocalDateTime start,LocalDateTime now) {
        return observed!=null&&!observed.isAfter(now)&&!observed.isBefore(start);
    }

    static boolean validHandover(LocalDateTime observed,LocalDateTime checked,LocalDateTime start,LocalDateTime now) {
        return validTime(observed,start,now)&&validTime(checked,start,now)&&!observed.isAfter(checked);
    }

    static boolean validKnownHandover(LocalDateTime observed,LocalDateTime confirmedVacancy,LocalDateTime start,LocalDateTime now) {
        return validTime(observed,start,now)&&(confirmedVacancy==null||!observed.isAfter(confirmedVacancy));
    }

    static boolean withinReminder(LocalDateTime now, LocalDateTime deadline) {
        return !now.isBefore(deadline.minusMinutes(REMINDER_MINUTES));
    }

    private static LocalDateTime timestamp(Object value) {
        return value==null?null:((Timestamp)value).toLocalDateTime();
    }

    private static String format(LocalDateTime time) {
        return time==null?"":time.format(FMT);
    }

    private static LocalDateTime checkedTime(Object checked,Object observed,String finding) {
        if(checked!=null) return timestamp(checked);
        return Set.of("vacant_unknown","recheck","waived","vacant_pending","vacant_assessed","vacant_no_basis").contains(Objects.toString(finding,""))?timestamp(observed):null;
    }

    private static String contactState(String value,String finding) {
        return value!=null?value:"unreachable".equals(finding)?"unreachable":"not_contacted";
    }

    private static String roomState(String value,String finding) {
        return value!=null?value:closed(finding)?"vacant":"still_in".equals(finding)?"occupied":"unchecked";
    }

    private static String contactLabel(String state) {
        return Map.of("not_contacted","Chưa liên hệ","contacted","Đã liên hệ","unreachable","Chưa liên hệ được").get(state);
    }

    private static String roomLabel(String state) {
        return Map.of("unchecked","Chưa kiểm tra","occupied","Khách vẫn sử dụng phòng","belongings","Còn hành lý / dấu hiệu sử dụng","vacant","Đã xác nhận khách rời phòng").get(state);
    }

    private static String caseLabel(String finding,String room,String contact,boolean upcoming) {
        if(finding==null) return upcoming?"Sắp đến hạn":"Chưa xử lý";
        if("still_in".equals(finding)) return "belongings".equals(room)?"Còn hành lý":"Khách vẫn ở";
        if("unreachable".equals(finding)) return "unreachable".equals(contact)?"Chưa liên hệ được":"Chờ kiểm tra phòng";
        return label(finding);
    }

    static boolean matchesRevision(String version,Map<String,Object> row,LocalDate due) {
        return Objects.equals(version,row.get("RequestKey")) && due.toString().equals(row.get("due").toString());
    }

    static String label(String state) {
        return Map.of("still_in","Khách vẫn ở","unreachable","Chưa xác minh được","vacant_unknown","Khách rời không báo · Chờ xử lý phí",
                "vacant_verified","Đã xác minh","waived","Đã miễn phí","recheck","Cần xác minh lại",
                "extended","Đã gia hạn","vacant_pending","Chờ chốt phụ phí","vacant_assessed","Đã xử lý phụ phí",
                "vacant_no_basis","Kết thúc xác minh · Không đủ căn cứ tính phí").getOrDefault(Objects.toString(state,""),"Chưa xử lý");
    }

    static boolean ready(String state) {
        return Set.of("waived","vacant_verified","vacant_pending","vacant_assessed","vacant_no_basis").contains(Objects.toString(state,""));
    }

    static boolean closed(String state){
        return Set.of("vacant_verified","waived","vacant_unknown","recheck","vacant_pending","vacant_assessed","vacant_no_basis").contains(Objects.toString(state,""));
    }

    static boolean allowed(String before,String finding,boolean inspected){
        if(!Set.of("unreachable","still_in","vacant_unknown","vacant_verified").contains(finding)) return false;
        if(Set.of("waived","vacant_pending","vacant_assessed","vacant_no_basis").contains(Objects.toString(before,""))) return false;
        return !inspected || !closed(before) || finding.startsWith("vacant_");
    }

    static void record(Connection c,int id,int detail,int actor,String token,String version,String action,
                       String finding,String reason,LocalDateTime observed,LocalDate due,LocalDateTime now,
                       String contact,String room,LocalDateTime checked,LocalDateTime nextCheck)throws SQLException {
        boolean admin=!"record".equals(action);
        require(money(c,"SELECT COUNT(*) FROM [User] WITH(HOLDLOCK) WHERE UserID=? AND Role=? AND AccountStatus='active'",
                actor,admin?"admin":"staff").signum()==1,"Không có quyền xử lý.");
        require("checked_in".equals(booking(c,id,true).status),"Đơn không còn lưu trú.");
        require(followUpInstalled(c),"Cần cập nhật room_departure_follow_up_v2.sql.");
        var data=rows(c,"SELECT d.CheckOutDate AS due,l.ApprovedTime,d.StayStartedAt,x.Finding,x.RequestKey,x.ObservedLocal,"
                +"x.ContactState,x.RoomState,x.CheckedLocal,COALESCE(x.AssignedTo,CASE WHEN u.Role='staff' THEN x.ActorID END) AS AssignedTo,"
                +"CASE WHEN "+VACANCY_EVIDENCE+" THEN 1 ELSE 0 END AS VacancyEvidence "
                +ACTIVE+" LEFT JOIN dbo.[User] u ON u.UserID=x.ActorID "
                +"WHERE "+OPEN+" AND d.HandedBackAt IS NULL AND d.BookingID=? AND d.BookingDetailID=? AND d.RoomNumber IS NOT NULL "
                +"AND d.IsProvisionalRoom=0 AND (b.StayExtensionExpiresAt IS NULL OR b.StayExtensionExpiresAt<=SYSUTCDATETIME())",id,detail);
        require(data.size()==1,"Phòng đã thay đổi hoặc đang giữ gia hạn.");
        var row=data.get(0);
        String before=(String)row.get("Finding");
        if(token.equals(row.get("RequestKey"))) return;
        require(matchesRevision(version,row,due),
                "Hồ sơ đã thay đổi. Tải lại danh sách.");
        LocalTime limit=row.get("ApprovedTime")==null?LateCheckoutPolicy.STANDARD:LocalTime.parse(row.get("ApprovedTime").toString());
        LocalDateTime start=timestamp(row.get("StayStartedAt")).atOffset(ZoneOffset.UTC)
                .atZoneSameInstant(ReportPeriod.HOTEL_ZONE).toLocalDateTime();
        LocalDateTime previousCheck=checkedTime(row.get("CheckedLocal"),row.get("ObservedLocal"),before);
        Integer assigned=actor;
        if(admin){
            require(Set.of("vacant_unknown","recheck").contains(Objects.toString(before,""))&&Set.of("waive","recheck","verify").contains(action),"Yêu cầu đã xử lý.");
            contact=contactState((String)row.get("ContactState"),before);
            room="vacant";
            checked=previousCheck;
            assigned=(Integer)row.get("AssignedTo");
            if("recheck".equals(action)) {
                require(money(c,"SELECT COUNT(*) FROM dbo.RoomDepartureLog WHERE BookingDetailID=? AND DueDate=? AND Finding='recheck'",detail,due).signum()==0,
                        "Đã yêu cầu xác minh lại. Hãy chốt quyết định phụ phí hoặc nhận theo dõi ngoại lệ.");
                require(validFollowUp(nextCheck,now),"Chọn hạn xác minh lại trong 24 giờ tới.");
                finding="recheck";
                observed=checked;
            } else if("verify".equals(action)) {
                require(validHandover(observed,checked,start,now),"Giờ bàn giao phải từ lúc nhận phòng đến lúc xác nhận phòng trống.");
                finding="vacant_verified";
                nextCheck=null;
            } else {
                finding="waived";
                observed=checked; // Operational room recovery time, not a verified guest departure.
                nextCheck=null;
            }
        }else{
            require(withinReminder(now,due.atTime(limit))||closed(before),"Chưa đến thời điểm theo dõi bàn giao.");
            require(Set.of("not_contacted","contacted","unreachable").contains(contact),"Chọn tình trạng liên hệ khách.");
            require(Set.of("unchecked","occupied","belongings","vacant").contains(room),"Chọn tình trạng thực tế của phòng.");
            if(!"vacant".equals(room)) finding="unchecked".equals(room)?"unreachable":"still_in";
            else require(Set.of("vacant_unknown","vacant_verified").contains(finding),"Xác định có biết giờ bàn giao không.");
            boolean inspected=RoomEquipmentDAO.installed(c)&&money(c,"SELECT COUNT(*) FROM dbo.RoomEquipmentInspection WHERE BookingDetailID=? AND CheckedAt IS NOT NULL",detail).signum()>0;
            require(allowed(before,finding,inspected),"Đã chốt kiểm tra bàn giao hoặc miễn phụ phí. Không thể thay đổi tình trạng sử dụng phòng.");
            if("vacant_verified".equals(finding)) {
                if(Integer.valueOf(1).equals(row.get("VacancyEvidence"))) checked=previousCheck;
                require(validHandover(observed,checked,start,now),"Giờ bàn giao phải từ lúc nhận phòng đến lúc kiểm tra, thu hồi phòng.");
                require(validTime(observed,start,now),"Giờ bàn giao phải từ lúc nhận phòng đến hiện tại.");
                require(validKnownHandover(observed,checked,start,now),"Giờ bàn giao không thể sau lần đã xác nhận thu hồi phòng trước đó.");
                nextCheck=null;
            } else {
                if("unchecked".equals(room)) checked=null;
                else require(validTime(checked,start,now),"Giờ kiểm tra phải từ lúc nhận phòng đến hiện tại.");
                if("vacant_unknown".equals(finding)&&Integer.valueOf(1).equals(row.get("VacancyEvidence"))&&previousCheck!=null) {
                    require(!checked.isAfter(previousCheck),"Giờ kiểm tra không thể sau lần đã xác nhận thu hồi phòng trước đó.");
                }
                observed="vacant_unknown".equals(finding)?checked:null;
                require(validFollowUp(nextCheck,now),"Chọn thời điểm theo dõi tiếp trong 24 giờ tới.");
            }
        }
        execute(c,"INSERT dbo.RoomDepartureLog(BookingDetailID,DueDate,Finding,ObservedLocal,Note,ActorID,RequestKey,ContactState,RoomState,CheckedLocal,NextCheckLocal,AssignedTo) VALUES(?,?,?,?,?,?,?,?,?,?,?,?)",
                detail,due,finding,observed,note(reason),actor,token,contact,room,checked,nextCheck,assigned);
    }

    static boolean validFollowUp(LocalDateTime next,LocalDateTime now) {
        return next!=null&&next.isAfter(now)&&!next.isAfter(now.plusHours(24));
    }

    // Financial review is separate from room recovery. Never fabricate a guest departure time.
    static void reviewFee(Connection c,int id,int detail,int admin,String token,String version,String action,
            String reason,java.math.BigDecimal quotedFee,LocalDate due,LocalDateTime next,LocalDateTime now,
            String feeBasis,LocalDateTime feeObserved,LocalDate feeDay)throws SQLException {
        require(money(c,"SELECT COUNT(*) FROM [User] WHERE UserID=? AND Role='admin' AND AccountStatus='active'",admin).signum()==1,
                "Chỉ Admin được xử lý ngoại lệ phụ phí.");
        require(money(c,"SELECT COUNT(*) FROM sys.check_constraints WHERE parent_object_id=OBJECT_ID('dbo.RoomDepartureLog') AND definition LIKE '%vacant_pending%'").signum()>0,
                "Cần chạy room_departure_fee_review.sql trước khi xử lý ngoại lệ phụ phí.");
        BookingRow booking=booking(c,id,true);
        require(Set.of("checked_in","checked_out").contains(booking.status),"Hồ sơ không còn chờ xử lý.");
        var data=rows(c,"SELECT d.CheckOutDate AS due,d.StayStartedAt,"+StayExtensionDAO.LAST_RATE+" AS Rate,x.* FROM BookingDetail d "+LATEST
                +"WHERE d.BookingID=? AND d.BookingDetailID=?",id,detail);
        require(data.size()==1,"Không tìm thấy phòng thuộc đơn.");
        var row=data.get(0);
        if(token.equals(row.get("RequestKey"))) return;
        require(matchesRevision(version,row,due),"Hồ sơ đã thay đổi. Tải lại danh sách.");
        require(Set.of("vacant_unknown","recheck","vacant_pending").contains(Objects.toString(row.get("Finding"),"")),
                "Ngoại lệ đã được xử lý.");
        String basis=note(reason);
        LocalDateTime recovered=checkedTime(row.get("CheckedLocal"),row.get("ObservedLocal"),(String)row.get("Finding"));
        require(recovered!=null,"Thiếu thời điểm xác nhận thu hồi phòng.");
        String state;
        java.math.BigDecimal amount=java.math.BigDecimal.ZERO;
        if("fee_no_basis".equals(action)) {
            require(money(c,"SELECT COUNT(*) FROM sys.check_constraints WHERE parent_object_id=OBJECT_ID('dbo.RoomDepartureLog') AND definition LIKE '%vacant_no_basis%'").signum()>0,
                    "Chạy lại room_departure_fee_review.sql bản mới để bổ sung trạng thái kết thúc xác minh.");
            state="vacant_no_basis";
            next=null;
            basis="Kết thúc xác minh — không đủ căn cứ phát sinh phụ phí (không phải miễn phí): "+basis;
        } else if("fee_defer".equals(action)) {
            require(validFollowUp(next,now),"Chọn hạn xử lý phụ phí trong 24 giờ tới.");
            String tracking="Chờ xử lý phụ phí dòng phòng #"+detail+" · "+basis;
            // Preserve an existing financial owner and a later deadline on the shared folio.
            execute(c,"UPDATE Booking SET FolioOwner=COALESCE(FolioOwner,?),FolioDue=CASE WHEN FolioDue>? THEN FolioDue ELSE ? END,"
                    +"FolioReason=COALESCE(FolioReason,?) WHERE BookingID=?",admin,next.toLocalDate(),next.toLocalDate(),tracking.substring(0,Math.min(300,tracking.length())),id);
            state="vacant_pending";
        } else {
            require("fee_assess".equals(action)||"fee_waive".equals(action),"Chọn quyết định phụ phí.");
            if("fee_assess".equals(action)) {
                LocalDateTime start=timestamp(row.get("StayStartedAt")).atOffset(ZoneOffset.UTC)
                        .atZoneSameInstant(ReportPeriod.HOTEL_ZONE).toLocalDateTime();
                amount=DepartureFeePolicy.calculate((java.math.BigDecimal)row.get("Rate"),due,start,recovered,now,feeBasis,feeObserved,feeDay);
                DepartureFeePolicy.checkQuote(amount,quotedFee);
                basis="Giờ bàn giao có căn cứ "+format(feeObserved)+" · "+basis;
            }
            if(amount.signum()>0) {
                require(StayChargeDAO.installed(c),"Chưa cài đặt khoản phát sinh lưu trú.");
                execute(c,"INSERT StayCharge(BookingID,BookingDetailID,Kind,Status,Title,Quantity,UnitPrice,Amount,CreatedBy,RequestKey,PostedAfterCheckout) "
                        +"VALUES(?,?,'service','posted',?,1,?,?,?,?,?)",id,detail,"Phụ phí trả muộn theo chính sách · "+basis.substring(0,Math.min(100,basis.length())),
                        amount,amount,admin,token,"checked_out".equals(booking.status));
                execute(c,"UPDATE Booking SET TotalPrice=TotalPrice+? WHERE BookingID=?",amount,id);
            }
            state="vacant_assessed";
            next=null;
            basis=("fee_waive".equals(action)?"Miễn phụ phí theo quyết định: ":"Phụ phí theo chính sách "+amount.toPlainString()+"đ: ")+basis;
        }
        execute(c,"INSERT dbo.RoomDepartureLog(BookingDetailID,DueDate,Finding,ObservedLocal,Note,ActorID,RequestKey,ContactState,RoomState,CheckedLocal,NextCheckLocal,AssignedTo) VALUES(?,?,?,?,?,?,?,?,?,?,?,?)",
                detail,due,state,recovered,basis.substring(0,Math.min(500,basis.length())),admin,token,row.get("ContactState"),"vacant",recovered,next,admin);
        event(c,id,admin,token,"departure_fee_review",basis.substring(0,Math.min(500,basis.length())),"fee_defer".equals(action)?java.math.BigDecimal.ZERO:amount);
    }

    static boolean hasPendingFee(Connection c,int id)throws SQLException {
        return installed(c)&&money(c,"SELECT COUNT(*) FROM BookingDetail d "+LATEST
                +"WHERE d.BookingID=? AND x.Finding IN ('vacant_unknown','recheck','vacant_pending')",id).signum()>0;
    }

    static Map<String,Object> current(Connection c,int detail,LocalDate due)throws SQLException{
        if(!installed(c)) return Map.of();
        var list=rows(c,"SELECT TOP 1 Finding,ObservedLocal,RequestKey FROM dbo.RoomDepartureLog WHERE BookingDetailID=? AND DueDate=? ORDER BY LogID DESC",detail,due);
        return list.isEmpty()?Map.of():list.get(0);
    }

    static Map<Integer,Map<String,Object>> checkoutStates(Connection c,int id)throws SQLException {
        if(!followUpInstalled(c)) return Map.of();
        Map<Integer,Map<String,Object>> result=new LinkedHashMap<>();
        for(var row:rows(c,"SELECT d.BookingDetailID,d.CheckOutDate,d.HandedBackAt,x.Finding,x.ObservedLocal,"+StayExtensionDAO.LAST_RATE+" AS Rate "+ACTIVE+"WHERE "+OPEN+" AND d.BookingID=? "
                +"AND x.Finding IN ('vacant_verified','vacant_unknown','recheck','waived','vacant_pending','vacant_assessed','vacant_no_basis')",id)) {
            String finding=(String)row.get("Finding");
            java.math.BigDecimal fee="vacant_verified".equals(finding)&&row.get("HandedBackAt")==null
                    ?LateCheckoutPolicy.overdue((java.math.BigDecimal)row.get("Rate"),LocalDate.parse(row.get("CheckOutDate").toString()),timestamp(row.get("ObservedLocal")))
                    :java.math.BigDecimal.ZERO;
            result.put((Integer)row.get("BookingDetailID"),Map.of("finding",finding,"ready",ready(finding),"fee",fee));
        }
        return result;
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
