package lab.pocket;

import java.time.*;
import java.util.*;

public final class WorkStyleChecks {
    private static final ZonedDateTime NOW=ZonedDateTime.of(2027,1,2,9,0,0,0,ZoneId.of("America/Denver"));
    private static void check(boolean ok,String why) {if(!ok)throw new AssertionError(why);}
    private static void reject(Runnable run) {
        try {run.run();throw new AssertionError("expected rejection");}
        catch(IllegalArgumentException expected) { /* expected */ }
    }
    private static WorkStyle style(String... commands) {
        Map<String,String> data=new HashMap<>();
        for(String command:commands) {
            check(WorkStyle.handles(command),"route");
            data=new WorkStyle.Edit(command,data,0).values;
        }
        return new WorkStyle(data);
    }
    public static void main(String[] args) {
        String hours="set working hours 9 am to 5 pm",family="set family time 12 pm to 1 pm";
        String rest="set minimum break five minutes",focus="set focus time 9 am to 11 am";
        WorkStyle style=style(hours,family,rest,focus,"set peak energy 2 pm to 3 pm");
        check(style.active(LocalTime.of(9,0)) && !style.active(LocalTime.of(11,0)) &&
            style.active(LocalTime.of(14,0)) && style.pause==5,"daily preferences");
        check(!style(hours,"clear working hours").bounded() && !style(hours,"reset work preferences").bounded(),"reset");
        reject(()->style("set working hours 5 pm to 9 am"));
        reject(()->style("set minimum break 0 minutes"));
        reject(()->style("clear family time tomorrow"));
        WorkStyle.Edit e=new WorkStyle.Edit(hours,Collections.emptyMap(),100);
        check(!e.valid(e.values,101) && !e.valid(Collections.emptyMap(),120100)
            && e.valid(Collections.emptyMap(),101) && !e.valid(Collections.emptyMap(),102),"review");
        check(!style.allowsSuggestions(LocalTime.of(8,59)) && style.allowsSuggestions(LocalTime.of(9,0))
            && !style.allowsSuggestions(LocalTime.NOON) && style.allowsSuggestions(LocalTime.of(13,0))
            && !style.allowsSuggestions(LocalTime.of(17,0)),"home boundaries");
        Availability day=new Availability(NOW,style,0);
        check(day.minutes==180 && day.later.size()==1 && day.later.get(0).minutes==240,"family split");
        check(new Availability(NOW.minusHours(1),style,0).later.size()==2,"before work");
        check(new Availability(NOW.plusHours(8),style,0).minutes==0,"after work");
        check(new Availability(NOW.plusHours(3),style,0).minutes==0,"family");
        check(new Availability(NOW.plusHours(4),style,30).minutes==30,"end exclusive");
        check(new Availability(NOW,style,15).later.isEmpty(),"budget cap");
        Availability.Request request=new Availability.Request("calendar agenda with 10 minutes travel",NOW);
        Availability meeting=new Availability(NOW,request,Arrays.asList(
            new Availability.Block(NOW.plusHours(2).toInstant(),NOW.plusMinutes(210).toInstant(),false)),style);
        check(meeting.minutes==110 && meeting.later.size()==1 && meeting.later.get(0).minutes==240,"travel only on events");
        Availability manual=new Availability(NOW,new Availability.Request("agenda before 2 pm",NOW),Collections.emptyList(),style);
        check(manual.minutes==180 && manual.later.get(0).minutes==60,"manual horizon");
        Agenda.Item ten=new Agenda.Item(7,null,10,0,"Short");
        List<Agenda.Item> pair=Arrays.asList(ten,ten);
        check(new Agenda(pair,24,5).count==1 && new Agenda(pair,25,5).used==25,"break exact fit");
        Availability split=new Availability(NOW,style("set family time 9:10 am to 9:12 am",rest),25);
        Protection p=new Protection(split,NOW.getZone(),pair,false);
        check(p.planned==1 && p.postponed==1 && p.report.contains("09:15 MST") && !p.report.contains("Live"),"cross-gap spacing");
        Map<String,Object> tasks=new HashMap<>();
        for(int id=1;id<=3;id++) {
            Staff.Task t=new Staff.Task(id,"Task "+id,NOW.toLocalDate(),null,id==3);
            t.minutes=id==2?30:5;
            tasks.put("t/"+id,t.encode());
        }
        Pace pace=new Pace(new Staff(tasks,NOW.toLocalDate(),100),tasks,100,2);
        List<Agenda.Item> items=Agenda.ranked(pace,new MissionBoard(Collections.emptyMap(),NOW.toLocalDate(),0),
            new Habits(Collections.emptyMap(),Collections.emptyMap(),9),true);
        check(items.get(0).text.contains("Task 3") && items.get(1).minutes==30,"urgent wins focus tie");
        ZonedDateTime spring=ZonedDateTime.of(2027,3,14,1,0,0,0,NOW.getZone());
        reject(()->new Availability(spring,style("set family time 2 am to 3 am"),0));
        reject(()->new Availability(spring.plusDays(238),style("set working hours 1 am to 9 am"),0));
        System.out.println("PASS work preferences, review, protection, travel, focus, breaks, bounds and DST");
    }
}
