package lab.pocket;

import java.util.*;

public final class RouterChecks {
    private static void check(boolean ok) {if(!ok)throw new AssertionError();}
    private static final String PHRASE="jade rehearsal";
    private static final String[] DATA={"","12 18","link button","on off","test text","2028-03-01 2028-03-08","2028-03-01 10 food"};
    public static void main(String[] args) {
        int routes=0;
        for(int mode=1;mode<=6;mode++)for(String command:Engine.EXAMPLES[mode]) {
            if(command.equals("Budget report"))continue;
            Map<String,Integer> names=new HashMap<>();
            Map<String,Object> stats=new HashMap<>();
            Owner teach=Owner.correct(PHRASE,"i meant "+Engine.key(command),names);
            names.put(teach.key,teach.value);
            Shell shell=new Shell();shell.nicknames(names);shell.routing(stats,100);
            shell.submit(PHRASE);shell.submit("yes");shell.submit(DATA[mode]);shell.submit("run");
            check(shell.takeCredit()==null && stats.isEmpty());
            stats.put(Router.ENABLED,true);
            shell.clear();shell.submit(PHRASE);shell.submit("yes");shell.submit(DATA[mode]);shell.submit("cancel");
            check(shell.takeCredit()==null && !shell.reviewing());
            for(int i=1;i<=2;i++) {
                shell.clear();check(shell.submit(PHRASE).contains("Use it?"));
                shell.submit("yes");check(shell.waitingForData());
                shell.submit(DATA[mode]);check(shell.reviewing() && shell.takeCredit()==null);
                shell.submit("confirm");
                Router credit=shell.takeCredit();
                check(credit!=null && credit.command.equals(command) && credit.uses==i-1 && shell.takeCredit()==null);
                stats.put(credit.key,credit.credit());
            }
            check(shell.submit(PHRASE).contains("Run this?") && shell.reviewing() && shell.result().isEmpty());
            shell.clear();shell.submit(PHRASE);
            check(!shell.suggesting() && shell.waitingForData());
            shell.submit(DATA[mode]);check(shell.reviewing() && shell.mode()==mode);
            names.clear();check(shell.submit("run").contains("changed") && shell.takeCredit()==null);
            names.put(teach.key,teach.value);
            shell.submit("please "+PHRASE);check(shell.suggesting() && !shell.reviewing());
            shell.submit("jade reheasral");check(shell.suggesting());
            for(String q:new String[]{"not jade rehearsal","jade rehearsal then send","jade rehearsal 123",
                    "only jade rehearsal","jade rehearsal and delete","jade rehearsal: private"})
                check(Router.find(q,names,stats)==null);
            names.put("1/jade reheasral",0);
            check(shell.submit("yes").contains("changed") && shell.takeCredit()==null);
            check(Router.find("jade reheasral",names,stats).uses==0);
            names.remove("1/jade reheasral");
            names.put((mode==1?"2/":"1/")+PHRASE,0);
            check(shell.submit(PHRASE).contains("Several tools") && !shell.reviewing());
            names.clear();names.put(teach.key,teach.value);
            shell.submit(PHRASE);shell.submit(DATA[mode]);check(shell.reviewing());
            shell.routing(stats,120100);
            check(shell.submit("confirm").contains("expired") && shell.takeCredit()==null);
            stats.clear();check(shell.submit(PHRASE).contains("Use it?"));
            routes++;
        }
        Shell s=new Shell();
        Map<String,Object> prefs=new HashMap<>();prefs.put(Router.ENABLED,true);s.routing(prefs,0);
        String q="length of this interval in days";
        check(s.submit(q).startsWith("Days between") && s.inferredInput());s.submit(DATA[5]);
        check(s.takeCredit()==null);s.submit("run");
        Router candidate=s.takeCredit();
        check(candidate.candidate!=null && candidate.phrase.equals(q) && candidate.command.equals("Days between"));
        check(prefs.size()==1 && !candidate.current(Collections.singletonMap(candidate.key,0),prefs));
        check(Router.candidate("send this","Average",Collections.emptyMap(),prefs)==null);
        System.out.println("PASS "+routes+" read routes, six modes, approval, cancellation, variants, stale and ambiguous phrases, reset and model handoff");
    }
}
