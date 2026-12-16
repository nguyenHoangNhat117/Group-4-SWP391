package dao;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import util.GuestPricingPolicy;
import util.ReportPeriod;
import static dao.OfflineOperationsDAO.*;

/** Recalculate under the booking lock. Preview rolls back room assignments as well. */
public final class GuestFees {
    private GuestFees() {}
    public static final class Preview extends IllegalArgumentException {
        public final String fingerprint;
        public final Map<String,Object> receipt;
        Preview(String text, String fingerprint, List<Fee> fees, Map<Integer,OnlineArrivalParty> parties,
                BigDecimal total, BigDecimal applied) {
            super(text);
            this.fingerprint = fingerprint;
            List<Map<String,Object>> lines = new ArrayList<>();
            for (Fee fee : fees) {
                OnlineArrivalParty party = parties.get(fee.detail);
                lines.add(Map.of("room", fee.room, "adults", party.getAdults(), "children", party.getChildren(),
                        "infants", party.getInfants(), "from", fee.from.format(LateCheckoutSchedule.DATE),
                        "to", fee.to.format(LateCheckoutSchedule.DATE), "nights", fee.to.toEpochDay()-fee.from.toEpochDay(),
                        "rate", fee.rate, "amount", fee.amount()));
            }
            receipt = Map.of("lines", lines, "total", total, "applied", applied, "signature", fingerprint);
        }
    }
    private static int number(Map<String,Object> row,String name) {
        return row.get(name)==null ? 0 : ((Number)row.get(name)).intValue();
    }
    private static LocalDate date(Map<String,Object> row,String key) {
        return LocalDate.parse(row.get(key).toString());
    }
    private static String field(Map<String,String[]> form,String name) {
        String[] values=form.get(name);
        return values==null || values.length!=1 ? "" : values[0].trim();
    }
    private static final String ACTIVE = " AND NOT EXISTS(SELECT 1 FROM StayCharge a JOIN OfflineBookingEvent e ON e.RequestKey=a.RequestKey WHERE a.OriginalChargeID=s.ChargeID AND e.Action='extension_cancel')";
    private static final class Fee {
        final int detail,room;
        final Integer extension;
        final LocalDate from,to;
        final BigDecimal rate;
        Fee(int detail,Integer extension,LocalDate from,LocalDate to,BigDecimal rate,int room) {
            this.detail=detail; this.extension=extension; this.from=from; this.to=to; this.rate=rate; this.room=room;
        }
        public String toString(){return detail+":"+extension+":"+from+":"+to+":"+rate;}
        BigDecimal amount(){return rate.multiply(BigDecimal.valueOf(to.toEpochDay()-from.toEpochDay()));}
    }
    // A transfer redistributes the original entitlement only. Actual counts and
    // the original reservation remain independent, including guests arriving later.
    private static final class Allocation {
        final int id;
        final int[] booked, actual, assigned;
        int included;
        Allocation(int id, Map<String,Object> d, OnlineArrivalParty party) {
            this.id=id;
            booked=new int[]{number(d,"BookedAdults"),number(d,"BookedChildren")};
            assigned=booked.clone();
            actual=new int[]{party.getAdults(),party.getChildren()};
            included=number(d,"BookedIncludedAdults");
        }
    }

