package lab.pocket;

import java.util.*;

public final class DistillChecks {
    static void check(boolean ok,String detail) {if(!ok)throw new AssertionError(detail);}
    public static void main(String[] args) {
        Map<String,Object> stats=new HashMap<>(),names=new HashMap<>();
        stats.put(Router.ENABLED,true);
        String source="combine my grocery purchases",q="combine my travel expenses";
        Shell s=new Shell();s.routing(stats,0);s.nicknames(names);
        s.proposeExpert(source,"Sum");s.submit("yes");s.submit("12 18");
        check(s.submit("run").equals("Total\n30"),"teacher review");
        Router r=s.takeCredit();
        check(r.example && r.candidate!=null,"eligible");
        names.put(r.key,r.index);stats.put(r.key,r.credit());
        check(Router.learned(q,names,stats)==null,"plain save");
        stats.put(r.key,r.credit(true));
        check(Router.summary(names,stats).contains("Learns wording with combine"),"summary");
        for(String bad:new String[]{"combine my travel expenses except fees","combine my travel expenses 5",
                "combine my travel expenses and send","do not combine my travel expenses","combine weekly bills",
                "combine my bills then save","combine my bills and prices","combine my top prices",
                "typical grocery purchases","combine only these amounts","combine my travel expenses under ten"})
            check(Router.learned(bad,names,stats)==null,bad);
        s.clear();
        String answer=s.submit(q);
        check(answer.startsWith("Learned from") && s.suggesting() && !s.reviewing(),answer);
        s.submit("yes");s.submit("7 9");check(s.reviewing(),"review");
        check(s.submit("run").equals("Total\n16") && s.takeCredit()==null,"no self-training");
        s.clear();s.submit(q);s.submit("yes");s.submit("7 9");stats.remove(r.key);
        check(s.submit("run").contains("changed"),"reset before run");
        stats.put(r.key,r.credit(true));s.submit(q);names.clear();
        check(s.submit("yes").contains("changed"),"forget");
        names.put(r.key,r.index);s.submit(q);s.routing(stats,120000);
        check(s.submit("yes").contains("expired"),"expiry");
        s.submit(q);names.put("1/combine my bills",r.index+1);
        check(s.submit("yes").contains("changed"),"conflict");
        names.remove("1/combine my bills");
        s.submit(source);s.submit("yes");s.submit("1 2");s.submit("run");
        Router exact=s.takeCredit();stats.put(r.key,exact.credit());
        check(Router.learned(q,names,stats)!=null,"preserve consent after exact use");
        long[] samples=new long[100];
        for(int i=-10;i<samples.length;i++) {
            s.clear();
            long start=System.nanoTime();
            String reply=s.submit(q);
            long elapsed=System.nanoTime()-start;
            check(reply.startsWith("Learned from"),reply);
            if(i>=0)samples[i]=elapsed;
        }
        Arrays.sort(samples);
        System.out.println("Learned route median_us="+samples[49]/1000+" p95_us="+samples[94]/1000);
        stats.clear();check(Router.learned(q,names,stats)==null,"disabled");
        stats.put(Router.ENABLED,true);names.clear();
        for(String[] row:new String[][]{{"typical grocery purchases","Average","typical travel costs"},
                {"biggest grocery purchases","Maximum","biggest household bills"}}) {
            s.clear();
            check(s.submitBase(row[0]).startsWith("I couldn't match"),row[0]);
            s.proposeExpert(row[0],row[1]);s.submit("yes");s.submit("4 8");s.submit("run");
            Router sample=s.takeCredit();
            check(sample!=null && sample.example,row[0]);
            names.put(sample.key,sample.index);stats.put(sample.key,sample.credit(true));
            String learned=s.submit(row[2]);
            check(learned.startsWith("Learned from") && learned.contains(row[1]),row[2]+" "+learned);
        }
        System.out.println("PASS approved Dory transfer, consent, revocation, conflicts, no self-training");
    }
}
