package dao;

import java.lang.reflect.*;
import java.math.BigDecimal;
import java.sql.*;
import java.time.LocalDate;
import java.util.*;
import util.ReportPeriod;

/** In-memory JDBC fixture. Exercises GuestFees without touching HotelDB. */
public final class GuestFlowCheck {
    final LocalDate day=ReportPeriod.today();
    final List<Map<String,Object>> details=new ArrayList<>(), previous=new ArrayList<>(), extensions=new ArrayList<>();
    final Map<String,String[]> form=new HashMap<>();
    final List<Map<String,Object>> changes=new ArrayList<>();
    final OnlineStayArrivals.Update update=new OnlineStayArrivals.Update();
    boolean qr;
    long charged, added;
    final List<String> departures = new ArrayList<>();
    static <T> T stub(Class<T> type,InvocationHandler h){
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(),new Class<?>[]{type},h));
    }
    ResultSet results(String sql){
        List<Map<String,Object>> data=sql.startsWith("SELECT ChangeID,EffectiveFrom")?changes:sql.startsWith("SELECT d.*")?details:
            sql.startsWith("SELECT s.*")?extensions:sql.startsWith("SELECT s.GuestFrom")?previous:List.of();
        Iterator<Map<String,Object>> it=data.iterator();
        List<String> keys=data.stream().flatMap(r->r.keySet().stream()).distinct()
                .collect(java.util.stream.Collectors.toList());
        ResultSetMetaData meta=stub(ResultSetMetaData.class,(x,m,a)->m.getName().equals("getColumnCount")?keys.size():keys.get((int)a[0]-1));
        return stub(ResultSet.class,new InvocationHandler(){
            Map<String,Object> row;
            public Object invoke(Object o,Method m,Object[] a){
                switch(m.getName()){
                    case "next": if(!it.hasNext())return false; row=it.next();return true;
                    case "getMetaData": return meta;
                    case "getObject": return row.get(keys.get((int)a[0]-1));
                    case "getBigDecimal": return qr && sql.contains("CounterQrCheckout")?BigDecimal.ONE:BigDecimal.ZERO;
                    case "close": return null;
                    default: throw new AssertionError(m);
                }
            }
        });
    }
    Connection connection(){
        return stub(Connection.class,(o,m,a)->{
            String sql=(String)a[0];
            Map<Integer,Object> args=new HashMap<>();
            return stub(PreparedStatement.class,(p,n,b)->{
                if(n.getName().startsWith("set")){args.put((int)b[0],b[1]);return null;}
                if(n.getName().equals("close"))return null;
                if(sql.chars().filter(ch->ch=='?').count()!=args.size())throw new AssertionError(sql);
                if(n.getName().equals("executeQuery"))return results(sql);
                if(sql.startsWith("UPDATE BookingDetail SET AllocatedFee")){
                    var d=details.get((int)args.get(3)-1);
                    d.put("AllocatedFee",args.get(1));
                    d.put("AllocatedIncluded",args.get(2));
                }
                if(sql.startsWith("INSERT GuestStayChange")) departures.add(args.get(3)+":"+args.get(5)+":"+args.get(6)+":"+args.get(7));
                if(sql.startsWith("INSERT StayCharge"))charged+=((BigDecimal)args.get(6)).longValueExact();
                if(sql.startsWith("UPDATE Booking SET TotalPrice"))added+=((BigDecimal)args.get(1)).longValueExact();
                return 1;
            });
        });
    }
    GuestFlowCheck room(int id,int booked,int actual,int nights){
        Map<String,Object> d=new HashMap<>(Map.of("BookingDetailID",id,"RoomNumber",500+id,"RoomTypeID",1,
            "CheckInDate",day,"CheckOutDate",day.plusDays(nights),"BookedIncludedAdults",2,
            "BookedAdults",booked,"PricePerNight",BigDecimal.valueOf(1000000)));
        details.add(d);
        update.parties.put(id,new OnlineArrivalParty(actual,0,0));
        return this;
    }
    void test(String name,boolean checkin,long expected)throws Exception{
        try{
            GuestFees.post(connection(),1,1,update,form,checkin);
            if(expected!=0)throw new AssertionError("Missing preview: "+name);
        }catch(GuestFees.Preview q){
            if(charged!=0||added!=0||expected<=0)throw new AssertionError(name+": "+q.getMessage());
            form.put("guestApproval",new String[]{q.fingerprint});
            form.put("guestConsent",new String[]{"yes"});
            departures.clear(); // Preview transaction rolls back.
            GuestFees.post(connection(),1,1,update,form,checkin);
        }catch(IllegalArgumentException ex){
            if(expected!=-1 || charged!=0 || added!=0 ||
                    !ex.getMessage().contains(qr?"QR":"bàn giao")) throw ex;
            System.out.println("BLOCK "+name+" "+ex.getMessage());return;
        }
        if(charged!=expected||added!=expected)throw new AssertionError(name+" "+charged+" "+added);
        System.out.println("PASS "+name+" "+added);
    }
    public static void main(String[] args)throws Exception{
        GuestFlowCheck lateAdult = new GuestFlowCheck().room(1,1,2,2);
        lateAdult.details.get(0).put("BookedIncludedAdults",1);
        lateAdult.test("added adult for two nights",false,400000);
        GuestFlowCheck child = new GuestFlowCheck().room(1,1,1,2);
        child.details.get(0).put("BookedIncludedAdults",1);
        child.details.get(0).put("BookedChildren",1);
        child.details.get(0).put("ChildSurchargePerNight",BigDecimal.valueOf(100000));
        child.details.get(0).put("PricePerNight",BigDecimal.valueOf(1100000));
        child.update.parties.put(1,new OnlineArrivalParty(1,1,1));
        child.test("registered child is not charged twice",true,0);
        child.update.parties.put(1,new OnlineArrivalParty(1,2,1));
        child.test("second child only",false,200000);
        new GuestFlowCheck().room(1,2,2,2).room(2,2,2,2).test("11",true,0);
        new GuestFlowCheck().room(1,2,1,2).test("12",true,0);
        new GuestFlowCheck().room(1,2,2,1).test("13",false,0);
        new GuestFlowCheck().room(1,2,3,2).room(2,2,1,2).test("14",true,0);
        new GuestFlowCheck().room(1,2,3,1).test("18",false,200000);
        GuestFlowCheck repeat=new GuestFlowCheck().room(1,2,4,2);
        repeat.previous.add(Map.of("GuestFrom",repeat.day,"GuestTo",repeat.day.plusDays(2),"UnitPrice",BigDecimal.valueOf(200000)));
        repeat.test("19",false,400000);
        GuestFlowCheck shortStay=new GuestFlowCheck().room(1,2,3,3);
        shortStay.form.put("guestUntil-1",new String[]{shortStay.day.plusDays(1).toString()});
        shortStay.test("20",false,200000);
        GuestFlowCheck two=new GuestFlowCheck().room(1,2,4,3);
        two.details.get(0).put("ActualAdults",2);
        two.form.put("departCount-1-adults",new String[]{"1"});
        two.form.put("departOn-1-adults",new String[]{two.day.plusDays(1).toString()});
        two.test("37-one-early-one-full",false,800000);
        if(!two.departures.equals(List.of(two.day.plusDays(1)+":1:0:0",two.day.plusDays(3)+":1:0:0")))
            throw new AssertionError(two.departures);
        GuestFlowCheck mixed=new GuestFlowCheck().room(1,2,4,3);
        mixed.details.get(0).put("ActualAdults",2);
        mixed.update.parties.put(1,new OnlineArrivalParty(4,1,1));
        String first=mixed.day.plusDays(1).toString(),second=mixed.day.plusDays(2).toString();
        mixed.form.put("departCount-1-adults",new String[]{"1","1"});
        mixed.form.put("departOn-1-adults",new String[]{second,first});
        mixed.form.put("departCount-1-children",new String[]{"1"});
        mixed.form.put("departOn-1-children",new String[]{first});
        mixed.test("37-mixed",false,700000);
        if(!mixed.departures.equals(List.of(first+":1:1:0",second+":1:0:0",mixed.day.plusDays(3)+":0:0:1")))
            throw new AssertionError(mixed.departures);
        for (String invalid : List.of("3","0","-1")) {
            GuestFlowCheck bad=new GuestFlowCheck().room(1,2,4,3);
            bad.details.get(0).put("ActualAdults",2);
            bad.form.put("departCount-1-adults",new String[]{invalid});
            bad.form.put("departOn-1-adults",new String[]{first});
            try {
                GuestFees.post(bad.connection(),1,1,bad.update,bad.form,false);
                throw new AssertionError("Accepted invalid departure");
            } catch (IllegalArgumentException ex) {
                if(!ex.getMessage().contains("Số khách rời riêng") || !bad.departures.isEmpty()) throw ex;
            }
        }
        GuestFlowCheck back=new GuestFlowCheck().room(1,2,3,2);
        back.previous.addAll(repeat.previous);
        back.test("23",false,0);
        GuestFlowCheck extension=new GuestFlowCheck().room(1,2,3,3);
        extension.extensions.add(Map.of("ExtensionFrom",extension.day.plusDays(2),"ExtensionTo",extension.day.plusDays(3),
            "GuestBase",BigDecimal.valueOf(1500000),"GuestIncluded",2,"UnitPrice",BigDecimal.valueOf(1500000),"ChargeID",10));
        extension.test("26",false,700000);
        // TC36: three adults in the original stay, only two continue.
        for(int infants=0; infants<=1; infants++){
            GuestFlowCheck partial=new GuestFlowCheck().room(1,2,3,3);
            partial.details.get(0).put("ActualAdults",3);
            partial.previous.add(Map.of("GuestFrom",partial.day,"GuestTo",partial.day.plusDays(2),
                    "UnitPrice",BigDecimal.valueOf(200000)));
            partial.extensions.add(Map.of("ExtensionFrom",partial.day.plusDays(2),"ExtensionTo",partial.day.plusDays(3),
                    "GuestBase",BigDecimal.valueOf(1000000),"GuestIncluded",2,"GuestAdults",2,"GuestChildren",0,
                    "GuestInfants",0,"UnitPrice",BigDecimal.valueOf(1000000),"ChargeID",15));
            partial.update.parties.put(1,new OnlineArrivalParty(3,1-infants,infants));
            partial.test(infants==1?"36-infant":"36-child",false,infants==1?0:300000);
        }
        // One adult continues. A child then joins for free. A further adult
        // uses the last included place, making the child chargeable.
        GuestFlowCheck after=new GuestFlowCheck().room(1,2,3,3);
        after.details.get(0).put("ActualAdults",2);
        after.details.get(0).put("ActualChildren",1);
        after.update.parties.put(1,new OnlineArrivalParty(3,1,0));
        after.extensions.add(Map.of("ExtensionFrom",after.day.plusDays(2),"ExtensionTo",after.day.plusDays(3),
                "GuestBase",BigDecimal.valueOf(1000000),"GuestIncluded",2,"GuestAdults",1,"GuestChildren",0,
                "ConfirmedChange",1,"UnitPrice",BigDecimal.valueOf(1000000),"ChargeID",16));
        after.changes.add(Map.of("ChangeID",1,"Adults",2,"EffectiveFrom",after.day,"ExpectedDeparture",after.day.plusDays(2)));
        after.changes.add(Map.of("ChangeID",2,"Children",1,"EffectiveFrom",after.day,"ExpectedDeparture",after.day.plusDays(3)));
        after.previous.add(Map.of("GuestFrom",after.day,"GuestTo",after.day.plusDays(2),"UnitPrice",BigDecimal.valueOf(100000)));
        after.test("36-later-arrival",false,500000);
        GuestFlowCheck pending=new GuestFlowCheck().room(1,2,3,2);
        pending.qr=true;
        pending.test("32",false,-1);
        GuestFlowCheck closed=new GuestFlowCheck().room(1,2,3,2);
        closed.details.get(0).put("HandedBackAt",closed.day);
        closed.test("34",false,-1);
        GuestFlowCheck returned=new GuestFlowCheck().room(1,2,3,2);
        returned.details.get(0).put("StayEndedAt",returned.day);
        returned.test("34-ended",false,-1);
        GuestFlowCheck changedPrice=new GuestFlowCheck().room(1,2,3,2);
        changedPrice.details.get(0).put("Capacity",5);
        changedPrice.extensions.add(Map.of("ExtensionFrom",changedPrice.day.plusDays(1),"ExtensionTo",changedPrice.day.plusDays(2),
            "GuestBase",BigDecimal.valueOf(1500000),"GuestIncluded",2,"UnitPrice",BigDecimal.valueOf(1500000),"ChargeID",20));
        changedPrice.test("35-original-200k-extension-300k",false,500000);
        // Four guests redistributed 3+1. A fifth arrives in room 502.
        GuestFlowCheck group=new GuestFlowCheck().room(1,2,3,2).room(2,2,1,2);
        group.test("14a",true,0);
        group.details.get(0).put("ActualAdults",3);
        group.details.get(1).put("ActualAdults",1);
        group.update.parties.remove(1);
        group.update.parties.put(2,new OnlineArrivalParty(2,0,0));
        group.test("14b",false,400000);
        GuestFlowCheck reverse=new GuestFlowCheck().room(1,2,1,2).room(2,2,3,2);
        reverse.test("14-reverse",true,0);
        reverse.update.parties.remove(2);
        reverse.update.parties.put(1,new OnlineArrivalParty(3,0,0));
        reverse.test("14-six",false,800000);
        GuestFlowCheck split=new GuestFlowCheck().room(1,2,3,2).room(2,2,1,2);
        split.details.get(1).put("RoomTypeID",2);
        split.test("14-different-type",true,400000);
        new GuestFlowCheck().room(1,2,3,2).room(2,2,1,1).test("14-different-dates",true,400000);
        GuestFlowCheck kids=new GuestFlowCheck().room(1,2,2,2).room(2,1,1,2);
        kids.details.get(1).put("BookedChildren",1);
        kids.update.parties.put(1,new OnlineArrivalParty(2,1,0));
        kids.test("14-child",true,0);
        kids.update.parties.remove(1);
        kids.update.parties.put(2,new OnlineArrivalParty(1,1,0));
        kids.test("14-child-return",false,200000);
        GuestFlowCheck renew=new GuestFlowCheck().room(1,2,3,2).room(2,2,1,2);
        renew.test("14-renew",true,0);
        renew.update.parties.remove(1);
        renew.update.parties.put(2,new OnlineArrivalParty(2,0,0));
        renew.details.get(1).put("CheckOutDate",renew.day.plusDays(3));
        renew.extensions.add(Map.of("ExtensionFrom",renew.day.plusDays(2),"ExtensionTo",renew.day.plusDays(3),
            "GuestBase",BigDecimal.valueOf(1000000),"GuestIncluded",2,"UnitPrice",BigDecimal.valueOf(1000000),"ChargeID",15));
        renew.test("14-renew-separate",false,400000);
        GuestFlowCheck later=new GuestFlowCheck().room(1,2,1,2).room(2,2,2,2);
        later.test("14-late",true,0);
        later.update.parties.put(1,new OnlineArrivalParty(2,0,0));
        later.test("14-late-free",false,0);
    }
}
