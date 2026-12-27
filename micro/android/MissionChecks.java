package lab.pocket;

import java.time.LocalDate;
import java.util.*;

public final class MissionChecks {
    private Workflow w=new Workflow();
    private final Map<String,Object> store=new HashMap<>();
    private LocalDate day=LocalDate.of(2026,12,31);
    private long now=400;
    private static void check(boolean ok,String why) {if(!ok)throw new AssertionError(why);}
    private String send(String raw) {
        w.missions(new HashMap<>(store));
        return w.submit(raw,Collections.emptyMap(),now,day);
    }
    private Mission.Change approve(boolean progress) {
        Mission.Change c=w.takeMissionChange();
        check(c!=null && c.progress==progress && c.valid(store,day,now),"missing change");
        check(!c.valid(store,day,now),"one shot");
        if(c.value==null)store.remove(c.name);else store.put(c.name,c.value);
        return c;
    }
    private void test() {
        send("new mission atlas to sum then count words");
        check(store.isEmpty() && !w.active(),"consent");approve(false);
        check(send("missions").contains("Next: Sum"),"next");
        send("resume mission atlas");send("start");send("117 222");
        check(w.takeMissionChange()==null,"unapproved");
        check(send("run").contains("339"),"sum");
        Mission.Change c=approve(true);
        check(c.value.equals("v1|2026-12-31|1|sum,count-words"),"metadata only");
        w=new Workflow();now=1;day=day.plusDays(1);
        String resume=send("resume mission");
        check(resume.contains("1/2") && resume.contains("Sum (done)") && !resume.contains("339"),resume);
        check(send("start plan").contains("Paste your text"),"skip independent");
        send("private sample");send("pause mission");
        check(!w.active() && store.get("atlas").equals(c.value),"pause");
        send("resume mission atlas");send("start");send("private sample");
        check(send("run").contains("analysis complete"),"complete");
        check(!approve(true).value.contains("private"),"no sample");
        check(send("resume mission atlas").contains("Analysis complete") && !w.active(),"no auto rerun");
        send("review my numbers");send("start");send("100 200");send("run");
        send("save mission weekly check");approve(false);
        day=day.plusDays(3);w=new Workflow();
        String linked=send("resume mission weekly check");
        check(linked.contains("refresh input") && !linked.contains("100 200"),linked);
        check(send("start").contains("Enter numbers") && !w.reviewing(),"renew");
        send("3 5");send("run");approve(true);
        send("replan median");check(w.takeMissionChange()==null,"no change before acceptance");
        send("accept changes");check(approve(true).value.endsWith("|1|sum,median-on-same-data"),"accepted revision");
        store.remove("weekly check");
        check(send("run").contains("changed") && w.takeMissionChange()==null,"revoked");
        send("new mission atlas to count words");check(w.takeMissionChange()==null,"collision");
        send("new mission single to count words");approve(false);
        send("resume mission single");send("start");send("forget mission atlas");
        check(w.reviewing() && w.takeMissionChange()==null,"text cannot delete");
        send("cancel");send("forget mission single");approve(false);
        send("forget mission atlas");c=w.takeMissionChange();
        check(!c.valid(store,day,now+120000) && !c.valid(store,day.plusDays(1),now),"expiry");
        store.put("atlas","v1|2027-01-01|4|sum");
        check(!c.valid(store,day,now) && send("resume mission atlas").contains("Invalid"),"change");
        for(String bad:new String[]{"v1|2027-01-01|0|sum,send","v1|2027-01-01|0|maximum-on-totals",
                "v1|not-a-day|1|sum","v2|2027-01-01|0|sum","v1|2027-01-01|0|sum,average,minimum,maximum,median"}) {
            store.put("atlas",bad);
            check(send("resume mission atlas").contains("Invalid") && !w.active(),bad);
        }
        send("forget mission atlas");approve(false);
        check(store.isEmpty(),"delete");
        store.put("recent","v1|2027-01-03|0|count-words");
        store.put("old","v1|2027-01-01|0|sum");
        store.put("done","v1|2026-01-01|1|sum");
        check(send("resume mission").startsWith("old ") && w.offering(),"oldest unfinished");
        send("cancel");
        Map<String,Object> routines=Collections.singletonMap("week","sum,average-on-same-data");
        w.submit("run workflow week",routines,now,day);
        w.submit("2 3",routines,now,day);
        w.submit("run",routines,now,day);
        check(w.submit("yes",routines,now,day.plusDays(1)).contains("expired"),"saved replay rollover");
        System.out.println("PASS durable missions, restart, date rollover, dependencies, consent, revisions, stale and corrupt records");
    }
    public static void main(String[] args) {new MissionChecks().test();}
}
