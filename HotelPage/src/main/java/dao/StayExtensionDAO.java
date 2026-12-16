package dao;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;
import util.HotelStayHours;
import util.ReportPeriod;

/** Extension dates and folio entries commit together. Payments use the regular cashier. */
public final class StayExtensionDAO extends OfflineOperationsDAO {
    static final String LAST_RATE = "COALESCE((SELECT TOP 1 x.UnitPrice FROM StayCharge x WHERE x.BookingDetailID=d.BookingDetailID AND x.Kind='extension' AND x.ExtensionTo=d.CheckOutDate AND NOT EXISTS(SELECT 1 FROM StayCharge a JOIN OfflineBookingEvent ev ON ev.RequestKey=a.RequestKey WHERE ev.Action='extension_cancel' AND a.OriginalChargeID=x.ChargeID) ORDER BY x.ChargeID DESC),d.PricePerNight)";
    private static final String ACTIVE = " AND d.StayStartedAt IS NOT NULL AND d.StayEndedAt IS NULL AND d.HandedBackAt IS NULL";
    private static final String RATES = "SELECT d.BookingDetailID AS Detail,d.RoomNumber AS Room,d.CheckOutDate AS Due,"
        + "t.PricePerNight AS Base,COALESCE(d.AllocatedIncluded,d.BookedIncludedAdults,d.BookedAdults,t.Capacity) AS Included,t.Capacity,t.MaxChildren,t.MaxInfants,t.MaxTotalGuests, "
        + "COALESCE(d.ActualAdults,d.BookedAdults,1) AS Adults,COALESCE(d.ActualChildren,d.BookedChildren,0) AS Children,COALESCE(d.ActualInfants,d.BookedInfants,0) AS Infants "
        + "FROM BookingDetail d WITH(UPDLOCK,HOLDLOCK) JOIN Room r WITH(HOLDLOCK) ON r.RoomNumber=d.RoomNumber "
        + "JOIN RoomType t WITH(HOLDLOCK) ON t.RoomTypeID=r.RoomTypeID WHERE d.BookingID=? AND r.Status='available' "
        + "AND d.IsProvisionalRoom=0" + ACTIVE + " ORDER BY d.BookingDetailID";

    private static void guard(Connection c,int id,int staff) throws SQLException {
        lockExtension(c,id,staff);
        require(money(c,"SELECT COUNT(*) FROM Booking WHERE BookingID=? AND StayExtensionKey IS NOT NULL",id).signum()==0,
            "Cần xử lý lượt giữ cũ trước khi gia hạn.");
    }

    public LocalDate limit(int id,int staff,Set<Integer> rooms,LocalDate from) throws SQLException {
        return transaction(c -> {
            guard(c,id,staff);
            require(!rooms.isEmpty() && from != null,"Chọn phòng cần gia hạn.");
            checkDeparture(c,id,from);
            RoomDepartureDAO.guard(c,id,from,rooms);
            long elapsed = ChronoUnit.DAYS.between(from,ReportPeriod.today());
            require(elapsed<=365,"Kỳ lưu trú vượt giới hạn gia hạn.");
            int low = (int)Math.max(0,elapsed-1), high = 365;
            require(low<high,"Kỳ lưu trú vượt giới hạn gia hạn.");
            // A longer stay must include every night of a shorter one.
            while (low < high) {
                int mid = (low+high+1)/2;
                try {
                    ExtensionQuote q = validateExtensionDates(c,id,from.plusDays(mid),rooms);
                    require(q.from.equals(from),"Ngày trả đã thay đổi.");
                    low = mid;
                } catch (IllegalArgumentException unavailable) {
                    high = mid-1;
                }
            }
            return from.plusDays(low);
        });
    }

    private static void checkDeparture(Connection c,int id,LocalDate date) throws SQLException {
        require(money(c,"SELECT COUNT(*) FROM BookingLateCheckout WITH(UPDLOCK,HOLDLOCK) WHERE BookingID=? AND CheckoutDate=? AND (HandedOverAt IS NOT NULL OR Fee IS NOT NULL)",id,date).signum()==0,
            "Đã ghi nhận bàn giao hoặc phí trả muộn.");
        require(money(c,"SELECT COUNT(*) FROM BookingDepartureFollowUp WITH(UPDLOCK,HOLDLOCK) WHERE BookingID=? AND CheckoutDate=? AND Finding LIKE 'vacant%'",id,date).signum()==0,
            "Phòng đã được xác nhận trống.");
    }

