package lab.pocket;

import java.time.*;
import java.util.*;

public final class ProtectionChecks {
    private static final ZonedDateTime NOW=ZonedDateTime.of(2027,1,2,14,0,0,0,ZoneId.of("America/Denver"));
    private static Availability.Block block(int begin,int end) {
        return new Availability.Block(NOW.plusMinutes(begin).toInstant(),NOW.plusMinutes(end).toInstant(),false);
    }
    private static Agenda.Item item(int rank,int minutes,String name) {
        return new Agenda.Item(rank,null,minutes,0,name);
    }
    private static Protection plan(Availability free,Agenda.Item... items) {
        return new Protection(free,NOW.getZone(),Arrays.asList(items));
    }
    private static void check(boolean condition,String reason) {
        if(!condition)throw new AssertionError(reason);
    }
    public static void main(String[] args) {
        String command="protect my schedule";
        check(Protection.handles(command) && !Protection.handles("add task protect my schedule"),"route");
        Availability.Request manual=Protection.request(command+" before 3 pm with 15 minutes travel",NOW);
        Availability full=new Availability(NOW,manual,Collections.emptyList());
        Availability less=new Availability(NOW.plusSeconds(1),manual,Collections.emptyList());
        Agenda.Item work=item(3,45,"Invoice"),running=item(-1,45,"Running");
        check(plan(full,work).planned==1 && plan(less,work).risk==1 && less.later.isEmpty(),"shrinking manual cutoff");
        check(plan(less,running,item(7,1,"Minor")).planned==0,"timer blocks");
        check(plan(full,item(-1,0,"Timer")).report.contains("pausing"),"timer unknown");
        Availability.Request calendar=Protection.request(command+" with ten minutes travel",NOW);
        Availability free=new Availability(NOW,calendar,Arrays.asList(block(95,110),block(30,50),
            block(40,60),block(180,620),block(155,156)));
        check(free.minutes==20 && free.later.size()==3 && free.later.get(0).minutes==25
            && free.later.get(1).minutes==35 && free.later.get(2).minutes==14,"merged windows");
        Protection p=plan(free,item(1,20,"Call"),item(3,35,"Big"),item(4,10,"Small"),
            item(6,15,"Atlas"),item(7,14,"Last"),item(7,1,"No room"),item(7,0,"Unknown"));
        check(p.planned==1 && p.postponed==4 && p.risk==2,"shared capacity");
        check(p.report.contains("15:00 MST  Small") && p.report.contains("15:10 MST  Atlas")
            && p.report.indexOf("Small")<p.report.indexOf("Big") && p.report.contains("16:36 MST  Last"),"chronological");
        check(p.report.contains("No confirmed fit.\nNo room") && p.report.contains("Estimate needed.\nUnknown"),"review");
        check(!p.spoken.contains("Atlas") && !p.spoken.contains("Call"),"private speech");
        Availability busy=new Availability(NOW,calendar,Arrays.asList(block(-5,10),block(65,610)));
        check(plan(busy,work).planned==0 && plan(busy,work).postponed==1,"busy now");
        check(plan(busy,running).postponed==0,"never move active timer");
        check(plan(new Availability(NOW.plusMinutes(40),manual,Collections.emptyList())).report.contains("Wrap up"),"warning");
        System.out.println("PASS protection, shrinking windows, timers, privacy, overlaps, gap capacity and priority risk");
    }
}
