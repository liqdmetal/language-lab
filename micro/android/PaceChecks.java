package lab.pocket;

import java.util.*;
import java.time.*;

public final class PaceChecks {
    static final LocalDate TODAY=LocalDate.of(2027,1,5);
    static final Map<String,Object> data=new HashMap<>();
    static Pace read(long now,int boot) {return new Pace(new Staff(data,TODAY,now),data,now,boot);}
    static void check(boolean b) {if(!b)throw new AssertionError();}
    static void reject(Runnable r) {
        try {r.run();throw new AssertionError("Expected refusal");}catch(IllegalArgumentException ok) {}
    }
    static void task(int id,int estimate,int actual) {
        Staff.Task t=new Staff.Task(id,"Sample",TODAY,TODAY,false);
        t.minutes=estimate;
        if(actual>0) {t.done=TODAY;data.put(Pace.SAMPLE+id,actual);}
        data.put("t/"+id,t.encode());
    }
    public static void main(String[] args) {
        task(1,10,0);task(2,10,12);task(3,10,15);
        Pace start=read(1000,3);check(start.planned(start.task("1"))==10);
        data.put(Pace.TIMER,start.timer(start.task("one"),true));
        reject(()->read(30000,3).measured());
        Pace pause=read(121000,3);check(pause.measured()==2);
        data.put(Pace.TIMER,pause.timer(pause.active,false));
        Pace after=read(421000,3);check(after.measured()==2 && !after.running);
        check(Pace.remaining(1201000,421000)==13 && Pace.remaining(1000,421000)==0);
        data.put(Pace.TIMER,after.timer(after.active,true));
        Pace resume=read(481000,3);check(resume.measured()==3);
        reject(()->read(481000,4).measured());
        reject(()->read(90000000,3).measured());
        Pace rebooted=read(481000,4);
        check(rebooted.timer(rebooted.active,true).endsWith("/0"));
        task(4,10,120);
        Pace adjusted=read(481000,3);check(adjusted.planned(adjusted.task("1"))==15);
        adjusted.adapt();
        check(adjusted.task("1").minutes==12 && new TimePlan(adjusted.list,12).used==12);
        check(read(481000,3).task("1").minutes==10);
        Pace over=read(1500000,3);over.adapt();
        check(over.active.overrun && new TimePlan(over.list,20).chosen.isEmpty());
        task(5,10,120);task(6,10,120);Pace capped=read(481000,3);check(capped.planned(capped.task("1"))==30);
        data.clear();
        task(1,10,1);task(2,20,1);task(3,30,1);task(4,0,9);
        task(5,10,0);Pace low=read(0,0);check(low.planned(low.task("5"))==5 && low.count==3);
        data.clear();
        for(int i=1;i<=3;i++)task(i,15,25);
        task(4,15,0);Pace repeated=read(0,0);
        check(repeated.planned(repeated.task("4"))==25);
        Staff.Task other=new Staff.Task(5,"Errand",TODAY,null,false);other.minutes=15;
        check(repeated.planned(other)==15);
        data.clear();
        for(int i=1;i<=3;i++) {
            Staff.Task past=new Staff.Task(i,"Review "+i,TODAY,null,false);
            past.group="reviews";past.done=TODAY;past.minutes=20;
            data.put("t/"+i,past.encode());data.put(Pace.SAMPLE+i,45);
        }
        data.put("next",4);
        Staff view=new Staff(data,TODAY,0);
        view.draft("add task check budget takes 20 minutes in group reviews");
        data.put(view.key,view.value);
        Pace grouped=read(0,0);
        check(grouped.planned(grouped.task("4"))==45 && grouped.planned(other)==15);
        System.out.println("PASS pace, interruptions, elapsed budget, reboot, overrun, original estimates and bounds");
    }
}
