package dao;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Run directly without SQL Server. Amounts are in VND. */
public final class ExtensionOffsetCheck {
    private static BigDecimal v(int amount) {
        return BigDecimal.valueOf(amount);
    }

    private static Map<String,Object> request(int id,int amount) {
        return Map.of("ChargeID",id,"CancelRequestKey",UUID.randomUUID().toString(),"ExtensionRequestAmount",v(amount));
    }

    private static void expect(Map<?,?> plan,String field,int expected) {
        if (((BigDecimal)plan.get(field)).compareTo(v(expected))!=0)
            throw new AssertionError(field+" expected "+expected+" in "+plan);
    }

    public static void main(String[] args) throws Exception {
        List<Map<String,Object>> requests=List.of(request(1,2000));
        Map<String,Object> full=StayExtensionDAO.offsetPlan(v(2000),v(4000),v(2000),v(0),requests);
        expect(full,"applied",2000);
        expect(full,"waitingLeft",0);
        expect(full,"authorizedUsed",0);
        try {
            StayExtensionDAO.applyOffsets(null,1,1,"test",full,false);
            throw new AssertionError("Missing consent accepted");
        } catch (IllegalArgumentException expected) {
            // No database access should occur before consent.
        }
        Map<String,Object> less=StayExtensionDAO.offsetPlan(v(2000),v(4000),v(4000),v(0),requests);
        expect(less,"pendingUsed",2000);
        expect(less,"waitingLeft",0);
        Map<String,Object> partial=StayExtensionDAO.offsetPlan(v(2000),v(6000),v(2000),v(0),List.of(request(2,4000)));
        expect(partial,"waitingLeft",2000);
        expect((Map<?,?>)((List<?>)partial.get("offsetChanges")).get(0),"left",2000);
        Map<String,Object> multi=StayExtensionDAO.offsetPlan(v(2000),v(8000),v(4500),v(1000),
                List.of(request(3,2000),request(4,3000)));
        expect(multi,"authorizedUsed",1000);
        expect(multi,"pendingUsed",3500);
        List<?> changes=(List<?>)multi.get("offsetChanges");
        expect((Map<?,?>)changes.get(0),"left",0);
        expect((Map<?,?>)changes.get(1),"left",1500);
        Map<String,Object> approved=StayExtensionDAO.offsetPlan(v(2000),v(4000),v(2000),v(2000),List.of());
        expect(approved,"authorizedUsed",2000);
        if (full.equals(approved)) throw new AssertionError("Stale quote still valid");
        Map<String,Object> settled=StayExtensionDAO.offsetPlan(v(2000),v(2000),v(2000),v(0),List.of());
        expect(settled,"applied",0);
        StayExtensionDAO.applyOffsets(null,1,1,"test",settled,false);
        System.out.println("PASS extension offsets: consent, full, short, partial, multiple, approved, settled");
    }
}
