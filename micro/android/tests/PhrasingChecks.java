package lab.pocket;

import java.util.Collections;

public final class PhrasingChecks {
    private static void check(boolean ok,String why) {if(!ok)throw new AssertionError(why);}
    public static void main(String[] args) {
        for(String[] pair:new String[][]{
            {"could you give me my word tally","Count words","one small test","3"},
            {"show the category totals please","Category totals","2026-01-01 1 food","food 1.00"},
            {"combine my household bills","Sum","10 12","22"}}) {
            String q=pair[0];
            Shell s=new Shell();
            s.routing(Collections.emptyMap(),0);
            s.submit(q);
            check(s.suggesting() && !s.missed() && !s.reviewing(),q);
            s.routing(Collections.emptyMap(),120000);
            check(s.submit("yes").contains("expired") && !s.waitingForData(),"expiry");
            s.submit(q);s.submit("no");
            check(!s.suggesting() && !s.reviewing(),"decline");
            s.submit(q);s.submit("yes");
            check(s.waitingForData(),"fresh input");
            s.submit(pair[2]);
            check(s.reviewing() && s.result().isEmpty(),"review");
            String result=s.submit("run");
            check(result.endsWith("\n"+pair[3]),result);
            s.submit(q);s.submit("yes");
            check(s.waitingForData() && !s.reviewing(),"old selection must not be reused");
            s.submit("cancel");
            for(String suffix:new String[]{" except rent"," then delete"," for last week"," above five"," and send it"})
                check(Phrasing.match(q+suffix)==null,q+suffix);
        }
        System.out.println("PASS phrasing review, cancellation, fresh selections, scope and expiry");
    }
}