    private static Map<String,Object> calculate(Connection c,int id,Set<Integer> rooms,LocalDate to,Map<String,String> selection) throws SQLException {
        require(!rooms.isEmpty(),"Chọn phòng gia hạn.");
        ExtensionQuote q = validateExtensionDates(c,id,to,rooms);
        LocalDateTime now = LocalDateTime.now(ReportPeriod.HOTEL_ZONE);
        require(to.atTime(HotelStayHours.CHECK_OUT).isAfter(now),"Ngày trả mới phải còn hiệu lực.");
        checkDeparture(c,id,q.from);
        RoomDepartureDAO.guard(c,id,q.from,rooms);
        checkDeparture(c,id,to);
        require(money(c,"SELECT COUNT(*) FROM BookingLateCheckout WHERE BookingID=? AND CheckoutDate=? AND ApprovedTime IS NOT NULL",id,to).signum()==0,
            "Ngày mới có nhóm đã duyệt trả muộn. Cần kiểm tra lại lịch.");
        List<Map<String,Object>> lines = rows(c,RATES,id);
        lines.removeIf(r -> !rooms.contains(((Number)r.get("Room")).intValue()));
        require(lines.size()==rooms.size(),"Danh sách phòng đã thay đổi.");
        BigDecimal total = money(c,"SELECT TotalPrice FROM Booking WHERE BookingID=?",id);
        BigDecimal received = paid(c,id);
        BigDecimal amount = BigDecimal.ZERO;
        for (Map<String,Object> line : lines) {
            BigDecimal base = (BigDecimal)line.get("Base");
            for(String group:List.of("Adults","Children","Infants")){
                line.put("Actual"+group,line.get(group));
                String value=selection.get(group+line.get("Room"));
                if(value!=null){
                    require(value.matches("[0-9]{1,3}"),"Số khách gia hạn không hợp lệ.");
                    line.put(group,Integer.parseInt(value));
                }
            }
            int adults=(int)line.get("Adults"), kids=(int)line.get("Children");
            require(util.OnlineStayPolicy.fitsParty(adults,kids,(int)line.get("Infants"),(int)line.get("Capacity"),
                    (int)line.get("MaxChildren"),(int)line.get("MaxInfants"),(int)line.get("MaxTotalGuests")),
                    "Kiểm tra sức chứa phòng #"+line.get("Room")+".");
            BigDecimal child = util.GuestPricingPolicy.fee(base,(int)line.get("Included"),adults,kids);
            line.put("Child",child);
            line.put("KidsFee",child.subtract(util.GuestPricingPolicy.fee(base,(int)line.get("Included"),adults,0)));
            require(base!=null && base.signum()>0 && child.signum()>=0,"Kiểm tra giá phòng và phụ thu.");
            BigDecimal rate = base.add(child);
            BigDecimal cost = rate.multiply(BigDecimal.valueOf(q.nights));
            line.put("Rate",rate);
            line.put("Cost",cost);
            amount = amount.add(cost);
        }
        require(amount.stripTrailingZeros().scale()<=0 && amount.compareTo(BigDecimal.valueOf(1000000000))<=0,"Số tiền gia hạn không hợp lệ.");
        Map<String,Object> result = new LinkedHashMap<>(q.view("",""));
        result.put("amount",amount);
        result.put("fromLabel",q.from.format(LateCheckoutSchedule.DATE));
        result.put("toLabel",to.format(LateCheckoutSchedule.DATE));
        result.put("lines",lines);
        result.put("total",total);
        result.put("paid",received);
        result.put("after",total.add(amount));
        result.put("balance",total.add(amount).subtract(received));
        result.putAll(offsetPlan(c,id,total,received,amount));
        long past = Math.max(0,ChronoUnit.DAYS.between(q.from,now.toLocalDate()));
        result.put("past",past);
        result.put("future",q.nights-past);
        result.put("late",!now.isBefore(q.from.atTime(HotelStayHours.CHECK_OUT)));
        return result;
    }