    private static void allocate(Connection c,Map<Integer,Map<String,Object>> details,
                                 Map<Integer,OnlineArrivalParty> parties) throws SQLException {
        Map<List<?>,List<Allocation>> groups=new LinkedHashMap<>();
        for(int id:new TreeSet<>(parties.keySet())){
            var d=details.get(id);
            if(number(d,"BookedIncludedAdults")<1 || parties.get(id).total()==0) continue;
            BigDecimal base=decimal(d,"PricePerNight").subtract(decimal(d,"AdultFee"))
                    .subtract(decimal(d,"ChildSurchargePerNight"));
            var key=Arrays.asList(d.get("RoomTypeID"),d.get("CheckInDate"),d.get("CheckOutDate"),
                    base.stripTrailingZeros());
            groups.computeIfAbsent(key,k->new ArrayList<>()).add(new Allocation(id,d,parties.get(id)));
        }
        List<List<Allocation>> compatible=new ArrayList<>();
        for(var rooms:groups.values()){
            // Đơn mới lưu số người lớn đăng ký từng phòng, nên 1 và 2 suất vẫn cùng chính sách.
            if(rooms.stream().allMatch(a -> a.included==a.booked[0])){
                compatible.add(rooms);
            } else {
                // Đơn cũ dùng số suất tiêu chuẩn cố định. Giữ cách tách nhóm cũ.
                Map<Integer,List<Allocation>> byStandard=new LinkedHashMap<>();
                for(Allocation a:rooms) byStandard.computeIfAbsent(a.included,k->new ArrayList<>()).add(a);
                compatible.addAll(byStandard.values());
            }
        }
        for(var group:compatible){
            if(group.size()<2) continue;
            // Match booked guests by age. Extra arrivals beyond the original group
            // receive no transferred entitlement. Infants have a separate hard limit.
            for(int age=0;age<2;age++){
                for(Allocation target:group){
                    for(Allocation source:group){
                        int missing=target.actual[age]-target.assigned[age];
                        if(missing<=0) break;
                        int moved=Math.min(missing,source.assigned[age]-source.actual[age]);
                        if(moved<=0) continue;
                        source.assigned[age]-=moved;
                        target.assigned[age]+=moved;
                        // A child never transfers a registered adult entitlement.
                        int slots = age == 0 ? Math.min(moved, Math.min(source.included - source.assigned[0],
                                target.assigned[0] - target.included)) : 0;
                        if(slots>0){
                            source.included-=slots;
                            target.included+=slots;
                        }
                    }
                }
            }
            for(Allocation a:group){
                var d=details.get(a.id);
                if(Arrays.equals(a.booked,a.assigned) && a.included==number(d,"BookedIncludedAdults")) continue;
                BigDecimal base=decimal(d,"PricePerNight").subtract(decimal(d,"AdultFee")).subtract(decimal(d,"ChildSurchargePerNight"));
                BigDecimal fee=GuestPricingPolicy.fee(base,a.included,a.assigned[0],a.assigned[1]);
                require(execute(c,"UPDATE BookingDetail SET AllocatedFee=?,AllocatedIncluded=? WHERE BookingDetailID=?",
                        fee,a.included,a.id)==1,"Phân bổ phòng đã thay đổi. Vui lòng tải lại.");
                d.put("AllocatedIncluded",a.included);
                d.put("AllocatedFee",fee);
            }
        }
    }

    // The extension quote already includes the guests continuing at confirmation.
    // Later departures consume non-continuing guests first, then continuing guests.
    private static int continuing(Map<String,Object> period, List<Map<String,Object>> changes,
            LocalDate day, String group, int actual, int requested, int available) {
        if (period.get("Guest"+group)==null) return available;
        int cutoff=number(period,"ConfirmedChange");
        int current=actual;
        for(var change:changes)
            if(number(change,"ChangeID")>cutoff) current-=number(change,group);
        int count=number(period,"Guest"+group);
        for(var change:changes){
            if(number(change,"ChangeID")<=cutoff) continue;
            int delta=number(change,group);
            current+=delta;
            if(delta<0) count=Math.min(count,current);
            else if(!day.isBefore(date(change,"EffectiveFrom")) && day.isBefore(date(change,"ExpectedDeparture")))
                count+=delta;
        }
        return Math.min(available,count+Math.max(0,requested-actual));
    }

