package lab.pocket;

import java.io.*;
import java.util.*;

/** Synthetic Shell benchmark. No permissions, shortcuts, model invocation or real app data. */
public final class SteeringBench {
    private static final String[] DATA={"","7 1 4 12","link button link","on off off","one two\n\none two\n2028-02-28",
        "2028-02-28 2028-03-13","2026-01-01 3 food\n2026-02-01 3 food\n2026-02-02 1 food"};
    // Fixed expected values, independent of the production evaluator.
    private static String result(String action) {
        switch(action) {
            case "Sum":return "24";
            case "Average":return "6";
            case "Median":return "11/2";
            case "Minimum":case "Count buttons":case "Count enabled controls":return "1";
            case "Maximum":return "12";
            case "Range":return "11";
            case "Count links":case "Count disabled controls":return "2";
            case "Count words":return "5";
            case "Count nonblank lines":return "3";
            case "Duplicate lines":return "one two";
            case "Extract dates":return "2028-02-28";
            case "Days between":return "14";
            case "Weekdays":return "10";
            case "Due day":return "Monday";
            case "Weekly dates":return "2028-02-28\n2028-03-06\n2028-03-13";
            case "Category totals":return "food 7.00";
            case "Recurring":return "food 3.00";
            default:throw new AssertionError(action);
        }
    }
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
            if(!shell.reviewing() || shell.mode()!=domain || !shell.result().isEmpty()
                    || !preview.startsWith(oracle.title()+"\n"))return "wrong";
            String actual=shell.submit("run");
            if(!actual.equals(oracle.title()+"\n"+result(expected)))throw new AssertionError(query+" -> "+actual);
            return path;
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
        if(args.length>1 && args[1].equals("scope37")) {
            if(cases.size()!=12 || counts.getOrDefault("negative/stop",0)!=12)throw new AssertionError(counts);
        } else if(args.length>1) {
            boolean novel=args[1].equals("novel37");
            boolean transfer=args[1].equals("transfer36") || novel, legacy=args[1].equals("legacy");
            int completed=0;
            for(String key:new String[]{"direct","confirm","restate","cheap"})
                completed+=counts.getOrDefault("positive/"+key,0);
            if(cases.size()!=(transfer?48:72) || completed<(novel?22:transfer?19:legacy?27:38)
                    || counts.getOrDefault("negative/stop",0)!=(transfer?24:legacy?42:30)
                    || counts.containsKey("positive/eligible")
                    || counts.containsKey("positive/wrong") || counts.containsKey("positive/unwanted"))
                throw new AssertionError("Steering regression: "+counts);
        }
        // Time a mixed batch including misses, stops, fixtures and correctness checks.
        // No simulated human delay. The independent first-turn timing follows.
        int successes=0;
        long started=System.nanoTime();
        for(int round=0;round<3;round++)for(Case c:cases) {
            String result=c.score(shadow);
            if(result.equals("direct") || result.equals("confirm") || result.equals("restate") || result.equals("cheap"))successes++;
        }
        System.out.println("batch_us="+(System.nanoTime()-started)/1000+" completed="+successes);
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