    static Map<String,Object> offsetPlan(Connection c,int id,BigDecimal total,BigDecimal received,BigDecimal amount) throws SQLException {
        BigDecimal authorized=StayChargeDAO.refundable(c,id,received,total);
        List<Map<String,Object>> pending=reviewInstalled(c) ? rows(c,
                "SELECT ChargeID,CancelRequestKey,ExtensionRequestAmount FROM StayCharge WITH(UPDLOCK,HOLDLOCK)"
                +" WHERE BookingID=? AND Kind='extension' AND ExtensionRequestType='refund' AND CancelState='pending'"
                +" ORDER BY CancelRequestedAt,ChargeID",id) : List.of();
        return offsetPlan(total,received,amount,authorized,pending);
    }

    // The quote includes the request versions. A decision by Admin invalidates an open quote.
    static Map<String,Object> offsetPlan(BigDecimal total, BigDecimal received, BigDecimal cost,
                                         BigDecimal authorized, List<Map<String,Object>> pending) {
        BigDecimal surplus=received.subtract(total).max(BigDecimal.ZERO);
        BigDecimal applied=surplus.min(cost);
        BigDecimal authorizedUsed=authorized.min(applied);
        BigDecimal unallocated=surplus.subtract(authorized);
        BigDecimal needed=applied.subtract(authorizedUsed);
        BigDecimal waiting=BigDecimal.ZERO, used=BigDecimal.ZERO;
        List<Map<String,Object>> changes=new ArrayList<>();
        for (Map<String,Object> row:pending) {
            BigDecimal requested=(BigDecimal)row.get("ExtensionRequestAmount");
            BigDecimal available=requested.min(unallocated);
            BigDecimal take=available.min(needed);
            waiting=waiting.add(available);
            used=used.add(take);
            needed=needed.subtract(take);
            unallocated=unallocated.subtract(available);
            if (take.signum()>0) {
                changes.add(Map.of("id",row.get("ChargeID"),"key",row.get("CancelRequestKey"),
                        "before",requested,"used",take,"left",available.subtract(take)));
            }
        }
        return Map.of("surplus",surplus,"applied",applied,"authorizedUsed",authorizedUsed,
                "waiting",waiting,"waitingLeft",waiting.subtract(used),"pendingUsed",used,
                "refundRequests",pending,"offsetChanges",changes);
    }

    static void applyOffsets(Connection c,int id,int staff,String token,Map<String,Object> quote,
                             boolean accepted) throws SQLException {
        applyOffsets(c,id,staff,token,quote,accepted,"gia hạn");
    }

    static void applyOffsets(Connection c,int id,int staff,String token,Map<String,Object> quote,
                             boolean accepted,String purpose) throws SQLException {
        BigDecimal applied=(BigDecimal)quote.get("applied");
        if (applied.signum()==0) return;
        require(accepted,"Cần khách đồng ý dùng tiền dư để gia hạn.");
        for (Object item : (List<?>)quote.get("offsetChanges")) {
            Map<?,?> change=(Map<?,?>)item;
            BigDecimal left=(BigDecimal)change.get("left");
            boolean closed=left.signum()==0;
            String note=(closed ? "Đã đóng yêu cầu hoàn" : "Đã giảm yêu cầu hoàn")
                    +" · Bù "+((BigDecimal)change.get("used")).toPlainString()+" đ vào "+purpose;
            // A fully offset request is no longer active. Keep its key, reason and audit history.
            String update=closed
                    ? "CancelState=NULL,ExtensionRequestType=NULL,ExtensionRequestAmount=NULL"
                    : "ExtensionRequestAmount=?,CancelRequestKey=NEWID()";
            List<Object> args=new ArrayList<>();
            if (!closed) args.add(left);
            Collections.addAll(args,note,id,change.get("id"),change.get("key"),change.get("before"));
            require(execute(c,"UPDATE StayCharge SET "+update+",ReviewNote=? WHERE BookingID=? AND ChargeID=?"
                    +" AND Kind='extension' AND CancelState='pending' AND ExtensionRequestType='refund'"
                    +" AND CancelRequestKey=? AND ExtensionRequestAmount=?",args.toArray())==1,
                    "Yêu cầu hoàn đã thay đổi. Vui lòng báo giá lại.");
            event(c,id,staff,UUID.randomUUID().toString(),"extension_offset",
                    "#"+change.get("id")+" · "+note+" · Còn "+left.toPlainString()+" đ · "+token,BigDecimal.ZERO);
        }
    }

