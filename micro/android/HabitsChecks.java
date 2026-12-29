package lab.pocket;

import java.time.LocalDate;
import java.util.*;

public final class HabitsChecks {
    static final LocalDate DAY=LocalDate.of(2027,1,5);
    static final Map<String,Object> tasks=new HashMap<>(),prefs=new HashMap<>();
    static final Map<Integer,Long> hidden=new HashMap<>();
    static void check(boolean ok) {if(!ok)throw new AssertionError();}
    static Habits model(int hour) {return new Habits(prefs,hidden,hour);}
    static void record(int minutes,Habits.Response response) {
        Habits h=model(13);String key=h.key(minutes);
        if(key!=null)prefs.put(key,h.updated(key,response));
    }
    static Pace read() {return new Pace(new Staff(tasks,DAY,1000),tasks,1000,1);}
    static Suggestion pick(int hour) {return Suggestion.pick(read(),0,"","",false,model(hour));}
    static void task(int id,int minutes,LocalDate date,boolean urgent) {
        Staff.Task t=new Staff.Task(id,"Private "+id,DAY,date,urgent);
        t.minutes=minutes;t.group="private";tasks.put("t/"+id,t.encode());
    }
    public static void main(String[] args) {
        task(1,8,DAY,false);task(2,25,DAY,false);
        record(25,Habits.Response.START);
        check(prefs.isEmpty() && pick(13).task.id==1);
        prefs.put(Habits.ENABLED,true);
        check(model(11).key(10).equals("0/0") && model(12).key(11).equals("1/1"));
        check(model(17).key(30).equals("1/1") && model(18).key(31).equals("2/2"));
        check(model(13).key(0)==null);
        for(int i=0;i<2;i++)record(25,Habits.Response.START);
        Suggestion old=pick(13);check(old.task.id==1);
        record(25,Habits.Response.START);
        check(pick(13).task.id==2 && pick(13).heading.contains("choices"));
        check(!old.validForReview(read(),read(),0,"","",false,model(13)));
        check(pick(10).task.id==1 && pick(19).task.id==1);
        check(Suggestion.pick(read(),601000,"","",false,model(13)).task.id==1);
        task(1,8,DAY,true);check(pick(13).task.id==1);
        task(1,8,DAY.minusDays(1),false);check(pick(13).task.id==1);
        task(1,8,DAY,false);
        hidden.put(2,1001L);check(pick(13).task.id==1);
        hidden.put(2,1000L);check(pick(13).task.id==2);
        for(int i=0;i<90;i++)record(25,Habits.Response.LATER);
        check(pick(13).task.id==1 && model(13).score(25)<0);
        for(int i=0;i<90;i++)record(25,Habits.Response.START);
        check(pick(13).task.id==2 && model(13).score(25)>0);
        for(int i=0;i<90;i++)record(25,Habits.Response.SKIP);
        check(pick(13).task.id==1 && prefs.size()==2 && !prefs.toString().contains("private"));
        prefs.clear();hidden.clear();
        check(pick(13).task.id==1 && model(13).summary().contains("off"));
        System.out.println("PASS habits opt-in, threshold, time bands, deadlines, urgency, fit, expiry, decay and reset");
    }
}
