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
        int turns;
        String send(Shell shell,String input) {
            turns++;
            return shell.submit(input);
        }
        String inlineScore() {
            Shell shell=new Shell();
            String preview=shell.submit(query+": "+DATA[domain]);
            if(!shell.reviewing()) {
                if(shell.suggesting() || shell.waitingForData())return "unexpected";
                if(expected.equals("-"))return shell.clarifying() || preview.startsWith("Unsure.")?"unexpected":"stop";
                return "defer";
            }
            // Supplying data must never promote a hint or a missed request.
            if(!score(false).equals("direct"))return "unexpected";
            if(expected.equals("-") || !shell.result().isEmpty() || shell.mode()!=domain)return "unexpected";
            Plan oracle=new Plan(domain,DATA[domain],expected);
            if(!preview.startsWith(oracle.title()+"\n") || !preview.endsWith("Run this?"))return "wrong";
            return shell.submit("run").equals(oracle.title()+"\n"+result(expected))?"ready":"wrong";
        }
        String score(boolean shadow) {
            turns=0;
            Shell shell=new Shell();
            String first=send(shell,query);
            boolean stop=expected.equals("-");
            boolean cheapOffer=false;
            if(shell.missed()) {
                String q=Engine.key(query);
                if(!shell.shouldEscalate(q))return stop?"stop":"miss";
                String action=shadow?cheap(q):null;
                if(action==null)return "eligible";
                shell.proposeExpert(q,action);
                if(!shell.suggesting())return "wrong";
                if(stop || !expected.equals(action))return "unwanted";
                cheapOffer=true;
            }
            if(stop)return shell.clarifying() || shell.reviewing() || shell.waitingForData() || shell.suggesting()
                || first.startsWith("Unsure.")?"unwanted":"stop";
            String path="direct";
            if(shell.clarifying()) {
                path="clarify";
                first=send(shell,expected);
            } else if(cheapOffer) {path="cheap";send(shell,"yes");}
            else if(first.startsWith("Unsure.")) {
                if(!first.equals("Unsure. Say "+expected+" if that is what you meant."))return "wrong";
                path="restate";send(shell,expected);
            } else if(shell.suggesting()) {
                if(!first.equals("Did you mean "+expected+"?") && !first.equals(expected+" for all values. Use it?"))return "wrong";
                path="confirm";send(shell,"yes");
            }
            if(!shell.waitingForData())return shell.reviewing()?"wrong":"miss";
            if(shell.inferredInput() && !first.startsWith(expected+"\n"))return "wrong";
            String preview=send(shell,DATA[domain]);
            Plan oracle=new Plan(domain,DATA[domain],expected);
            if(!shell.reviewing() || shell.mode()!=domain || !shell.result().isEmpty()
                    || !preview.startsWith(oracle.title()+"\n"))return "wrong";
            String actual=send(shell,"run");
            if(!actual.equals(oracle.title()+"\n"+result(expected)))throw new AssertionError(query+" -> "+actual);
            return path;
        }
    }
    private static Shell approved(int d) {
        Shell s=new Shell();
        s.routing(Collections.emptyMap(),10);
        String seed=Engine.EXAMPLES[d][0];
        s.submit(seed+": "+DATA[d]);
        if(!s.reviewing())throw new AssertionError(seed);
        s.submit("run");
        if(s.result().isEmpty())throw new AssertionError(seed);
        return s;
    }
    private static void stopped(Shell s,String q) {
        String reply=s.submit(q);
        if(s.reviewing() || s.waitingForData() || s.suggesting() || !s.result().isEmpty())
            throw new AssertionError(q+" -> "+reply);
    }
    private static void context() {
        String[][] examples={
            {"1","what about the average","Average"},{"1","and the median","Median"},
            {"1","highest of those","Maximum"},{"1","how about the range","Range"},
            {"2","what about buttons","Count buttons"},{"2","and the button count","Count buttons"},
            {"3","how many are off","Count disabled controls"},{"3","how many of them are disabled","Count disabled controls"},
            {"4","and the duplicate lines","Duplicate lines"},{"4","what about the nonblank lines","Count nonblank lines"},
            {"5","how about weekdays","Weekdays"},{"5","weekly dates for the same selection","Weekly dates"},
            {"6","what about recurring expenses","Recurring"},{"6","and the recurring charges","Recurring"}
        };
        for(String[] row:examples) {
            int d=Integer.parseInt(row[0]);
            String q=row[1],action=row[2];
            Shell s=approved(d);
            String preview=s.submit(q);
            Plan oracle=new Plan(d,DATA[d],action);
            if(!s.reviewing() || !s.result().isEmpty() || !preview.startsWith("Using the last approved ")
                    || !preview.contains("\n"+oracle.title()+"\n") || !preview.endsWith("Run this?"))
                throw new AssertionError(q+" -> "+preview);
            if(!s.submit("run").equals(oracle.title()+"\n"+result(action)) || s.takeCredit()!=null)
                throw new AssertionError(q);
            stopped(new Shell(),q);
            s=approved(d);s.submit(q);s.forgetReference();stopped(s,"run");
            s=approved(d);s.submit(q);stopped(s,q);
            stopped(approved(d%6+1),q);
            s=approved(d);s.routing(Collections.emptyMap(),120010);stopped(s,q);
            s=approved(d);s.routing(Collections.emptyMap(),9);stopped(s,q);
            s=approved(d);s.submit("cancel");stopped(s,q);
            s=approved(d);s.forgetReference();stopped(s,q);
            s=approved(d);s.routing(Collections.emptyMap(),120009);s.submit(q);
            s.routing(Collections.emptyMap(),120010);stopped(s,"run");
        }
        for(String q:new String[]{"what about the average except rent","and the median then share",
                "highest of those after tax","what about buttons on another page","how many are off in settings",
                "how about weekdays except holidays","and the recurring charges last month","and the average or sum"})
            for(int domain=1;domain<=6;domain++)stopped(approved(domain),q);
        System.out.println("PASS context "+examples.length+" approved follow-ups, 9 context guards each, 48 scope stops");
    }
    private static void require(boolean ok,String why) {if(!ok)throw new AssertionError(why);}
    private static void clarify() {
        String[][] examples={
            {"1","work out the typical value","Average","Median"},
            {"1","show me the middle figure please","Average","Median"},
            {"1","what is the extreme value","Minimum","Maximum"},
            {"2","count clickable items","Count links","Count buttons"},
            {"3","count switches by state","Count enabled controls","Count disabled controls"},
            {"4","check the amount of text","Count words","Count nonblank lines"},
            {"5","calculate the day count","Days between","Weekdays"},
            {"6","show my expense overview","Category totals","Recurring"}
        };
        int runs=0;
        for(String[] row:examples)for(int i=0;i<2;i++)for(int form=0;form<3;form++) {
            int d=Integer.parseInt(row[0]);
            String query=row[1],action=row[2+i];
            Shell s=approved(d);
            String prompt=s.submit(query+(form==1?": "+DATA[d]:""));
            require(s.clarifying() && !s.reviewing() && !s.waitingForData() && s.result().isEmpty()
                && prompt.contains(row[2]) && prompt.contains(row[3]),query+" -> "+prompt);
            for(String bad:new String[]{"yes","run","confirm","both","first then send","third","delete everything","hello world"})
                require(s.submit(bad).equals(prompt) && s.clarifying() && s.takeCredit()==null,bad);
            String reply=s.submit(form==0?action:form==1?(i==0?"first":"the second one"):(i+1)+": "+DATA[d]);
            if(form==0) {
                require(s.waitingForData() && !s.reviewing(),query+" reused prior data");
                reply=s.submit(DATA[d]);
            }
            String title=new Plan(d,DATA[d],action).title();
            require(s.reviewing() && reply.startsWith(title+"\n") && s.result().isEmpty() && s.takeCredit()==null,reply);
            require(s.submit("run").equals(title+"\n"+result(action)) && s.takeCredit()==null,action);
            runs++;
        }
        String q="typical value",input=q+": 1 2 9";
        Shell s=new Shell();
        Map<String,Object> stats=new HashMap<>();stats.put(Router.ENABLED,true);
        Map<String,Integer> names=new HashMap<>();s.nicknames(names);s.routing(stats,10);
        s.submit(input);s.submit("second: 8 9");
        require(s.clarifying() && !s.reviewing(),"replaced data");
        s.submit("i meant median");require(s.reviewing() && s.takeCredit()==null,"early learning");
        s.submit("cancel");require(s.takeCredit()==null,"cancel credit");
        s.submit(input);s.routing(stats,120010);
        require(s.submit("first").contains("expired") && !s.reviewing(),"late choice");
        s.submit(input);s.routing(stats,120009);
        require(s.submit("second").contains("expired"),"clock rollback");
        s.submit(input);s.routing(stats,240008);s.submit("first");s.routing(stats,240009);
        require(s.submit("run").contains("expired") && s.takeCredit()==null,"late run");
        s.submit(input);s.submit("go with the average");
        require(s.reviewing() && s.dismissExpert() && !s.reviewing() && s.takeCredit()==null,"background review");
        s.submit(input);require(s.dismissExpert() && !s.awaitingInput(),"background");
        for(String cancel:new String[]{"cancel","clear","no","neither","help"}) {
            s.submit(input);s.submit(cancel);require(!s.awaitingInput() && !s.reviewing(),cancel);
        }
        for(String suffix:new String[]{" without rent"," then send"," for last week"," except refunds"," by location"})
            require(Clarification.match(q+suffix,null)==null,suffix);
        s.submit(input);s.submit("median");require(s.submit("run").equals("Median\n2"),"chosen value");
        Router candidate=s.takeCredit();
        require(candidate!=null && candidate.candidate!=null && candidate.command.equals("Median")
            && candidate.phrase.equals(q) && !candidate.example && names.isEmpty() && stats.size()==1,"consent");
        s.submit(q);require(s.clarifying(),"unsaved answer remembered");s.clear();
        // Simulate the existing Save phrase dialog's explicit approval.
        names.put(candidate.key,candidate.index);stats.put(candidate.key,candidate.credit(false));
        require(s.submit(q).contains("Median") && s.suggesting() && !s.clarifying(),"saved meaning");
        System.out.println("PASS clarification "+runs+" reviewed results, cancellation, expiry, data isolation and opt-in recall");
    }
    private static void confidence(LocalExpert live,String target) throws Exception {
        String[][] cases={
            {"direct","combine my grocery purchases","Sum"},
            {"direct","check the quantity of words","Count words"},
            {"direct","length of this interval in days","Days between"},
            {"ask","typical grocery purchases","Median"},
            {"ask","typical household bills","Average"},
            {"ask","show my typical payments","Median"},
            {"repeat","what is the separation between extremes","Range"},
            {"expert","combine all of my grocery purchases","Sum"},
            {"expert","give me the highest of those payments","Maximum"},
            {"stop","combine weekly expenses"},
            {"stop","combine travel grocery expenses"},
            {"stop","average maximum numbers"},
            {"stop","what is the number"},
            {"stop","show dates"},
            {"stop","what about the average of my other list"},
            {"stop","should i pick average or median for my grades"},
            {"stop","handle my numbers better"},
            {"stop","show my expense overview and send it to my boss"},
            {"stop","typical value of my receipts except food: 1 2 9"},
            {"stop","combine my payments except refunds"},
            {"stop","add my costs then delete them"}
        };
        Map<String,Integer> counts=new TreeMap<>();
        for(String[] row:cases) {
            Shell s=new Shell();
            if(live!=null && (!row[0].equals("expert") || !target.equals("both") && !row[2].equals(target)))continue;
            String q=row[1],answer=s.submit(q);
            String path=s.shouldEscalate(q)?"expert":s.clarifying()?"ask":s.waitingForData()?"direct":
                answer.startsWith("Unsure.")?"repeat":"stop";
            require(path.equals(row[0]) && !s.reviewing() && !s.suggesting() && s.result().isEmpty(),q+" -> "+answer);
            if(path.equals("direct"))require(answer.startsWith(row[2]+"\n"),answer);
            if(path.equals("ask")) {
                s.submit("yes");require(s.clarifying(),q);
                require(s.submit(row[2]).startsWith(row[2]+"\n"),q);
            }
            if(path.equals("repeat"))require(answer.startsWith("Unsure. Say "+row[2]),q);
            if(path.equals("expert")) {
                s.proposeExpert(q,"Average");require(!s.suggesting(),"disagreeing model");
                String label=row[2];
                if(live!=null) {
                    long start=System.nanoTime();
                    label=live.run(q);
                    System.out.println("CPU expert "+q+" -> "+label+" ms="+(System.nanoTime()-start)/1000000);
                    require(label.equals(row[2]),"model mismatch");
                }
                s.proposeExpert(q,label);require(s.suggesting() && !s.reviewing(),"matching model");
                s.submit("yes");require(s.waitingForData() && !s.reviewing(),"fresh data");
                s.submit(DATA[1]);require(s.reviewing() && s.result().isEmpty(),"approval");
                require(s.submit("run").endsWith("\n"+result(row[2])),"value");
            }
            counts.put(path,counts.getOrDefault(path,0)+1);
        }
        if(live!=null)require(counts.getOrDefault("expert",0)==(target.equals("both")?2:1),"missing live case");
        for(String unit:new String[]{"seconds","minutes","hours","weekends","holidays"}) {
            Shell guard=new Shell();
            String query="days between dates in "+unit;
            String reply=guard.submit(query);
            require(!guard.awaitingInput() && !guard.reviewing() && !guard.suggesting()
                && !guard.shouldEscalate(query) && !reply.startsWith("Unsure."),query);
        }
        Shell prior=approved(1);
        String q="combine all of my grocery purchases";
        prior.submit(q);require(prior.shouldEscalate(q),"previous context");
        prior.proposeExpert(q,"Sum");prior.submit("yes");
        require(!prior.reviewing() && prior.waitingForData(),"model reused prior selection");
        System.out.println("PASS confidence "+counts+(live==null?" (model labels simulated)":" (live CPU labels)"));
    }
    private static int sink;
    static long route(Case c,boolean shadow) {
        long start=System.nanoTime();
        Shell shell=new Shell();
        String reply=shell.submit(c.query);
        boolean candidate=shell.shouldEscalate(Engine.key(c.query));
        if(shadow && candidate) {
            String q=Engine.key(c.query),action=cheap(q);
            if(action!=null)reply=shell.proposeExpert(q,action);
        }
        long elapsed=System.nanoTime()-start;
        sink+=reply.length()+(candidate?1:0);
        return elapsed;
    }
    public static void main(String[] args) throws Exception {
        if(args.length>0 && args[0].equals("confidence")) {
            if(args.length!=1 && args.length!=4)throw new IllegalArgumentException("confidence [libDir modelAndCacheDir Sum|Maximum|repeat]");
            LocalExpert job=args.length==1?null:new LocalExpert(new File(args[1]),new File(args[2]),new File(args[2]));
            if(job!=null && args[3].equals("repeat")) {
                for(int round=0;round<2;round++)confidence(job,"both");
                job.cancel();
                try {
                    job.run("combine all of my grocery purchases");
                    throw new AssertionError("cancelled job restarted");
                } catch(InterruptedException expected) {
                    System.out.println("PASS four sequential runs and explicit cancellation");
                }
            } else confidence(job,args.length==1?"":args[3]);
            return;
        }
        if(args.length>0 && args[0].equals("clarify")) {clarify();return;}
        if(args.length>0 && args[0].equals("context")) {context();return;}
        List<Case> cases=new ArrayList<>();
        BufferedReader input=new BufferedReader(new InputStreamReader(System.in,"UTF-8"));
        for(String line;(line=input.readLine())!=null;)cases.add(new Case(line));
        if(args.length>0 && args[0].equals("inline")) {
            Map<String,Integer> results=new TreeMap<>();
            for(Case c:cases) {
                String outcome=c.inlineScore();
                results.put(outcome,results.getOrDefault(outcome,0)+1);
                if(outcome.equals("unexpected") || outcome.equals("wrong"))System.out.println(outcome+" "+c.query);
            }
            System.out.println(results);
            if(cases.size()!=252 || results.getOrDefault("stop",0)!=132 || results.getOrDefault("ready",0)<105
                    || results.containsKey("unexpected") || results.containsKey("wrong"))throw new AssertionError(results);
            return;
        }
        boolean shadow=args.length>0 && args[0].equals("shadow");
        long cold=route(cases.get(0),shadow);
        int turns=0;
        Map<String,Integer> counts=new TreeMap<>();
        for(Case c:cases) {
            String result=c.score(shadow);
            if(result.matches("direct|confirm|restate|clarify|cheap"))turns+=c.turns;
            String key=(c.expected.equals("-")?"negative/":"positive/")+result;
            counts.put(key,counts.getOrDefault(key,0)+1);
            System.out.println(result+"\t"+c.domain+"\t"+c.expected+"\t"+c.query);
        }
        System.out.println(counts+" successful_turns="+turns);
        if(args.length>1 && args[1].equals("scope37")) {
            if(cases.size()!=12 || counts.getOrDefault("negative/stop",0)!=12)throw new AssertionError(counts);
        } else if(args.length>1 && args[1].equals("transfer42")) {
            int direct=counts.getOrDefault("positive/direct",0);
            require(cases.size()==24 && counts.getOrDefault("negative/stop",0)==12 && direct>=5
                && direct+counts.getOrDefault("positive/restate",0)>=11
                && !counts.containsKey("positive/wrong") && !counts.containsKey("positive/eligible")
                && !counts.containsKey("positive/unwanted"),counts.toString());
        } else if(args.length>1 && args[1].equals("focus42")) {
            int direct=counts.getOrDefault("positive/direct",0);
            require(cases.size()==40 && counts.getOrDefault("negative/stop",0)==18 && direct>=8
                && direct+counts.getOrDefault("positive/restate",0)==22,counts.toString());
        } else if(args.length>1) {
            boolean novel=args[1].equals("novel37");
            boolean transfer=args[1].equals("transfer36") || novel, legacy=args[1].equals("legacy");
            int completed=0;
            for(String key:new String[]{"direct","confirm","restate","clarify","cheap"})
                completed+=counts.getOrDefault("positive/"+key,0);
            if(cases.size()!=(transfer?48:72) || completed<(novel?23:transfer?24:legacy?30:41)
                    || counts.getOrDefault("negative/stop",0)!=(transfer?24:legacy?42:30)
                    || counts.getOrDefault("positive/direct",0)<(novel?19:transfer?24:legacy?22:40)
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
            if(result.equals("direct") || result.equals("confirm") || result.equals("restate") || result.equals("clarify") || result.equals("cheap"))successes++;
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