    public Map<String,Object> quote(int id,int staff,Set<Integer> rooms,LocalDate to) throws SQLException {
        return quote(id,staff,rooms,to,Map.of());
    }
    public Map<String,Object> quote(int id,int staff,Set<Integer> rooms,LocalDate to,Map<String,String[]> form) throws SQLException {
        Map<String,String> selection=new java.util.TreeMap<>();
        for(int room:rooms) for(String group:List.of("Adults","Children","Infants")){
            String[] input=form.get("extend"+group+room);
            if(input!=null) selection.put(group+room,input[0]);
        }
        return transaction(c -> {
            guard(c,id,staff);
            Map<String,Object> result = calculate(c,id,rooms,to,selection);
            result.put("selection",selection);
            result.put("key",UUID.randomUUID().toString());
            return result;
        });
    }

    private static void clearOldDate(Connection c,int id,LocalDate date) throws SQLException {
        if (money(c,"SELECT COUNT(*) FROM BookingDetail d WHERE BookingID=? AND CheckOutDate=?"+ACTIVE,id,date).signum()>0) return;
        execute(c,"UPDATE BookingLateCheckout SET ApprovedTime=NULL WHERE BookingID=? AND CheckoutDate=? AND HandedOverAt IS NULL",id,date);
        execute(c,"UPDATE BookingDepartureFollowUp SET ResolvedByExtension=1 WHERE BookingID=? AND CheckoutDate=?",id,date);
    }

    @SuppressWarnings("unchecked")
    public void confirm(int id,int staff,String key,Map<String,Object> quote,String reason,boolean offsetAccepted) throws SQLException {
        String token = requestKey(key);
        require(quote!=null && token.equals(quote.get("key")),"Hãy xem lại báo giá.");
        transaction(c -> {
            guard(c,id,staff);
            if (already(c,id,staff,token,"extension_posted")) return null;
            LocalDate from = LocalDate.parse(quote.get("from").toString());
            LocalDate to = LocalDate.parse(quote.get("to").toString());
            Map<String,Object> current = calculate(c,id,(Set<Integer>)quote.get("rooms"),to,(Map<String,String>)quote.get("selection"));
            current.put("selection",quote.get("selection"));
            current.put("key",token);
            require(current.equals(quote),"Giá, lịch hoặc công nợ đã thay đổi. Vui lòng báo giá lại.");
            String basis = Boolean.TRUE.equals(current.get("late")) ? note(reason) : "";
            require(basis.length()<=180,"Lý do tối đa 180 ký tự.");
            applyOffsets(c,id,staff,token,current,offsetAccepted);
            BigDecimal applied=(BigDecimal)current.get("applied");
            if (applied.signum()>0) basis+=(basis.isEmpty()?"":" · ")+"Khách đồng ý bù "+applied.toPlainString()+" đ";
            // Pending requests have no RefundCredit. Deduct only previously approved funds.
            BigDecimal unused=(BigDecimal)current.get("authorizedUsed");
            for (Map<String,Object> line : (List<Map<String,Object>>)current.get("lines")) {
                BigDecimal offset=unused.min((BigDecimal)line.get("Cost"));
                unused=unused.subtract(offset);
                Object detail = line.get("Detail");
                require(execute(c,"UPDATE BookingDetail SET OriginalCheckOutDate=COALESCE(OriginalCheckOutDate,CheckOutDate),CheckOutDate=? WHERE BookingID=? AND BookingDetailID=? AND CheckOutDate=?",to,id,detail,from)==1,"Lịch phòng đã thay đổi.");
                execute(c,"INSERT StayCharge(BookingID,BookingDetailID,Kind,Status,Title,Quantity,UnitPrice,Amount,CreatedBy,RequestKey,ExtensionGroupID,ExtensionFrom,ExtensionTo,ExtensionChildSurcharge,Note,CreditUsed,GuestIncluded,GuestAdults,GuestChildren,GuestInfants,GuestBase)"
                    +" VALUES(?,?,'extension','posted',?,?,?,?,?,NEWID(),?,?,?,?,?,?,?,?,?,?,?)",id,detail,"Gia hạn #"+line.get("Room")+" · "+current.get("fromLabel")+" → "+current.get("toLabel"),
                    current.get("nights"),line.get("Rate"),line.get("Cost"),staff,token,from,to,line.get("KidsFee"),basis,offset,line.get("Included"),line.get("Adults"),line.get("Children"),line.get("Infants"),line.get("Base"));
            }
            BigDecimal amount = (BigDecimal)current.get("amount");
            execute(c,"UPDATE Booking SET TotalPrice=TotalPrice+? WHERE BookingID=?",amount,id);
            clearOldDate(c,id,from);
            event(c,id,staff,token,"extension_posted","Gia hạn "+current.get("fromLabel")+" → "+current.get("toLabel")+(basis.isEmpty() ? "" : " · "+basis),amount);
            return null;
        });
    }

