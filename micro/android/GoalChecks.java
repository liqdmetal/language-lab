package lab.pocket;

import java.time.*;
import java.util.*;

public final class GoalChecks {
    private final Workflow w=new Workflow();
    private static final LocalDate DAY=LocalDate.of(2027,1,5);
    private final Map<String,Object> saved=Collections.singletonMap("weekly","sum,average");
    private static final String ROWS="2027-01-02 12.50 shop; 2027-01-03 -2 shop; 2026-12-01 20 food";
    private static final String SPEND="compare my spending with last month and remind me tomorrow";
    private long now;
    private String send(String s) {return w.submit(s,saved,now,DAY);}
    private static void check(boolean ok,String msg) {if(!ok)throw new AssertionError(msg);}
    private String goal(String s) {
        check(w.handles(s),s);
        String plan=send(s);
        check(w.offering() && !w.reviewing() && w.takeChange()==null && plan.contains("Start plan?"),plan);
        return plan;
    }
    private void test() {
        for(String s:new String[]{"plan workflow sum and delete files","plan workflow sum then send it",
                "plan workflow sum and sum","plan workflow count words except titles","plan workflow sum then",
                "plan workflow sum and average and median and maximum and minimum",
                "plan workflow review my numbers then count words","plan workflow sum then remind me tomorrow",
                "compare my spending with last month and remind me tomorrow at 6",
                "compare my expenses against last month then count words","check my document for dates and send them",
                "plan workflow sum: 1 2","plan workflow run workflow weekly","plan workflow sum and pay rent"}) {
            check(w.handles(s),s);send(s);
            check(!w.active() && w.takeChange()==null && w.takeComparison()==null,s);
        }
        check(!w.handles("plan for 20 minutes") && !w.handles("sum and average: 2 3"),"legacy commands");
        check(send("review my spending").contains("Which spending"),"clarify");
        check(!w.offering() && !w.reviewing(),"no default");
        check(goal("largest category total").contains("Maximum on totals"),"dependency");
        send("start plan");check(!w.reviewing(),"no data");
        check(send(ROWS).contains("Run this?"),"first review");
        check(send("run").contains("10.50 20.00") && w.reviewing(),"typed link");
        check(send("run").contains("Maximum\n20.00") && !w.active(),"approved");
        goal("review my numbers");send("yes");check(!w.active(),"explicit start");
        goal("review my document");send("cancel");check(!w.active(),"cancel");
        goal("check my document for dates and duplicate lines");
        send("start");send("2027-01-05\nabc\nabc");
        check(send("run").contains("Duplicate lines on same data"),"reuse");
        check(send("run").contains("abc") && !w.active(),"duplicate result");
        goal("plan workflow sum and average then count words");
        send("start");send("4 8");send("run");
        check(send("run").contains("Paste your text") && !w.reviewing(),"new input");
        send("sample document");check(send("run").contains("Words\n2"),"new result");
        goal("how many days and weekdays until my deadline");
        send("start plan");send("2027-01-01 2027-01-08");
        check(send("run").contains("Weekdays on same data") && send("run").contains("Weekdays\n5"),"deadline");
        goal("how has my spending changed since last month");
        check(send("start").contains("2026-12"),"month prompt");send("cancel");
        goal("what is my largest category total");send("cancel");
        goal(SPEND);send("start");
        check(send("2027-01-01 5 food").contains("Both months") && !w.reviewing(),"missing month");
        check(send(ROWS).contains("Run this?"),"require review");
        check(send("run").contains("review separately") && w.takeComparison()==null,"no draft");
        check(send("run").contains("9.50 less") && !w.takeComparison().next().isEmpty(),"separate review");
        goal("review my deadline");now+=120000;check(send("start").contains("expired"),"timeout");
        goal("check my controls");check(w.submit("start",saved,now,DAY.plusDays(1)).contains("expired"),"day changed");
        long[] times=new long[100];
        for(int i=-10;i<times.length;i++) {
            long start=System.nanoTime();
            goal(SPEND);
            long elapsed=System.nanoTime()-start;
            if(i>=0)times[i]=elapsed;
            send("cancel");
        }
        Arrays.sort(times);
        System.out.println("PASS goal composition, missing inputs, review, refusal, expiry, median_us="+times[49]/1000+" p95_us="+times[94]/1000);
    }
    public static void main(String[] args) {new GoalChecks().test();}
}
