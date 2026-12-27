package lab.pocket;

import java.util.*;

public final class ExpertChecks {
    private static void check(boolean value) {if(!value)throw new AssertionError();}
    public static void main(String[] args) {
        String q="combine my grocery purchases";
        check(ExpertCli.supported(q));
        for(String blocked:new String[]{"sum","average","add twelve and eight","combine my grocery purchases except refunds",
                "combine my grocery purchases 12","send my total","average my first entries","total my largest bills",
                "combine my grocery purchases and save","combine my grocery purchases: 4","combine my secret purchases",
                "combine my grocery purchases\n12","combine all values under five","please combine only my receipts"})
            check(!ExpertCli.supported(blocked));
        for(String invalid:new String[]{"SUM","SUM\nMAX\n"," SUM\n","sum\n","SUM\nrun","NONE\n","DELETE\n"})
            check(LocalExpert.label(invalid).equals("NONE"));
        check(LocalExpert.label("SUM\n").equals("SUM"));
        check(ExpertCli.hint(q,"MAX").equals("STOP"));
        Shell s=new Shell();
        s.proposeExpert(q,"Sum");s.routing(Collections.emptyMap(),120000);
        check(s.submit("yes").contains("expired") && !s.suggesting() && !s.waitingForData());
        s.proposeExpert(q,"Sum");check(s.dismissExpert() && !s.suggesting());
        Map<String,Object> stats=new HashMap<>();stats.put(Router.ENABLED,true);
        s.routing(stats,0);
        check(s.submitBase(q).startsWith("I couldn't match"));
        check(s.proposeExpert(q,"Maximum").contains("rephrase") && !s.suggesting());
        check(s.proposeExpert(q,"Sum").contains("Use it?") && !s.reviewing());
        s.submit("cancel");check(!s.suggesting() && s.takeCredit()==null);
        s.proposeExpert(q,"Sum");s.submit("yes");check(s.waitingForData());
        s.submit("12 18");check(s.reviewing() && s.result().isEmpty());
        check(s.submit("confirm").equals("Total\n30"));
        Router done=s.takeCredit();
        check(done!=null && done.candidate!=null && done.command.equals("Sum") && stats.size()==1);
        s.nicknames(Collections.singletonMap(done.key,done.index));
        check(s.submit(q).startsWith("Your shortcut"));
        check(!s.proposeExpert(q,"Sum").contains("Use it?"));
        System.out.println("PASS optional expert eligibility, label agreement, cancellation, review and shortcut reuse");
    }
}