    static boolean reviewInstalled(Connection c) throws SQLException {
        return money(c,"SELECT CASE WHEN COL_LENGTH('dbo.StayCharge','ExtensionRequestType') IS NULL THEN 0 ELSE 1 END").signum()>0;
    }

    static boolean pending(Connection c,int id) throws SQLException {
        return reviewInstalled(c) && money(c,"SELECT COUNT(*) FROM StayCharge WHERE BookingID=? AND CancelState='pending'",id).signum()>0;
    }

    public int pendingCount() throws SQLException {
        try (Connection c=getConnection()) {
            return reviewInstalled(c) ? money(c,"SELECT COUNT(*) FROM StayCharge WHERE CancelState='pending'").intValue() : 0;
        }
    }

    static BigDecimal cancellationCredit(BigDecimal total, BigDecimal received, BigDecimal amount) {
        return received.subtract(total.subtract(amount)).max(BigDecimal.ZERO)
                .subtract(received.subtract(total).max(BigDecimal.ZERO));
    }

    // Exclude money already authorized for another item. New charges may have absorbed an overpayment.
    static BigDecimal availableCredit(BigDecimal total,BigDecimal received,BigDecimal authorized,BigDecimal requested) {
        return received.subtract(total).subtract(authorized).max(BigDecimal.ZERO).min(requested);
    }

    private static final String BALANCE = "s.Amount+COALESCE((SELECT SUM(a.Amount) FROM StayCharge a WHERE a.OriginalChargeID=s.ChargeID),0)";

    public List<Map<String,Object>> pendingReviews() throws SQLException {
        try (Connection c=getConnection()) {
            if (!reviewInstalled(c)) return List.of();
            List<Map<String,Object>> queue = rows(c,"SELECT s.BookingID,s.ChargeID,s.Title,s.ExtensionRequestAmount AS Amount,"
                    +" s.ExtensionRequestType,s.CancelReason,s.CancelRequestKey,u.DisplayName AS StaffName,"
                    +" CONVERT(varchar(10),DATEADD(minute,420,s.CancelRequestedAt),103)+' '+CONVERT(varchar(5),DATEADD(minute,420,s.CancelRequestedAt),108) AS Sent,"
                    +" b.Status,b.TotalPrice,COALESCE((SELECT SUM(p.Amount-COALESCE(p.RefundedAmount,0)) FROM Payment p WHERE p.BookingID=b.BookingID AND p.PaymentStatus='paid'),0) AS Paid"
                    +" FROM StayCharge s JOIN Booking b ON b.BookingID=s.BookingID JOIN [User] u ON u.UserID=s.CancelRequestedBy"
                    +" WHERE s.Kind='extension' AND s.CancelState='pending' ORDER BY s.CancelRequestedAt,s.ChargeID");
            Map<Integer,BigDecimal> authorized = new HashMap<>();
            for (Map<String,Object> row:queue) {
                int id=((Number)row.get("BookingID")).intValue();
                BigDecimal total=(BigDecimal)row.get("TotalPrice"), received=(BigDecimal)row.get("Paid"), amount=(BigDecimal)row.get("Amount");
                boolean refund="refund".equals(row.get("ExtensionRequestType"));
                if (refund && !authorized.containsKey(id)) authorized.put(id,StayChargeDAO.refundable(c,id,received,total));
                row.put("decisionKey",UUID.randomUUID().toString());
                row.put("credit",refund ? availableCredit(total,received,authorized.get(id),amount) : cancellationCredit(total,received,amount));
            }
            return queue;
        }
    }

    public enum Operation {
        CANCEL("extension_cancel"), REDUCE("extension_reduce"), RESEND("extension_resend"),
        APPROVE("extension_approve"), REJECT("extension_reject");
        final String action;
        Operation(String action) { this.action=action; }
    }

