package lab.pocket;

import java.time.*;
import java.util.*;

public final class TimeChecks {
    private static final LocalDate TODAY=LocalDate.of(2027,1,5);
    private static final Map<String,Object> data=new HashMap<>();
    static Staff staff() {return new Staff(data,TODAY,0);}
    static void check(boolean b) {if(!b)throw new AssertionError();}
    static void reject(Runnable action) {
        try {action.run();throw new AssertionError("Expected refusal");}catch(IllegalArgumentException ok) {}
    }
    static void apply(String text) {
        check(Staff.handles(Engine.key(text)));
        Staff v=staff();v.draft(text);v.approve(data,TODAY,1);
        data.put(v.key,v.value);data.put("next",v.next);
    }
    // Independent enumeration of small lists. Compare counts in priority order then membership.
    static int group(Staff.Task t) {
        if(t.due!=null && t.due.isBefore(TODAY))return t.urgent?0:1;
        if(TODAY.equals(t.due))return t.urgent?2:3;
        if(t.urgent)return 4;
        return TODAY.plusDays(1).equals(t.due)?5:6;
    }
    static void crossCheck() {
        Random r=new Random(690);
        for(int trial=0;trial<128;trial++) {
            data.clear();
            for(int i=1;i<=8;i++) {
                Staff.Task task=new Staff.Task(i,"test",TODAY,r.nextBoolean()?null:TODAY.plusDays(r.nextInt(4)-1),r.nextBoolean());
                task.minutes=r.nextInt(25);
                data.put("t/"+i,task.encode());
            }
            Staff v=staff();
            int limit=1+r.nextInt(60),best=0;
            String high="";
            for(int mask=0;mask<256;mask++) {
                int cost=0;char[] order=new char[15];
                for(int i=0;i<8;i++)if((mask&(1<<i))!=0) {
                    Staff.Task t=v.open.get(i);
                    cost+=t.minutes==0?limit+1:t.minutes;
                    order[group(t)]++;order[7+i]++;
                }
                String key=new String(order);
                if(cost<=limit && key.compareTo(high)>0) {best=mask;high=key;}
            }
            TimePlan plan=new TimePlan(v,limit);
            int actual=0;
            for(Staff.Task t:plan.chosen)actual|=1<<v.open.indexOf(t);
            check(best==actual && plan.used<=limit);
        }
    }
    public static void main(String[] args) {
        ZonedDateTime now=ZonedDateTime.parse("2027-01-05T14:39:01Z");
        check(TimePlan.budget("plan until 3 pm",now)==20);
        check(TimePlan.budget("i have twenty minutes",now)==20);
        check(TimePlan.budget("what fits in twenty-five minutes",now)==25);
        check(TimePlan.budget("what can i finish in half an hour",now)==30);
        check(TimePlan.budget("plan for 2 hours",now)==120);
        for(String q:new String[]{"plan until 2 pm","i have 0 minutes","plan 25 hours","i have -3 minutes",
                "what fits in 30 minutes then delete task 1","plan 5.5 minutes","plan five ten minutes"})
            reject(()->TimePlan.budget(q,now));
        check(new TimePlan(staff(),10).chosen.isEmpty());
        data.put("t/1","2026-12-24|2026-12-30||true|Old | task");data.put("next",2);
        check(new TimePlan(staff(),20).unknown==1 && staff().list(false).contains("Old | task"));
        apply("estimate task one at 35 minutes");
        apply("add task big due today takes 18 minutes");
        apply("add task small takes 8 minutes due today");
        apply("add task other due today takes 12 minutes");
        apply("add urgent task unknown");
        TimePlan p=new TimePlan(staff(),20);
        check(p.used==20 && p.chosen.size()==2 && p.chosen.get(0).id==3 && p.chosen.get(1).id==4);
        check(p.report().contains("too long") && p.report().contains("estimate needed"));
        apply("estimate 1 19 min");check(new TimePlan(staff(),20).used==19);
        apply("done 1");reject(()->staff().draft("estimate 1 2 minutes"));
        check(new TimePlan(staff(),20).chosen.get(0).id==3);
        apply("reopen 1");check(staff().open.get(0).minutes==19);
        reject(()->staff().draft("add task test takes 0 minutes"));
        crossCheck();
        data.clear();
        for(int i=1;i<=100;i++)apply("add task demo "+i+" takes 10 minutes");
        Staff full=staff();long start=System.nanoTime();
        TimePlan plan=new TimePlan(full,1440);
        long elapsed=System.nanoTime()-start;
        check(plan.chosen.size()==100 && plan.used==1000);
        System.out.println("PASS time planning, legacy tasks, 128 exhaustive comparisons, 100-task solve_ns="+elapsed);
    }
}
