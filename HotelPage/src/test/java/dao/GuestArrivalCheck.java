package dao;

import java.util.List;
import java.util.Map;

public final class GuestArrivalCheck {
    private static void reject(Runnable action) {
        try {
            action.run();
        } catch (IllegalArgumentException expected) {
            return;
        }
        throw new AssertionError("Cần từ chối thao tác");
    }
    private static void expect(String code, String message, Runnable action) {
        try {
            action.run();
        } catch (IllegalArgumentException ex) {
            if (!ex.getMessage().contains(message)) throw new AssertionError(code,ex);
            System.out.println("PASS "+code);
            return;
        }
        throw new AssertionError(code);
    }
    private static Map<String,String[]> form(int adults,int kids,int babies,String mode) {
        return Map.of("party-1-adults",new String[]{String.valueOf(adults)},
                "party-1-children",new String[]{String.valueOf(kids)},
                "party-1-infants",new String[]{String.valueOf(babies)},
                "guestMode",new String[]{mode});
    }
    public static void main(String[] args) {
        OnlineArrivalParty booked=new OnlineArrivalParty(2,0,0);
        OnlineStayArrivals arrivals=new OnlineStayArrivals(List.of(
            new OnlineStayArrivals.Room(1,301,7,2,2,booked,booked,5,1,1,6)),2);
        if (arrivals.changes(form(3,0,0,"add")).counts.get(1)!=3
                || arrivals.changes(form(5,1,1,"add")).counts.get(1)!=7
                || arrivals.changes(form(1,0,0,"leave")).counts.get(1)!=1
                || !arrivals.changes(form(2,0,0,"add")).counts.isEmpty())
            throw new AssertionError("Sai tổng khách");
        reject(()->arrivals.changes(form(6,0,0,"add")));
        reject(()->arrivals.changes(form(5,2,0,"add")));
        reject(()->arrivals.changes(form(3,0,2,"add")));
        reject(()->arrivals.changes(form(1,0,0,"add")));
        reject(()->arrivals.changes(form(0,0,0,"leave")));
        expect("30 children alone", "người lớn", ()->new OnlineArrivalParty(0,1,0).verify(booked,5,1,1,6,301));
        expect("30 infant alone", "người lớn", ()->new OnlineArrivalParty(0,0,1).verify(booked,5,1,1,6,301));
        expect("31 missing reason","lý do",()->arrivals.changes(form(1,0,0,"correct")));
        var corrected=new java.util.HashMap<>(form(1,0,0,"correct"));
        corrected.put("correctionReason",new String[]{"   "});
        expect("31 blank reason","lý do",()->arrivals.changes(corrected));
        corrected.put("correctionReason",new String[]{"Nhập nhầm"});
        if(!arrivals.changes(corrected).audit.contains("Nhập nhầm"))throw new AssertionError("31 audit");
        reject(()->arrivals.changes(form(1,0,0,"correct")));
        OnlineStayArrivals.Room r = new OnlineStayArrivals.Room(1,301,7,2,2,booked,booked,5,1,1,6);
        OnlineStayArrivals active = new OnlineStayArrivals(List.of(r),2);
        r.revision=10;
        var submitted = new java.util.HashMap<>(form(3,0,0,"add"));
        reject(()->active.changes(submitted));
        submitted.put("was-1", new String[]{(String)active.roomViews().get(1).get("snapshot")});
        if(active.changes(submitted).counts.get(1)!=3) throw new AssertionError("Fresh form");
        var second = new OnlineStayArrivals.Room(1,301,7,2,3,booked,new OnlineArrivalParty(3,0,0),5,1,1,6);
        second.revision=11;
        var changed = new OnlineStayArrivals(List.of(second),3);
        expect("33 second staff stale form","đã thay đổi",()->changed.changes(submitted));
        submitted.put("was-1",new String[]{(String)changed.roomViews().get(1).get("snapshot")});
        if(!changed.changes(submitted).counts.isEmpty()) throw new AssertionError("33 duplicate");
        submitted.put("was-1",new String[]{(String)active.roomViews().get(1).get("snapshot")});
        r.revision=12;
        reject(()->active.changes(submitted));
        OnlineStayArrivals pair=new OnlineStayArrivals(List.of(
                new OnlineStayArrivals.Room(1,301,7,2,2,booked,booked,5,1,1,6),
                new OnlineStayArrivals.Room(2,302,7,2,2,booked,booked,5,1,1,6)),4);
        var over=new java.util.HashMap<>(form(6,0,0,"add"));
        over.put("party-2-adults",new String[]{"2"});
        reject(()->pair.changes(over));
        System.out.println("PASS 15 room limits, 33 stale and missing revisions");
    }
}