    private static void submit(Connection c,int id,int charge,int staff,String token,String reason,String type,BigDecimal amount) throws SQLException {
        require(execute(c,"UPDATE StayCharge SET CancelState='pending',ExtensionRequestType=?,ExtensionRequestAmount=?,"
                +" CancelRequestKey=?,CancelRequestedBy=?,CancelRequestedAt=SYSUTCDATETIME(),CancelReason=?,"
                +" ReviewedBy=NULL,ReviewedAt=NULL,ReviewNote=NULL WHERE BookingID=? AND ChargeID=? AND Kind='extension'"
                +" AND (CancelState IS NULL OR CancelState<>'pending')",type,amount,token,staff,reason,id,charge)==1,
                "Khoản này đang chờ duyệt.");
    }

    static BigDecimal guestCost(Connection c,Object charge) throws SQLException {
        return money(c,"SELECT COALESCE(SUM(Amount),0) FROM StayCharge WHERE GuestExtensionID=? AND Kind='extra_guest'",charge);
    }

    private static void adjustment(Connection c,int id,int charge,Object detail,int actor,String token,String title,
            String reason,BigDecimal amount,BigDecimal credit,BigDecimal total) throws SQLException {
        require(amount.signum()>0 && amount.compareTo(total)<=0,"Số tiền vượt tổng đơn.");
        execute(c,"INSERT StayCharge(BookingID,BookingDetailID,OriginalChargeID,Kind,Status,Title,Note,Quantity,UnitPrice,Amount,CreatedBy,RequestKey,RefundCredit)"
              +" VALUES(?,?,?,'adjustment','posted',?,?,1,?,?,?,?,?)",id,detail,charge,title,reason,amount,amount.negate(),actor,token,credit);
        execute(c,"UPDATE Booking SET TotalPrice=? WHERE BookingID=?",total.subtract(amount),id);
    }

