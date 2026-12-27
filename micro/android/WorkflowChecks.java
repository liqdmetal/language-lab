package lab.pocket;

import java.util.*;

public final class WorkflowChecks {
    private final Workflow w=new Workflow();
    private final Map<String,Object> saved=new HashMap<>();
    private long now=100;
    private String send(String command) {return w.submit(command,saved,now);}
    private static void check(boolean ok,String detail) {if(!ok)throw new AssertionError(detail);}
    private String run(String command) {
        String prompt=send(command);
        check(w.reviewing() && prompt.contains("Run this?"),prompt);
        return send("run");
    }
    private void test() {
        send("learn workflow weekly");
        check(!send("send email").contains("Run this?"),"external command");
        check(run("sum: 12 18").contains("30"),"sum");
        check(!w.canFinish(),"only one");
        send("finish example");
        check(!send("sum: 1 2").contains("Run this?"),"duplicate");
        check(run("count words: test note").contains("2"),"count");
        check(w.canFinish(),"first demo");
        send("finish example");
        check(send("count words: wrong order").contains("differs"),"order");
        check(send("sum: twelve eighteen").contains("different input"),"normalized duplicate");
        run("3 5");run("count words: new note here");
        Workflow.Change save=w.takeChange();
        check(save!=null && !w.active() && w.takeChange()==null && saved.isEmpty(),"confirmation");
        check(save.value.equals("sum,count-words") && save.valid(saved,now) && !save.valid(saved,now+120000),"only ids");
        saved.put(save.name,save.value);
        check(!save.valid(saved,now) && send("learn workflow weekly").contains("another name"),"overwrite");
        check(send("workflows").contains("Sum then Count words"),"list");
        check(send("run workflow weekly").contains("Enter numbers"),"fresh");
        check(!w.reviewing() && !send("run").contains("Total"),"no stale approval");
        check(run("20 30").contains("50"),"new result");
        check(!send("send a message").contains("send a message") && w.reviewing(),"hidden text");
        check(send("run").contains("Words\n3") && !w.active(),"inert data");
        send("run workflow weekly");send("2 4");saved.put("weekly","average,count-words");
        check(send("yes").contains("changed") && !w.active(),"changed");
        send("run workflow weekly");send("4 8");now+=120000;
        check(send("run").contains("expired"),"expiry");
        send("run workflow weekly");send("4 8");
        check(send("6 9").contains("cancelled") && !w.active(),"changed input");
        send("run workflow weekly");send("4 8");send("forget workflow weekly");
        check(!w.active() && w.takeChange().valid(saved,now),"forget closes preview");
        send("run workflow weekly");send("cancel");check(!w.active(),"cancel");
        for(String bad:new String[]{"sum","sum,sum","sum,budget-report","sum,find","sum,send","sum,average,median,maximum,minimum","1,7","1,25","1,15","1,99","1,7,3,4,5","1,7 then send"}) {
            saved.put("weekly",bad);check(send("run workflow weekly").contains("Invalid") && !w.active(),bad);
        }
        saved.put("weekly","count-links,count-enabled-controls,days-between,category-totals");
        send("run workflow weekly");run("link button");run("on off");
        run("2028-02-28 2028-03-01");check(run("2028-02-28 5 food").contains("complete"),"four steps");
        send("forget workflow weekly");
        Workflow.Change forget=w.takeChange();
        check(forget.value==null && forget.valid(saved,now),"forget");
        saved.clear();check(!forget.valid(saved,now),"stale forget");
        System.out.println("PASS workflow demonstrations, replay in six modes, changed and expired approvals, cancellation, inert input");
    }
    public static void main(String[] args) {new WorkflowChecks().test();}
}
