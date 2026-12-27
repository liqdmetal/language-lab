package lab.pocket;

import java.time.LocalDate;
import java.util.*;

public final class SuggestionChecks {
    private static final LocalDate DAY=LocalDate.of(2027,1,1);
    private static final Map<String,Object> data=new HashMap<>();
    private static Pace read(long now) {return new Pace(new Staff(data,DAY,now),data,now,1);}
    private static Staff.Task task(int id,LocalDate due,int minutes,String group) {
        Staff.Task t=new Staff.Task(id,"Sample "+id,DAY,due,false);
        t.minutes=minutes;t.group=group;data.put("t/"+id,t.encode());return t;
    }
    private static void check(boolean b) {if(!b)throw new AssertionError();}
    private static Suggestion pick(long end) {return Suggestion.pick(read(1000),end,"","",true);}
    public static void main(String[] args) {
        Map<String,Object> settings=new HashMap<>();
        check(!Suggestion.enabled(settings,DAY));
        settings.put(Suggestion.ENABLED,true);
        check(Suggestion.enabled(settings,DAY));
        settings.put(Suggestion.QUIET,DAY.toString());
        check(!Suggestion.enabled(settings,DAY) && Suggestion.enabled(settings,DAY.plusDays(1)));
        check(pick(0)==null);
        task(1,null,2,"work");
        check(pick(0)==null);
        check(Suggestion.pick(read(1000),0,"","work",true).task.id==1);
        check(Suggestion.pick(read(1000),0,"","",false).task.id==1);
        task(2,DAY,8,"home");task(3,DAY.minusDays(2),20,"work");
        check(pick(0).task.id==3 && pick(1000)==null);
        long end=481000;
        Suggestion offer=pick(end);
        check(offer.task.id==2 && offer.command.equals("start task 2"));
        check(offer.validForReview(read(1000),read(9000),end,"","",true));
        check(!offer.validForReview(read(1000),read(61000),end,"","",true));
        check(!offer.validForReview(read(1000),read(121000),end,"","",true));
        check(Suggestion.pick(read(1000),end,"work","",true).task.id==1);
        check(pick(end-1).task.id==1);
        task(2,DAY,0,"home");check(pick(end).task.id==1);
        check(!offer.validForReview(read(1000),read(9000),end,"","",true));
        task(2,DAY,8,"home");
        for(int i=4;i<=6;i++) {
            Staff.Task past=task(i,DAY,8,"home");
            past.done=DAY;data.put("t/"+i,past.encode());data.put(Pace.SAMPLE+i,12);
        }
        check(pick(end).task.id==1 && pick(721000).body.contains("12 min at your pace"));
        Pace p=read(1000);
        data.put(Pace.TIMER,p.timer(p.task("2"),true));
        check(pick(0).command.equals("timer status"));
        check(Suggestion.pick(read(1000),0,"work","",true)==null);
        p=read(121000);data.put(Pace.TIMER,p.timer(p.active,false));
        check(pick(end).command.equals("timer status") && pick(0).command.equals("resume"));
        check(pick(0).body.contains("10 min estimated left"));
        check(Suggestion.pick(read(1000),0,"home","",true).task.id==2);
        data.clear();
        task(7,null,2,"");
        Pace next=new Pace(new Staff(data,DAY.plusDays(1),0),data,0,1);
        check(Suggestion.pick(next,0,"","",true).heading.contains("Still open"));
        System.out.println("PASS opt-in, quiet day, carryover, priorities, time fit, exact-fit review, project scope, pace and timers");
    }
}
