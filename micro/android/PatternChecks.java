package lab.pocket;

import java.util.*;

public final class PatternChecks {
    private final Map<String,Object> names=new HashMap<>(),stats=new HashMap<>();
    private final Shell shell=new Shell();
    private PatternChecks() {
        stats.put(Router.ENABLED,true);shell.routing(stats,0);shell.nicknames(names);
    }
    private static void check(boolean ok,String why) {if(!ok)throw new AssertionError(why);}
    private Router train(String phrase,String command,String data) {
        Owner o=Owner.parse("teach "+phrase+" means "+command,names,"");
        names.put(o.key,o.value);shell.clear();
        String start=shell.submit(phrase);
        check(shell.suggesting(),phrase+" "+start);
        shell.submit("yes");check(shell.waitingForData(),command);
        String preview=shell.submit(data);
        check(shell.reviewing(),preview);
        shell.submit("run");
        Router done=shell.takeCredit();
        check(done!=null && done.canLearn(),command);
        stats.put(done.key,done.credit());
        return done;
    }
    private void consent(Router r) {stats.put(r.key,r.markExample(names,stats));}
    private void test(String a,String b,String q,String command,String data) {
        Router one=train(a,command,data);
        consent(one);
        check(Router.match(q,names,stats)==null,"one example");
        check(Router.summary(names,stats).contains("one more example"),"progress");
        shell.clear();shell.submit(a);shell.submit("yes");shell.submit(data);shell.submit("run");
        Router repeat=shell.takeCredit();
        stats.put(one.key,repeat.credit());
        check(Router.match(q,names,stats)==null,"repeat cannot count as two");
        Router two=train(b,command,data);
        check(Router.match(q,names,stats)==null,"no consent");
        consent(two);
        String prompt=shell.submit(q);
        check(prompt.contains(a) && prompt.contains(b) && prompt.contains(command) && shell.suggesting(),q+" "+prompt);
        shell.submit("yes");
        check(shell.waitingForData() && !shell.reviewing(),"stale selection");
        shell.submit(data);check(shell.reviewing(),"fresh preview");
        shell.submit("run");check(!shell.result().isEmpty() && shell.takeCredit()==null,"no credit");
        shell.submit(q);shell.submit("yes");shell.submit(data);
        stats.remove(two.key);
        check(shell.submit("run").contains("changed"),"source revoked");
        stats.put(two.key,two.credit());consent(two);
        shell.submit(q);names.remove(one.key);
        check(shell.submit("yes").contains("changed"),"source forgotten");
        names.put(one.key,one.index);
        check(shell.submit(a).startsWith("Your shortcut"),"exact precedence");
        shell.submit("cancel");
    }
    public static void main(String[] args) {
        PatternChecks c=new PatternChecks();
        c.test("scan my memo","scan my draft","scan my notes","Text brief","hello world");
        c.test("scan my timeline","scan my window","scan my interval","Deadline brief","2028-03-01 2028-03-08");
        c.test("scan my receipts","scan my payments","scan my bills","Spend report","2028-03-01 10 food");
        for(String s:new String[]{"scan my draft and send","scan my notes except titles","scan my top bills",
                "scan my notes tomorrow","scan my private file","delete my notes","review my notes","scan my notes 7"})
            check(Router.match(s,c.names,c.stats)==null,s);
        PatternChecks alternate=new PatternChecks();
        alternate.test("scan my memo","scan my draft","scan my notes","Count words","hello world");
        alternate.test("scan my timeline","scan my window","scan my interval","Days between","2028-03-01 2028-03-08");
        alternate.test("scan my receipts","scan my payments","scan my bills","Category totals","2028-03-01 10 food");
        c.names.put("4/scan my outline",0);
        check(Router.summary(c.names,c.stats).contains("paused"),"conflict visible");
        check(Router.match("scan my notes",c.names,c.stats)==null,"conflict");
        c.names.remove("4/scan my outline");
        String q="scan my notes";
        c.shell.submit(q);c.shell.routing(c.stats,120000);
        check(c.shell.submit("yes").contains("expired"),"expired");
        long[] ns=new long[100];
        for(int i=-10;i<ns.length;i++) {
            c.shell.clear();long start=System.nanoTime();
            String reply=c.shell.submit(q);
            long elapsed=System.nanoTime()-start;
            check(reply.startsWith("Learned from"),reply);
            if(i>=0)ns[i]=elapsed;
        }
        Arrays.sort(ns);
        c.stats.clear();c.stats.put(Router.ENABLED,true);
        check(Router.match(q,c.names,c.stats)==null && c.names.size()==6,"reset");
        System.out.println("PASS three experts, six sources, conflicts, revocation, fresh input, median_us="+ns[49]/1000+" p95_us="+ns[94]/1000);
    }
}
