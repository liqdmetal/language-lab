package lab.pocket;

import java.time.*;
import java.util.*;

public final class ChainChecks {
    private final Workflow w=new Workflow();
    private final Map<String,Object> saved=new HashMap<>();
    private static final LocalDate DAY=LocalDate.of(2027,1,5);
    private static final String ROWS="2027-01-02 12.50 shop; 2027-01-03 -2 shop; 2026-12-01 20 send mail";
    private static final String REMIND="compare months and remind me tomorrow";
    private long now;
    private String send(String command) {return w.submit(command,saved,now,DAY);}
    private static void check(boolean ok,String msg) {if(!ok)throw new AssertionError(msg);}
    private String run(String command) {
        String prompt=send(command);
        check(w.reviewing() && prompt.contains("Run this?"),prompt);
        return send("run");
    }
    private void test() {
        send("learn workflow ledger");
        check(!send("maximum on totals").contains("Run this"),"no producer");
        run("category totals: "+ROWS);
        check(!send("maximum on totals: 90").contains("Run this"),"mixed provenance");
        String preview=send("maximum on totals");
        check(preview.contains("10.50 20.00") && !preview.contains("send mail"),preview);
        send("run");send("finish example");
        run("category totals: "+ROWS.replace("12.50","15"));
        check(send("maximum").contains("differs"),"link not repeated");
        run("maximum on totals");
        Workflow.Change change=w.takeChange();
        check(change.value.equals("category-totals,maximum-on-totals"),"metadata only");
        saved.put("ledger",change.value);
        send("run workflow ledger");
        String next=run(ROWS.replace("12.50","37"));
        check(w.reviewing() && next.contains("35.00 20.00"),next);
        check(send("run").contains("Maximum\n35.00"),"derived result");
        saved.put("same","sum,average-on-same-data");
        send("run workflow same");check(run("12 18").contains("Average on same data"),"same");
        check(send("run").contains("15"),"same selection");
        send("run workflow same");run("5 6");saved.remove("same");
        check(send("run").contains("changed"),"revoked");
        for(String bad:new String[]{"sum-on-same-data,average","count-words,sum-on-same-data",
                "sum,maximum-on-totals","sum,compare-months","category-totals,compare-months,sum",
                "category-totals,send-mail","sum,sum-on-same-data"}) {
            saved.put("bad",bad);check(send("run workflow bad").contains("Invalid"),bad);
        }
        send("learn workflow monthly");
        for(int i=0;i<2;i++) {
            run("category totals: "+ROWS.replace("12.50",i==0?"16":"18"));
            run(REMIND);check(w.takeComparison()==null,"teaching cannot draft");
        }
        change=w.takeChange();check(change!=null,"comparison save");
        saved.put("monthly",change.value);
        send("run workflow monthly");run(ROWS);
        check(w.reviewing() && w.takeComparison()==null,"review first");
        String result=send("confirm");
        check(result.contains("9.50 less") && !result.contains("send mail"),result);
        Exchange e=w.takeComparison();
        check(w.takeComparison()==null && !e.next().isEmpty(),"one handoff");
        Owner event=e.draft(e.next(),"09:00",DAY.atStartOfDay(ZoneId.systemDefault()),now);
        check(event.title.equals("Review spending 2027-01 vs 2026-12"),event.title);
        send("run workflow monthly");run(ROWS);
        check(w.submit("run",saved,now,DAY.plusDays(1)).contains("expired"),"rollover");
        send("run workflow monthly");run(ROWS);now+=120000;
        check(send("confirm").contains("expired") && w.takeComparison()==null,"timeout");
        send("run workflow monthly");run("2027-01-01 3 food");
        check(!w.active() && w.takeComparison()==null,"missing month");
        System.out.println("PASS typed results, selection reuse, linked approvals, month comparison and private reminder draft");
    }
    public static void main(String[] args) {new ChainChecks().test();}
}
