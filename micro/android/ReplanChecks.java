package lab.pocket;

import java.time.LocalDate;
import java.util.*;

public final class ReplanChecks {
    private final Workflow w=new Workflow();
    private static final String MONTH="compare my spending with last month and remind me tomorrow";
    private static final String ONE="2027-01-03 45 food";
    private static final String TWO=ONE+"; 2026-12-05 5 books";
    private final Map<String,Object> saved=Collections.singletonMap("weekly","sum,average");
    private long now;
    private String send(String s) {return w.submit(s,saved,now,LocalDate.of(2027,1,5));}
    private static void check(boolean ok,String detail) {if(!ok)throw new AssertionError(detail);}
    private void begin(String goal,String data) {
        send(goal);check(w.offering(),goal);send("start");send(data);
        check(w.reviewing(),data);
    }
    private void test() {
        begin("review my numbers","4 5 12");
        check(send("replan median").contains("current input"),"retain fresh selection");
        check(send("accept changes").contains("4 5 12") && w.reviewing(),"selection rechecked");
        check(send("run").contains("Median\n5"),"revised first action");
        begin("review my numbers","4 5 12");send("run");
        String offer=send("replan median then count words");
        check(offer.contains("Sum (done)") && offer.contains("Median on same data")
            && !offer.contains("Average") && w.revised() && !w.reviewing(),offer);
        check(send("accept changes").contains("4 5 12") && w.reviewing(),"fresh review");
        check(send("run").contains("Paste your text"),"switch");
        check(send("replan sum").contains("Run this?") && w.reviewing(),"inert text");
        check(send("run").contains("Words\n2"),"new result");
        begin("review my numbers","4 5 12");send("run");send("run");
        check(send("replace input").contains("step 1") && w.revised(),"rewind");
        check(send("accept changes").contains("Enter numbers") && !w.reviewing(),"fresh numbers");
        check(!send("run").contains("Total"),"no prior approval");
        send("3 5");check(send("run").contains("Total\n8"),"replacement");send("cancel");
        begin("plan workflow sum then count words and extract dates","2 3");
        send("run");send("test document");send("run");
        check(send("replace input").contains("step 2"),"retain independent prefix");send("cancel");
        begin("find my largest category total",TWO);send("run");
        check(send("replan smallest category total").contains("Minimum on totals"),"typed substitute");
        check(send("accept changes").contains("45.00 5.00"),"typed results");
        check(send("run").contains("Minimum\n5.00"),"new goal");
        begin(MONTH,TWO);send("run");
        check(send("replan largest category total").contains("Reminder removed"),"explicit removal");
        send("accept changes");send("run");
        check(w.takeComparison()==null && "largest category total".equals(w.takeChoice()) && w.takeChoice()==null,"one credit");
        send(MONTH);send("start");send(ONE);
        check(w.fallback() && !w.reviewing(),"missing month");
        check(send("use available rows").contains("No comparison or reminder") && w.revised(),"narrowing");
        check(send("accept changes").contains("Sum 1 entries") && w.reviewing(),"review fallback");
        check(send("run").contains("food 45.00") && w.takeComparison()==null && w.takeChoice()==null,"no calendar");
        begin("find my largest category total",ONE);send("run");
        check(send("replan compare months").contains("Both months needed"),"missing producer rows");
        check(send("accept changes").contains("2026-12") && !w.reviewing(),"ask again");send("cancel");
        begin("review my numbers","3 5");send("run");send("replan median");
        send("yes");check(!w.active(),"stale yes");
        begin("review my numbers","3 5");send("run");send("replan sum and email results");
        check(!w.active() && !w.reviewing(),"partial request");
        begin("review my numbers","3 5");now+=90000;send("run");send("replan median");now+=30000;
        check(send("accept changes").contains("expired") && !w.active(),"source age");
        Map<String,Object> prefs=new HashMap<>();prefs.put("largest category total",3);
        check(PlanChoices.question(prefs).contains("Say compare months"),"off");
        prefs.put(PlanChoices.ENABLED,true);w.preferences(prefs);
        check(send("review my spending").contains("Say largest category total") && !w.offering(),"rank only");
        send("cancel");check(w.takeChoice()==null,"no credit");
        long[] samples=new long[100];
        for(int i=-10;i<samples.length;i++) {
            begin("review my numbers","3 5");send("run");
            long start=System.nanoTime();
            String result=send("replan median");
            long elapsed=System.nanoTime()-start;
            check(result.contains("Revised plan"),result);
            if(i>=0)samples[i]=elapsed;
            send("cancel");
        }
        Arrays.sort(samples);
        System.out.println("PASS replanning, correction, fallback, ranking and expiry median_us="+samples[49]/1000+" p95_us="+samples[94]/1000);
    }
    public static void main(String[] args) {new ReplanChecks().test();}
}