    public String process(int id,int actor,String key,int charge,String reason,Operation op,
                          String version,BigDecimal expected,BigDecimal proposed) throws SQLException {
        String token=requestKey(key);
        String basis=op==Operation.APPROVE ? "Đã duyệt" : note(reason);
        require(basis.length()<=250,"Lý do tối đa 250 ký tự.");
        boolean admin=op==Operation.APPROVE || op==Operation.REJECT;
        return transaction(c -> {
            if (!admin) requireExtensionStaff(c,actor);
            else require(money(c,"SELECT COUNT(*) FROM [User] WITH(HOLDLOCK) WHERE UserID=? AND Role='admin' AND AccountStatus='active'",actor).signum()>0,
                    "Chỉ quản trị viên được duyệt yêu cầu.");
            require(reviewInstalled(c),"Cần cập nhật extension_finance_review.sql.");
            if (op==Operation.CANCEL) OnlineCheckInDAO.lockRoomTypes(c,id);
            BookingRow booking=booking(c,id,true);
            if (already(c,id,actor,token,op.action)) return "Đã xử lý yêu cầu.";
            List<Map<String,Object>> lines=rows(c,"SELECT s.ExtensionFrom,s.ExtensionTo,s.Amount,s.BookingDetailID,"
                    +" s.CancelState,s.CancelRequestKey,s.CancelRequestedBy,s.CancelReason,s.ExtensionRequestType,s.ExtensionRequestAmount,"
                    +" d.CheckOutDate,d.StayStartedAt,d.HandedBackAt,d.StayEndedAt,"+BALANCE+" AS Balance"
                    +" FROM StayCharge s WITH(UPDLOCK,HOLDLOCK) JOIN BookingDetail d ON d.BookingDetailID=s.BookingDetailID AND d.BookingID=s.BookingID"
                    +" WHERE s.ChargeID=? AND s.BookingID=? AND s.Kind='extension' AND s.Status='posted'",charge,id);
            require(lines.size()==1,"Không tìm thấy lượt gia hạn.");
            Map<String,Object> line=lines.get(0);
            String state=(String)line.get("CancelState");
            String prefix="#"+charge+" · ";
            if (admin) {
                require("pending".equals(state) && requestKey(version).equalsIgnoreCase(String.valueOf(line.get("CancelRequestKey")))
                        && ((Number)line.get("CancelRequestedBy")).intValue()!=actor,"Yêu cầu đã thay đổi hoặc đã xử lý.");
                require(execute(c,"UPDATE StayCharge SET CancelState=?,ReviewedBy=?,ReviewedAt=SYSUTCDATETIME(),ReviewNote=?"
                        +" WHERE BookingID=? AND ChargeID=? AND CancelState='pending' AND CancelRequestKey=?",
                        op==Operation.APPROVE?"approved":"rejected",actor,basis,id,charge,version)==1,"Yêu cầu đã thay đổi.");
                if (op==Operation.REJECT) {
                    event(c,id,actor,token,op.action,prefix+basis,BigDecimal.ZERO);
                    return "Đã từ chối. Giữ nguyên lịch và tổng tiền hiện tại.";
                }
            } else require(!"pending".equals(state),"Khoản này đang chờ duyệt.");
            require("checked_in".equals(booking.status) || "checked_out".equals(booking.status),"Cần mở lại tài chính trước khi xử lý.");
            requireSettledPayments(c,id);
            require(money(c,"SELECT COUNT(*) FROM Booking WHERE BookingID=? AND (ExtensionReview=1 OR StayExtensionKey IS NOT NULL)",id).signum()==0,
                    "Cần đối soát gia hạn cũ trước.");
            BigDecimal total=booking.total, received=paid(c,id);
            BigDecimal amount=(BigDecimal)line.get("Amount"), balance=(BigDecimal)line.get("Balance");
            LocalDate from=LocalDate.parse(line.get("ExtensionFrom").toString());
            LocalDate to=LocalDate.parse(line.get("ExtensionTo").toString());
            boolean started=!LocalDateTime.now(ReportPeriod.HOTEL_ZONE).isBefore(from.atTime(HotelStayHours.CHECK_OUT));
            Object detail=line.get("BookingDetailID");
            if (op==Operation.CANCEL) {
                require("checked_in".equals(booking.status) && line.get("StayStartedAt")!=null && line.get("HandedBackAt")==null
                        && line.get("StayEndedAt")==null && line.get("ExtensionTo").equals(line.get("CheckOutDate"))
                        && balance.compareTo(amount)==0,"Chỉ hủy lượt gần nhất của phòng đang ở.");
                require(!started,"Kỳ gia hạn đã bắt đầu. Có thể đề xuất giảm phí.");
                checkDeparture(c,id,to);
                checkDeparture(c,id,from);
                require(money(c,"SELECT COUNT(*) FROM BookingLateCheckout WHERE BookingID=? AND CheckoutDate=? AND ApprovedTime IS NOT NULL",id,from).signum()==0,
                        "Nhóm ngày cũ có duyệt trả muộn. Cần kiểm tra lại lịch.");
                BigDecimal extras=guestCost(c,charge);
                BigDecimal combined=amount.add(extras);
                BigDecimal credit=cancellationCredit(total,received,combined);
                require(expected!=null && expected.compareTo(credit)==0 && proposed!=null && total.compareTo(proposed)==0,"Công nợ đã thay đổi. Xem lại bảng kê.");
                require(execute(c,"UPDATE BookingDetail SET CheckOutDate=? WHERE BookingDetailID=? AND CheckOutDate=?",from,detail,to)==1,"Lịch phòng đã thay đổi.");
                // Release the dates now. Only approval can authorize money for the cashier.
                adjustment(c,id,charge,detail,actor,token,"Hủy gia hạn #"+charge,basis,amount,BigDecimal.ZERO,total);
                if(extras.signum()>0){
                    execute(c,"UPDATE StayCharge SET GuestReversed=? WHERE BookingID=? AND ChargeID=?",extras,id,charge);
                    BigDecimal remaining=total.subtract(amount);
                    for(var fee:rows(c,"SELECT ChargeID,Amount FROM StayCharge WITH(UPDLOCK,HOLDLOCK) WHERE GuestExtensionID=? AND Kind='extra_guest'",charge)){
                        require(money(c,"SELECT COUNT(*) FROM StayCharge WHERE OriginalChargeID=?",fee.get("ChargeID")).signum()==0,
                            "Phụ thu đã điều chỉnh. Cần đối chiếu bảng kê.");
                        BigDecimal part=(BigDecimal)fee.get("Amount");
                        adjustment(c,id,(int)fee.get("ChargeID"),detail,actor,UUID.randomUUID().toString(),
                            "Hủy phụ thu kỳ gia hạn #"+charge,basis,part,BigDecimal.ZERO,remaining);
                        remaining=remaining.subtract(part);
                    }
                }
                execute(c,"UPDATE GuestStayChange SET ExpectedDeparture=? WHERE BookingDetailID=? AND ExpectedDeparture>?",from,detail,from);
                clearOldDate(c,id,to);
                if (credit.signum()>0) {
                    // Older charges may have consumed an approved credit without tracking CreditUsed.
                    // Restoring the dates must not reactivate that credit for the new refund.
                    BigDecimal allowed=StayChargeDAO.refundable(c,id,received,total);
                    BigDecimal unlocked=StayChargeDAO.refundable(c,id,received,total.subtract(combined)).subtract(allowed);
                    if (unlocked.signum()>0) {
                        require(execute(c,"UPDATE StayCharge SET CreditUsed=? WHERE BookingID=? AND RequestKey=? AND Kind='adjustment'",
                                unlocked,id,token)==1,"Cần kiểm tra lại số tiền được hoàn.");
                    }
                    submit(c,id,charge,actor,token,basis,"refund",credit);
                }
                event(c,id,actor,token,op.action,prefix+basis,combined.negate());
                return credit.signum()>0 ? "Đã hủy gia hạn và gửi yêu cầu hoàn tiền cho Admin." : "Đã hủy gia hạn và khôi phục ngày trả.";
            }
            BigDecimal requested=(BigDecimal)line.get("ExtensionRequestAmount");
            boolean refund="refund".equals(line.get("ExtensionRequestType"));
            if (op==Operation.REDUCE) {
                require(started && proposed!=null && proposed.signum()>0 && proposed.stripTrailingZeros().scale()<=0
                        && proposed.compareTo(balance.min(total))<=0,"Kiểm tra kỳ gia hạn và số tiền đề nghị giảm.");
                submit(c,id,charge,actor,token,basis,"reduction",proposed);
                event(c,id,actor,token,op.action,prefix+proposed.toPlainString()+" đ · "+basis,BigDecimal.ZERO);
                return "Đã gửi đề nghị giảm phí gia hạn. Tổng tiền chưa thay đổi.";
            }
            if (op==Operation.RESEND) {
                require(refund && "rejected".equals(state) && requestKey(version).equalsIgnoreCase(String.valueOf(line.get("CancelRequestKey"))),
                        "Không có khoản hoàn bị từ chối để gửi lại.");
                BigDecimal due=availableCredit(total,received,StayChargeDAO.refundable(c,id,received,total),requested);
                require(due.signum()>0,"Không còn tiền thừa cần hoàn.");
                submit(c,id,charge,actor,token,basis,"refund",due);
                event(c,id,actor,token,op.action,prefix+basis,BigDecimal.ZERO);
                return "Đã gửi lại yêu cầu hoàn tiền.";
            }
            require(op==Operation.APPROVE,"Thao tác không hợp lệ.");
            BigDecimal credit=refund ? availableCredit(total,received,StayChargeDAO.refundable(c,id,received,total),requested)
                    : cancellationCredit(total,received,requested);
            require(expected!=null && credit.compareTo(expected)==0,"Tiền cần hoàn đã thay đổi. Kiểm tra lại trước khi duyệt.");
            if (refund) {
                require(execute(c,"UPDATE a SET RefundCredit=? FROM StayCharge a JOIN OfflineBookingEvent e ON e.RequestKey=a.RequestKey"
                        +" WHERE a.BookingID=? AND a.OriginalChargeID=? AND a.Kind='adjustment' AND e.Action='extension_cancel' AND a.RefundCredit=0",
                        credit,id,charge)==1,"Không tìm thấy khoản hủy chưa duyệt.");
            } else {
                require(started && requested.compareTo(balance)<=0,"Khoản gia hạn đã thay đổi. Kiểm tra lại bảng kê.");
                adjustment(c,id,charge,detail,actor,token,"Giảm phí gia hạn #"+charge,(String)line.get("CancelReason"),requested,credit,total);
            }
            if (credit.signum()>0) {
                StayChargeDAO.refundApprovedExtension(c,id,actor,token,credit,refund ? total : total.subtract(requested));
            }
            event(c,id,actor,token,op.action,prefix+(refund?"Duyệt hoàn ":"Giảm phí ")+(refund?credit:requested).toPlainString()+" đ",
                    refund?BigDecimal.ZERO:requested.negate());
            return credit.signum()>0
                    ? "Đã duyệt và hoàn " + String.format(Locale.forLanguageTag("vi-VN"),"%,.0f",credit) + " đ vào ví khách của đơn #" + id + "."
                    : "Đã duyệt. Không còn khoản cần hoàn thêm.";
        });
    }
}
