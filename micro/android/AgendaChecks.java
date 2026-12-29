package lab.pocket;

import java.time.*;
import java.util.*;

public final class AgendaChecks {
    private static final LocalDate DAY=LocalDate.of(2027,1,2);
    private final Map<String,Object> tasks=new HashMap<>(),missions=new HashMap<>(),learning=new HashMap<>();
    private void task(int id,String title,int minutes,LocalDate due) {
        Staff.Task task=new Staff.Task(id,title,DAY,due,false);
        task.minutes=minutes;
        tasks.put("t/"+id,task.encode());
    }
    private Agenda plan(int budget) {
        Pace p=new Pace(new Staff(tasks,DAY,600000),tasks,600000,2);
        return new Agenda(p,new MissionBoard(missions,DAY,0),new Habits(learning,Collections.emptyMap(),9),budget);
    }
    private static void check(boolean ok,String why) {if(!ok)throw new AssertionError(why);}
    private static void reject(Runnable action) {
        try {action.run();throw new AssertionError("expected refusal");}
        catch(IllegalArgumentException expected) { /* expected */ }
    }
    private void test() {
        check(Agenda.handles("plan my day") && Agenda.handles("agenda until noon") &&
            !Agenda.handles("plan until noon") && !Agenda.handles("add task agenda"),"route");
        ZonedDateTime now=DAY.atTime(9,0,30).atZone(ZoneOffset.UTC);
        Agenda.Window w=new Agenda.Window("agenda until 10 am",now,0);
        check(w.left(DAY,0)==59 && w.left(DAY,30000)==59 && w.left(DAY,31000)==58,"clock");
        reject(()->w.left(DAY,3570000));
        reject(()->w.left(DAY.plusDays(1),0));
        reject(()->new Agenda.Window("agenda for 0 minutes",now,0));
        check(new Agenda.Window("plan my day for twenty minutes",now,100).left(DAY,60100)==19,"countdown");
        check(plan(0).report.contains("No open"),"empty");
        task(1,"Later",20,null);task(2,"Vendor",5,DAY);
        missions.put("atlas",new Mission("atlas","sum,average-on-same-data",1,DAY,DAY.minusDays(1),15).encode());
        missions.put("closed","v1|2026-01-01|1|sum");
        missions.put("bad","broken");
        Agenda a=plan(20);
        check(a.count==2 && a.used==20 && a.report.indexOf("atlas")<a.report.indexOf("Vendor")
            && a.report.contains("refresh input") && !a.report.contains("closed"),"mixed exact fit");
        check(!a.spoken.contains("atlas") && !a.spoken.contains("Vendor"),"private");
        check(plan(14).used==5 && plan(14).report.contains("Does not fit"),"skip long");
        tasks.put(Pace.TIMER,"1/2/300000/0");
        check(plan(30).used==30 && plan(30).report.contains("1. In progress"),"running first");
        check(plan(14).count==0,"running too long");
        tasks.put(Pace.TIMER,"1/2/300000/900000");
        check(plan(30).count==0 && plan(30).report.contains("estimate used up"),"overrun");
        tasks.clear();missions.clear();
        task(1,"Long",20,null);task(2,"Short",5,null);task(3,"Unknown",0,DAY);
        check(plan(0).count==3 && plan(20).report.contains("Estimate needed") && plan(20).used==20,"unknown");
        learning.put(Habits.ENABLED,true);learning.put("0/0",3);
        check(plan(20).used==5,"learned tie");
        task(1,"Long",20,DAY);
        check(plan(20).used==20,"deadline beats habit");
        for(int i=4;i<=100;i++)task(i,"Sample "+i,5,null);
        for(char c='a';c<='t';c++) {
            String key="job"+c;
            missions.put(key,new Mission(key,"sum",0,DAY.minusDays(3),null,10).encode());
        }
        long[] timings=new long[100];
        for(int i=-10;i<100;i++) {
            long start=System.nanoTime();
            Agenda result=plan(120);
            if(i>=0)timings[i]=System.nanoTime()-start;
            check(result.used==120 && result.count==11 && result.report.contains("2. Mission"),"capacity");
        }
        Arrays.sort(timings);
        System.out.println("PASS agenda 100 tasks + 20 missions median us "+timings[49]/1000+" p95 us "+timings[94]/1000);
    }
    public static void main(String[] args) {new AgendaChecks().test();}
}