    // Each age group can split across dates. Unassigned additions stay until checkout.
    private static NavigableMap<LocalDate,int[]> departures(Map<String,String[]> form, int detail,
            LocalDate start, LocalDate due, LocalDate defaultEnd, int[] remainder) {
        NavigableMap<LocalDate,int[]> groups = new TreeMap<>();
        String[] ages = {"adults","children","infants"};
        for (int i=0;i<ages.length;i++) {
            String key = detail+"-"+ages[i];
            String[] dates = form.get("departOn-"+key), counts = form.get("departCount-"+key);
            if (dates==null && counts==null) continue;
            require(defaultEnd.equals(due) && dates!=null && counts!=null && dates.length==counts.length
                    && dates.length<=remainder[i],"Kiểm tra số khách rời riêng.");
            for (int j=0;j<dates.length;j++) {
                require(counts[j].matches("[1-9][0-9]{0,3}"),"Số khách rời riêng không hợp lệ.");
                int count=Integer.parseInt(counts[j]);
                require(count<=remainder[i],"Số khách rời riêng vượt số khách bổ sung.");
                LocalDate until;
                try { until=LocalDate.parse(dates[j]); }
                catch(java.time.DateTimeException ex){ throw new IllegalArgumentException("Ngày rời không hợp lệ."); }
                require(until.isAfter(start) && !until.isBefore(ReportPeriod.today()) && !until.isAfter(due),
                        "Ngày rời phải nằm trong kỳ lưu trú.");
                groups.computeIfAbsent(until,k->new int[3])[i]+=count;
                remainder[i]-=count;
            }
        }
        if (groups.isEmpty() || Arrays.stream(remainder).anyMatch(n->n!=0)) {
            int[] rest=groups.computeIfAbsent(defaultEnd,k->new int[3]);
            for(int i=0;i<3;i++) rest[i]+=remainder[i];
        }
        return groups;
    }

