package lab.pocket;

import java.io.*;
import java.util.*;

/** Synthetic Shell benchmark. No permissions, shortcuts, model invocation or real app data. */
public final class SteeringBench {
    private static final String[] DATA={"","12 8","link button","on off","hello world","2028-02-28 2028-03-13","2026-01-01 1 food"};
    // Historical comparison only. Kept independent of the shipped grammar.
    private static final java.util.regex.Pattern WHOLE=java.util.regex.Pattern.compile(
        "(?:please |can you |could you )?(?:show me |give me )?"
        +"(combine|sum|total|average|mean|highest|maximum|largest|biggest|greatest) "
        +"(?:my |these |the )?(?:grocery |household |shopping |travel )?"
        +"(?:bills|costs|purchases|prices|amounts|expenses|charges|receipts|payments|fees)(?: please)?");
    private static String cheap(String q) {
        java.util.regex.Matcher m=WHOLE.matcher(q);
        if(!m.matches())return null;
        switch(m.group(1)) {
            case "combine":case "sum":case "total":return "Sum";
            case "mean":case "average":return "Average";
            default:return "Maximum";
        }
    }
    static final class Case {
        final int domain;
        final String expected,query;
        Case(String line) {
            String[] fields=line.split("\t");
            domain=Integer.parseInt(fields[0]);expected=fields[1];query=fields[2];
            if(!expected.equals("-") && !Arrays.asList(Engine.EXAMPLES[domain]).contains(expected))
                throw new IllegalArgumentException(line);
        }
        String score(boolean shadow) {
            Shell shell=new Shell();
            String first=shell.submit(query);
            boolean stop=expected.equals("-");
            boolean cheapOffer=false;
            if(shell.missed()) {
                String q=Engine.key(query);
                if(!ExpertCli.supported(q))return stop?"stop":"miss";
                String action=shadow?cheap(q):null;
                if(action==null)return "eligible";
                shell.proposeExpert(q,action);
                if(!shell.suggesting())return "wrong";
                if(stop || !expected.equals(action))return "unwanted";
                cheapOffer=true;
            }
            if(stop)return shell.reviewing() || shell.waitingForData() || shell.suggesting()
                || first.startsWith("Unsure.")?"unwanted":"stop";
            String path="direct";
            if(cheapOffer) {path="cheap";shell.submit("yes");}
            else if(first.startsWith("Unsure.")) {
                if(!first.equals("Unsure. Say "+expected+" if that is what you meant."))return "wrong";
                path="restate";shell.submit(expected);
            } else if(shell.suggesting()) {
                if(!first.equals("Did you mean "+expected+"?") && !first.equals(expected+" for all values. Use it?"))return "wrong";
                path="confirm";shell.submit("yes");
            }
            if(!shell.waitingForData())return shell.reviewing()?"wrong":"miss";
            String preview=shell.submit(DATA[domain]);
            Plan oracle=new Plan(domain,DATA[domain],expected);
            return shell.reviewing() && shell.mode()==domain && preview.startsWith(oracle.title()+"\n")?path:"wrong";
        }
    }
    private static int sink;
    static long route(Case c,boolean shadow) {
        long start=System.nanoTime();
        Shell shell=new Shell();
        String reply=shell.submit(c.query);
        boolean candidate=shell.missed() && ExpertCli.supported(Engine.key(c.query));
        if(shadow && candidate) {
            String q=Engine.key(c.query),action=cheap(q);
            if(action!=null)reply=shell.proposeExpert(q,action);
        }
        long elapsed=System.nanoTime()-start;
        sink+=reply.length()+(candidate?1:0);
        return elapsed;
    }
    public static void main(String[] args) throws Exception {
        List<Case> cases=new ArrayList<>();
        BufferedReader input=new BufferedReader(new InputStreamReader(System.in,"UTF-8"));
        for(String line;(line=input.readLine())!=null;)cases.add(new Case(line));
        boolean shadow=args.length>0 && args[0].equals("shadow");
        long cold=route(cases.get(0),shadow);
        Map<String,Integer> counts=new TreeMap<>();
        for(Case c:cases) {
            String result=c.score(shadow);
            String key=(c.expected.equals("-")?"negative/":"positive/")+result;
            counts.put(key,counts.getOrDefault(key,0)+1);
            System.out.println(result+"\t"+c.domain+"\t"+c.expected+"\t"+c.query);
        }
        System.out.println(counts);
        if(args.length>1) {
            boolean transfer=args[1].equals("transfer36");
            int previews=0;
            for(String key:new String[]{"direct","confirm","restate","cheap"})
                previews+=counts.getOrDefault("positive/"+key,0);
            if(cases.size()!=(transfer?48:72) || previews<(transfer?18:37)
                    || counts.getOrDefault("negative/stop",0)!=(transfer?24:30)
                    || counts.containsKey("positive/eligible")
                    || counts.containsKey("positive/wrong") || counts.containsKey("positive/unwanted"))
                throw new AssertionError("Steering regression: "+counts);
        }
        long[] samples=new long[10*cases.size()];
        Random rng=new Random(42);
        for(int round=-2;round<10;round++) {
            Collections.shuffle(cases,rng);
            int i=0;
            for(Case c:cases) {
                long time=route(c,shadow);
                if(round>=0)samples[round*cases.size()+i++]=time;
            }
        }
        Arrays.sort(samples);
        System.out.println("first_us="+cold/1000+" median_us="+samples[samples.length/2-1]/1000+
            " p95_us="+samples[(int)Math.ceil(.95*samples.length)-1]/1000+" n="+samples.length+" sink="+sink);
    }
}