    static BigDecimal post(Connection c,int id,int actor,OnlineStayArrivals.Update update,Map<String,String[]> form,boolean checkIn) throws SQLException {
        List<Fee> fees=new ArrayList<>();
        StringBuilder summary=new StringBuilder();
        Map<Integer,Map<String,Object>> details=new TreeMap<>();
        for(var row:rows(c,"SELECT d.*,t.Capacity FROM BookingDetail d WITH(UPDLOCK,HOLDLOCK) JOIN RoomType t ON t.RoomTypeID=d.RoomTypeID WHERE d.BookingID=?",id))
            details.put(number(row,"BookingDetailID"),row);
        if(checkIn) allocate(c,details,update.parties);
        for(var entry:update.parties.entrySet()){
            int detail=entry.getKey();
            var p=entry.getValue();
            var d=details.get(detail);
            if(p.total()==0 && checkIn) continue;
            require(d.get("HandedBackAt")==null && d.get("StayEndedAt")==null,"Phòng đã bàn giao.");
            int room=number(d,"RoomNumber");
            LocalDate start=GuestPricingPolicy.night(LocalDateTime.now(ReportPeriod.HOTEL_ZONE),date(d,"CheckInDate"));
            LocalDate due=date(d,"CheckOutDate"), end=due;
            String input=field(form,"guestUntil-"+detail);
            if(!input.isEmpty()){
                try {end=LocalDate.parse(input);}catch(java.time.DateTimeException ex){throw new IllegalArgumentException("Ngày rời không hợp lệ.");}
                require(!end.isAfter(due) && end.isAfter(start) && !end.isBefore(ReportPeriod.today()),"Ngày rời phải nằm trong kỳ lưu trú.");
            }
            boolean leaving="leave".equals(field(form,"guestMode"));
            if(leaving) require(!checkIn && p.getAdults()<=number(d,"ActualAdults") && p.getChildren()<=number(d,"ActualChildren")
                && p.getInfants()<=number(d,"ActualInfants") && p.getAdults()>0,"Chỉ giảm số khách. Nếu cả phòng rời, chọn Trả phòng.");
            int[] deltaCounts={p.getAdults()-number(d,"ActualAdults"),p.getChildren()-number(d,"ActualChildren"),
                    p.getInfants()-number(d,"ActualInfants")};
            var groups=departures(checkIn ? Collections.emptyMap() : form,detail,start,due,end,deltaCounts);
            end=groups.lastKey();
            summary.append("Phòng #").append(room).append(" · ").append(p.description()).append(" · đến ").append(end.format(LateCheckoutSchedule.DATE)).append("\n");
            if(groups.size()>1) groups.forEach((until,n)->summary.append(until.format(LateCheckoutSchedule.DATE))
                    .append(" · ").append(new OnlineArrivalParty(n[0],n[1],n[2]).description()).append("\n"));
            var periods=rows(c,"SELECT s.*, (SELECT MAX(g.ChangeID) FROM GuestStayChange g WHERE g.BookingDetailID=s.BookingDetailID AND g.RecordedAt<=s.CreatedAt) AS ConfirmedChange"
                    +" FROM StayCharge s WITH(UPDLOCK,HOLDLOCK) WHERE s.BookingDetailID=? AND s.Kind='extension'"+ACTIVE+" ORDER BY s.ChargeID DESC",detail);
            var previous=rows(c,"SELECT s.GuestFrom,s.GuestTo,s.UnitPrice,s.GuestExtensionID FROM StayCharge s WHERE s.BookingDetailID=? AND s.Kind='extra_guest'",detail);
            var shortStays=new TreeMap<LocalDate,int[]>();
            var changes=rows(c,"SELECT ChangeID,EffectiveFrom,ExpectedDeparture,Adults,Children,ShortStay FROM GuestStayChange WHERE BookingDetailID=? ORDER BY ChangeID",detail);
            for(var change:changes){
                LocalDate until=date(change,"ExpectedDeparture");
                boolean limited=Boolean.TRUE.equals(change.get("ShortStay"));
                for(int i=0;i<2;i++){
                    int delta=number(change,i==0?"Adults":"Children");
                    if(delta>0 && limited) shortStays.computeIfAbsent(until,k->new int[2])[i]+=delta;
                    // With aggregate counts, departures consume the earliest scheduled group first.
                    for(int[] group:shortStays.values()){
                        if(delta>=0) break;
                        int departed=Math.min(-delta,group[i]);
                        group[i]-=departed;
                        delta+=departed;
                    }
                }
            }
            BigDecimal paid=decimal(d,"ChildSurchargePerNight").add(decimal(d,"AdultFee"));
            BigDecimal base=decimal(d,"PricePerNight").subtract(paid);
            int included=number(d,"BookedIncludedAdults");
            if(included==0) included=number(d,"Capacity");
            BigDecimal covered;
            if (d.get("AllocatedIncluded") != null) {
                included=number(d,"AllocatedIncluded");
                covered=decimal(d,"AllocatedFee");
            } else {
                covered=paid.max(GuestPricingPolicy.fee(base,included,number(d,"BookedAdults"),number(d,"BookedChildren")))
                        .max(decimal(d,"AllocatedFee"));
            }
            for(LocalDate day=start; !leaving && day.isBefore(end); day=day.plusDays(1)){
                int requestedAdults=p.getAdults(), requestedKids=p.getChildren();
                for(int[] departed:groups.headMap(day,true).values()){
                    requestedAdults-=departed[0];
                    requestedKids-=departed[1];
                }
                int adults=requestedAdults, kids=requestedKids;
                for(int[] group:shortStays.headMap(day,true).values()){
                    adults-=group[0];
                    kids-=group[1];
                }
                require(adults>0 && kids>=0,"Đối chiếu nhóm khách đã đến hạn rời trước khi cập nhật.");
                BigDecimal need=GuestPricingPolicy.fee(base,included,adults,kids), existing=covered;
                Integer extension=null;
                for(var period:periods){
                    if(day.isBefore(date(period,"ExtensionFrom")) || !day.isBefore(date(period,"ExtensionTo"))) continue;
                    if(period.get("GuestBase")==null){
                        require(adults<=number(d,"BookedAdults") && kids<=number(d,"BookedChildren"),
                            "Kỳ gia hạn cũ thiếu giá khách. Vui lòng đối chiếu bảng kê.");
                        existing=need;
                        break;
                    }
                    extension=number(period,"ChargeID");
                    BigDecimal price=decimal(period,"GuestBase");
                    int stayingAdults=continuing(period,changes,day,"Adults",number(d,"ActualAdults"),requestedAdults,adults);
                    int stayingKids=continuing(period,changes,day,"Children",number(d,"ActualChildren"),requestedKids,kids);
                    need=GuestPricingPolicy.fee(price,number(period,"GuestIncluded"),stayingAdults,stayingKids);
                    existing=decimal(period,"UnitPrice").subtract(price);
                    break;
                }
                for(var line:previous)
                    if(Objects.equals(extension,line.get("GuestExtensionID")) && !day.isBefore(date(line,"GuestFrom")) && day.isBefore(date(line,"GuestTo")))
                        existing=existing.add(decimal(line,"UnitPrice"));
                BigDecimal rate=need.subtract(existing);
                if(rate.signum()<=0) continue;
                LocalDate from=day;
                if(!fees.isEmpty()){
                    Fee last=fees.get(fees.size()-1);
                    if(last.detail==detail && Objects.equals(last.extension,extension) && last.to.equals(day) && last.rate.compareTo(rate)==0)
                        from=fees.remove(fees.size()-1).from;
                }
                fees.add(new Fee(detail,extension,from,day.plusDays(1),rate,room));
            }
            for(var group:groups.entrySet()){
                LocalDate until=group.getKey();
                int[] n=group.getValue();
                execute(c,"INSERT GuestStayChange(BookingDetailID,EffectiveFrom,ExpectedDeparture,ShortStay,Adults,Children,Infants,RecordedBy,Reason) VALUES(?,?,?,?,?,?,?,?,?)",
                    detail,start,until,until.isBefore(due),n[0],n[1],n[2],actor,
                    leaving?"Khách rời":checkIn?"Nhận phòng":"correct".equals(field(form,"guestMode"))?field(form,"correctionReason"):"Khách đến");
            }
        }
        BigDecimal total=BigDecimal.ZERO;
        for(Fee fee:fees){
            total=total.add(fee.amount());
            summary.append("#").append(fee.room).append(" · ").append(fee.from.format(LateCheckoutSchedule.DATE)).append(" – ")
                .append(fee.to.format(LateCheckoutSchedule.DATE)).append(" · ").append(fee.to.toEpochDay()-fee.from.toEpochDay())
                .append(" đêm × ").append(String.format(Locale.GERMANY,"%,d đ%n",fee.rate.longValueExact()));
        }
        if(total.signum()>0){
            requireSettledPayments(c,id);
            var offsets=StayExtensionDAO.offsetPlan(c,id,money(c,"SELECT TotalPrice FROM Booking WHERE BookingID=?",id),paid(c,id),total);
            BigDecimal applied=(BigDecimal)offsets.get("applied");
            if(applied.signum()>0)
                summary.append(String.format(Locale.GERMANY,"Dùng %,d đ tiền dư chưa hoàn để bù phụ thu.%n",applied.longValueExact()));
            String signature=UUID.nameUUIDFromBytes((summary.toString()+fees+offsets.get("refundRequests")+id+actor).getBytes(java.nio.charset.StandardCharsets.UTF_8)).toString();
            if(!signature.equals(field(form,"guestApproval")) || !"yes".equals(field(form,"guestConsent")))
                throw new Preview(summary+String.format(Locale.GERMANY,"Tổng phụ thu: %,d đ",total.longValueExact()),
                        signature,fees,update.parties,total,applied);
            StayExtensionDAO.applyOffsets(c,id,actor,field(form,"paymentKey"),offsets,true,"phụ thu khách");
            BigDecimal unused=(BigDecimal)offsets.get("authorizedUsed");
            for(Fee fee:fees){
                BigDecimal credit=unused.min(fee.amount());
                unused=unused.subtract(credit);
                execute(c,"INSERT StayCharge(BookingID,BookingDetailID,Kind,Status,Title,Quantity,UnitPrice,Amount,CreatedBy,RequestKey,GuestFrom,GuestTo,GuestExtensionID,CreditUsed) VALUES(?,?,'extra_guest','posted',?,?,?,?,?,NEWID(),?,?,?,?)",
                    id,fee.detail,"Phụ thu khách #"+fee.room+" · "+fee.from.format(LateCheckoutSchedule.DATE)+" – "+fee.to.format(LateCheckoutSchedule.DATE),fee.to.toEpochDay()-fee.from.toEpochDay(),fee.rate,fee.amount(),actor,fee.from,fee.to,fee.extension,credit);
            }
            execute(c,"UPDATE Booking SET TotalPrice=TotalPrice+? WHERE BookingID=?",total,id);
        } else require(field(form,"guestApproval").isEmpty(),"Phụ thu đã thay đổi. Vui lòng kiểm tra lại.");
        return total;
    }
    private static BigDecimal decimal(Map<String,Object> row,String key) {
        return row.get(key)==null?BigDecimal.ZERO:(BigDecimal)row.get(key);
    }
}
