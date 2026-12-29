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
        boolean production;
        String send(Shell shell,String input) {
            turns++;
            return production?shell.submitLocal(input):shell.submit(input);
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
            boolean cheapOffer=production && first.startsWith("Local suggestion: ");
            if(cheapOffer && (stop || !first.startsWith("Local suggestion: "+expected+" ")))return "unwanted";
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
            } else if(cheapOffer) {path="cheap";first=send(shell,"yes");}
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
    private static void distill(LocalExpert live) throws Exception {
        Map<String,Object> stats=new HashMap<>(),names=new HashMap<>();
        stats.put(Router.ENABLED,true);
        String[][] rows={
            {"Sum","combine all of my grocery purchases","combine all of these household fees","could you combine all of those travel receipts"},
            {"Maximum","give me the highest of those payments","highest of my shopping expenses","show me the highest of all the grocery bills"},
            {"Average","average of all my grocery purchases","give me the average of those payments","what is the average of my travel fees"}
        };
        long[] times=new long[120];
        int count=0;
        for(String[] row:rows) {
            Shell s=new Shell();s.nicknames(names);s.routing(stats,1);
            String action=row[0],q=row[1];
            for(int i=1;i<row.length;i++) {
                s.submit(row[i]);require(s.shouldEscalate(row[i]),"not a baseline miss "+row[i]);
            }
            s.submit(q);s.proposeDory(row[2],action);require(!s.suggesting(),"different request");
            s.proposeDory(q,action.equals("Sum")?"Average":"Sum");require(!s.suggesting(),"label disagreement");
            long start=System.nanoTime();
            String label=live==null?action:live.run(q);
            System.out.println("teacher "+label+" ms="+(System.nanoTime()-start)/1000000);
            require(label.equals(action),"unexpected teacher for "+q);
            s.proposeDory(q,label);require(s.suggesting() && s.takeLesson()==null,"premature learning");
            s.submit("yes");s.submit("1 2 9");require(s.reviewing() && s.takeLesson()==null,"before run");
            s.submit("run");
            Lesson lesson=s.takeLesson();
            require(lesson!=null && lesson.action.equals(action) && s.takeLesson()==null,"missing teacher");
            require(lesson.current(names,stats,false) && !stats.containsKey(lesson.key),"implicit save");
            s.submit(q);require(s.shouldEscalate(q),"learned without permission");
            // Simulate the owner's Teach button. Use a new Shell for each replay.
            stats.put(lesson.key,lesson.action);
            require(lesson.key.equals(Lesson.forgetKey("forget pattern "+lesson.cue)),"forget syntax");
            require(Router.summary(names,stats).contains(lesson.cue+" -> "+action),"summary");
            for(int i=2;i<row.length;i++) {
                String variant=row[i];
                for(int n=0;n<20;n++) {
                    Shell replay=approved(1);replay.nicknames(names);replay.routing(stats,10);
                    long t=System.nanoTime();
                    String reply=replay.submit(variant);
                    times[count++]=System.nanoTime()-t;
                    require(reply.startsWith("Learned locally") && replay.suggesting()
                        && !replay.shouldEscalate(variant) && !replay.reviewing(),reply);
                    replay.submit("yes");
                    require(replay.waitingForData() && !replay.reviewing(),"reused previous data");
                    replay.submit("2 4 9");require(replay.reviewing() && replay.result().isEmpty(),"review");
                    String expected=action.equals("Sum")?"15":action.equals("Maximum")?"9":"5";
                    require(replay.submit("run").endsWith("\n"+expected),"wrong result");
                    require(replay.takeLesson()==null && replay.takeCredit()==null,"self training");
                }
            }
            s.submit(row[2]);s.submit("yes");s.submit("2 4 9");stats.remove(lesson.key);
            require(s.submit("run").contains("changed") && s.result().isEmpty(),"revoked review");
            s.submit(row[2]);require(s.shouldEscalate(row[2]),"forgotten rule");
            stats.put(lesson.key,action);
            s.submit(row[2]);s.routing(stats,120001);
            require(s.submit("yes").contains("expired"),"stale prompt");
            s.submit(row[2]);stats.put(Router.ENABLED,false);
            require(s.submit("yes").contains("changed"),"routing off");
            stats.put(Router.ENABLED,true);
        }
        for(String bad:new String[]{"combine weekly bills","highest of my bills except rent",
                "average only my grocery purchases","combine my fees and send","average of my fees: 4 5",
                "highest of all the payments after tax","combine travel grocery bills","combine all of those payments then delete",
                "typical grocery purchases","minimum of these fees","do not combine my expenses"})
            require(Lesson.recall(bad,names,stats)==null,bad);
        // Independent Freebuff scope probes. Never reuse a rule or consult the model.
        for(String bad:new String[]{"average 3 apples, 2 kg and 45 minutes",
                "average my dates: 2027-01-05 2027-02-10 2027-03-01","sum these words: red blue green",
                "is the average of 1 2 9 good enough for my bonus?","total 12 usd, 8 eur and about 5",
                "median of 9 and range from 2027-03-05 to 2027-02-01",
                "what was my spending growth rate from january to march?",
                "convert 45 dollars to euros at today's rate","check my bank balance and average my last five deposits",
                "give me the standard deviation and 95th percentile of 2 4 4 4 5 5 7 9",
                "take 18% tax off 3 receipts of 40, 25 and 12 and add a 10% tip",
                "compare my spending for account 0000 0000 0000 last month"}) {
            Shell guard=new Shell();guard.routing(stats,0);
            String response=guard.submit(bad);
            require(!guard.shouldEscalate(bad) && !guard.suggesting() && !guard.reviewing()
                && guard.takeLesson()==null && !response.startsWith("Learned"),bad+" -> "+response);
        }
        names.put("1/combine all my fees",1);
        require(Lesson.recall(rows[0][2],names,stats)==null,"conflicting shortcut");
        names.clear();
        stats.put("dory/combine","Maximum");
        require(Lesson.recall(rows[0][2],names,stats)==null,"corrupt action");
        stats.clear();
        stats.put(Router.ENABLED,true);
        Shell cancelled=new Shell();cancelled.routing(stats,0);
        String seed=rows[0][1];
        cancelled.submit(seed);cancelled.proposeDory(seed,"Sum");cancelled.submit("yes");
        cancelled.submit("2 3");cancelled.submit("cancel");
        require(cancelled.takeLesson()==null && !cancelled.reviewing(),"cancelled teacher");
        cancelled.submit(seed);cancelled.proposeDory(seed,"Sum");cancelled.submit("yes");
        cancelled.submit("2 3");cancelled.routing(stats,120000);
        require(cancelled.submit("run").contains("expired") && cancelled.takeLesson()==null,"stale teacher");
        stats.clear();
        Shell off=new Shell();off.submit(rows[0][1]);off.proposeDory(rows[0][1],"Sum");
        off.submit("yes");off.submit("1 2");off.submit("run");
        require(off.takeLesson()==null,"routing disabled");
        Arrays.sort(times);
        System.out.println("PASS distillation variants=6 repeats="+count+" median_us="+times[59]/1000+" p95_us="+times[113]/1000);
    }
    private static void multi(LocalExpert live) throws Exception {
        String[][] rows={
            {"Sum","combine all of my grocery purchases","add all of those travel payments",
                "sum of all my household bills","total of those travel expenses","combined household payments"},
            {"Maximum","give me the highest of those payments","biggest of these household costs",
                "largest of those travel fees","maximum of all my grocery expenses","greatest of these prices"},
            {"Average","average of all my grocery purchases","mean of my household costs",
                "arithmetic mean of my household payments","give me the arithmetic average of those receipts"}
        };
        Map<String,Object> stats=new HashMap<>(),names=new HashMap<>();
        stats.put(Router.ENABLED,true);
        long[] times=new long[160];
        int n=0,avoided=0;
        for(String[] row:rows) {
            String action=row[0];
            Lesson.Family f=Lesson.Family.of(ExpertCli.wholeCue(row[1]));
            require(Router.handles("expand pattern "+f.slug) && Router.handles("forget expansion "+f.slug),action);
            for(int i=1;i<=2;i++) {
                String q=row[i];
                Shell s=new Shell();s.routing(stats,0);
                s.submit(q);require(s.shouldEscalate(q),q);
                long start=System.nanoTime();
                String label=live==null?action:live.run(q);
                System.out.println("teacher "+q+" -> "+label+" ms="+(System.nanoTime()-start)/1000000);
                require(label.equals(action),"teacher disagreement");
                s.proposeDory(q,label);s.submit("yes");s.submit("1 2 9");
                require(s.reviewing() && s.takeLesson()==null,"no premature learning");
                String value=s.submit("run");
                require(value.endsWith("\n"+(action.equals("Sum")?"12":action.equals("Maximum")?"9":"4")),value);
                Lesson item=s.takeLesson();
                require(item!=null && item.current(names,stats,false),q);
                stats.put(item.key,item.action);
                if(i==1) {
                    stats.put(item.key,item.action);
                    require(f.evidence(names,stats)==null,"one repeated example");
                }
            }
            Lesson.Expansion grant=f.evidence(names,stats);
            require(grant!=null && grant.current(names,stats,false),"two different cues");
            for(int i=3;i<row.length;i++) {
                Shell baseline=new Shell();baseline.routing(stats,10);baseline.submit(row[i]);
                require(!baseline.suggesting() && Lesson.recall(row[i],names,stats)==null,"no expansion consent");
                if(baseline.shouldEscalate(row[i]))avoided++;
            }
            stats.put(f.key,grant.sources); // separate simulated Expand confirmation
            for(int i=3;i<row.length;i++)for(int trial=0;trial<20;trial++) {
                String q=row[i];
                Shell s=approved(1);s.routing(stats,10);
                long t=System.nanoTime();
                String prompt=s.submit(q);
                times[n++]=System.nanoTime()-t;
                require(prompt.contains(grant.sources) && s.suggesting() && !s.shouldEscalate(q),q+" -> "+prompt);
                s.submit("yes");require(!s.reviewing() && s.waitingForData(),"no stale data");
                s.submit("2 4 9");require(s.reviewing() && s.result().isEmpty(),"review");
                require(s.submit("run").endsWith("\n"+(action.equals("Sum")?"15":action.equals("Maximum")?"9":"5")),q);
                require(s.takeLesson()==null && s.takeCredit()==null,"no self-training");
            }
            String key="dory/"+ExpertCli.wholeCue(row[1]);
            Shell s=new Shell();s.routing(stats,0);s.submit(row[3]);s.submit("yes");s.submit("1 2");
            stats.remove(key);
            require(s.submit("run").contains("changed") && s.result().isEmpty(),"source revoked before run");
            stats.put(key,"Median");require(Lesson.recall(row[3],names,stats)==null,"conflict");
            stats.put(key,action);
            s.submit(row[3]);stats.remove(f.key);
            require(s.submit("yes").contains("changed") && Lesson.recall(row[1],names,stats)!=null,"expansion revoked");
            stats.put(f.key,grant.sources);
            names.put("1/"+row[1],2);
            require(Lesson.recall(row[3],names,stats)==null,"shortcut conflict");
            names.clear();
        }
        require(n==times.length && avoided==6,"baseline count");
        for(String bad:new String[]{"largest of my travel fees except lunch","total my words","largest of these dates",
                "total of those travel expenses then pay","highests of those payments","higest of those payments",
                "largest and average of my bills","arithmetic median of my household costs","geometric mean of my bills",
                "arithmetic mean of my household payments after tax","sum of all my household bills: 1 2",
                "maximum of all my grocery expenses under twenty","combined weekly payments","typical travel costs"})
            require(Lesson.recall(bad,names,stats)==null,bad);
        stats.put(Router.ENABLED,false);
        require(Lesson.recall(rows[0][3],names,stats)==null,"disabled");
        Arrays.sort(times);
        System.out.println("PASS multi 6 teacher examples, 8 variants, "+avoided+" avoided escalations, "+n+
            " replays median_us="+times[79]/1000+" p95_us="+times[151]/1000);
    }
    private static String[][] readCases() {
        return new String[][]{
            {"Count words","give me the word count for this draft","what is the word tally for my memo","get the number of words in this excerpt","show the word total for my draft","word count for the passage","word tally for this paragraph"},
            {"Weekdays","weekday count for the date range","what is the weekday tally for my date range","get the number of weekdays in this span","show the total weekdays for this period","give me the weekday count for this period","weekday tally for this window"},
            {"Category totals","give me the category totals for my receipts","show the category breakdown for this ledger","get the totals by category for my invoices","show spending by category for this statement","category totals for this ledger","category breakdown for my invoices"}
        };
    }
    private static void reads(LocalExpert live,ReadIntent only) throws Exception {
        String[][] cases=readCases();
        Map<String,Object> stats=new HashMap<>(),names=new HashMap<>();
        stats.put(Router.ENABLED,true);
        int n=0;
        long[] times=new long[only==null?240:80];
        for(int i=0;i<cases.length;i++) {
            int d=i+4;
            String[] row=cases[i];
            String action=row[0];
            if(only!=null && !only.action.equals(action))continue;
            Lesson.Family family=Lesson.Family.of(ExpertCli.wholeCue(row[1]));
            for(int j=1;j<row.length;j++) {
                Shell base=new Shell();base.routing(stats,1);
                base.submit(row[j]);require(base.shouldEscalate(row[j]),"baseline "+row[j]);
            }
            for(int j=1;j<=2;j++) {
                Shell s=approved(d);
                String q=row[j];
                s.routing(stats,10);s.submit(q);
                require(s.shouldEscalate(q),q);
                for(String wrong:new String[]{"SUM","MEAN","MAX","WORD","DAY","COST","NONE"})
                    if(!ReadIntent.match(q).name().equals(wrong))require(ExpertCli.hint(q,wrong).equals("STOP"),wrong);
                require(!ExpertCli.agrees(q,"Sum"),"math label on read");
                long start=System.nanoTime();
                String label=live==null?action:live.run(q);
                System.out.println("read teacher "+q+" -> "+label+" ms="+(System.nanoTime()-start)/1000000);
                require(label.equals(action),"wrong teacher "+q);
                require(s.proposeDory(q,label).contains("new selection"),q);
                s.submit("yes");require(s.waitingForData() && !s.reviewing(),"old data");
                s.submit(DATA[d]);require(s.reviewing() && s.result().isEmpty() && s.takeLesson()==null,"before run");
                require(s.submit("run").endsWith("\n"+result(action)),"teacher result");
                Lesson lesson=s.takeLesson();
                require(lesson!=null && lesson.current(names,stats,false) && s.takeCredit()==null,"missing example");
                require(Lesson.recall(q,names,stats)==null,"implicit learning");
                require(lesson.key.equals(Lesson.forgetKey("forget pattern "+lesson.cue)),"unknown key");
                stats.put(lesson.key,lesson.action);
                if(j==1)require(family.evidence(names,stats)==null,"one example");
            }
            Lesson.Expansion grant=family.evidence(names,stats);
            require(grant!=null && grant.current(names,stats,false),"expand "+action);
            for(int j=3;j<=4;j++)require(Lesson.recall(row[j],names,stats)==null,"no consent");
            require(Router.handles("expand pattern "+family.slug) && Router.handles("forget expansion "+family.slug),"commands");
            stats.put(family.key,grant.sources);
            for(int j=3;j<row.length;j++)for(int r=0;r<20;r++) {
                Shell s=approved(d);s.routing(stats,10);
                long start=System.nanoTime();
                String offer=s.submit(row[j]);
                times[n++]=System.nanoTime()-start;
                require(offer.contains(action) && offer.contains("new selection") && !s.shouldEscalate(row[j]),offer);
                s.submit("yes");require(s.waitingForData() && !s.reviewing(),"stale selection");
                s.submit(DATA[d]);require(s.reviewing() && s.result().isEmpty(),"missing review");
                String expected=new Plan(d,DATA[d],action).title()+"\n"+result(action);
                require(s.submit("run").equals(expected) && s.takeLesson()==null && s.takeCredit()==null,"wrong result");
            }
            Shell pending=new Shell();pending.routing(stats,10);
            pending.submit(row[3]);pending.submit("yes");pending.submit(DATA[d]);
            stats.remove(family.key);
            require(pending.submit("run").contains("changed") && pending.result().isEmpty(),"revoked");
            stats.put(family.key,grant.sources);
            names.put("1/"+row[1],0);require(Lesson.recall(row[3],names,stats)==null,"conflict");names.clear();
        }
        for(String bad:new String[]{"word count for my receipts","word count for my draft except headings",
                "word tally for this memo and send","word count for this memo: private text",
                "weekday count for my calendar","weekday count for the date range except holidays",
                "book my weekday window","move my date range","category breakdown for this draft",
                "pay these invoices","totals by category for these bills after tax","category totals for this ledger then email"})
            require(!ExpertCli.escalatable(bad) && Lesson.recall(bad,names,stats)==null,bad);
        Arrays.sort(times);
        require(n==times.length,"replay count");
        System.out.println("PASS reads "+(live==null?"simulated":"live")+" "+(only==null?"all":only.name())+" "+
            n/40+" teachers, "+n/20+" variants, "+n+" replays median_us="+times[n/2-1]/1000+" p95_us="+times[n*95/100-1]/1000);
    }
    private static void spoken() {
        String[][] rows={
            {"Sum","hey could you tally up all my bills for me"},
            {"Average","what do these prices average out to"},
            {"Maximum","which of these figures is the largest"},
            {"Count words","count the number of words in this input"},
            {"Weekdays","how many weekdays fall between these two dates"},
            {"Category totals","hey could you total these transactions for each category for me"}
        };
        for(int i=0;i<rows.length;i++) {
            String q=rows[i][1],action=rows[i][0];
            int d=i<3?1:i+1;
            require(action.equals(SpokenRead.match(q)),q);
            Shell s=approved(d);
            String offer=s.submitLocal(q);
            require(offer.startsWith("Local suggestion: "+action) && s.doryCandidate()==null,q+" "+offer);
            s.submitLocal("yes");require(s.waitingForData() && !s.reviewing(),"prior selection");
            s.submitLocal(DATA[d]);require(s.reviewing() && s.result().isEmpty(),"no review");
            require(s.submitLocal("run").endsWith("\n"+result(action)) && s.takeLesson()==null,q);
            for(String bad:new String[]{q+" after tax",q+" except food",q+" then send","do not "+q,q+" or delete",q+" tomorrow",q+" for Alice",q+": 7 8"}) {
                Shell guard=new Shell();
                require(SpokenRead.match(bad)==null && !guard.submitLocal(bad).startsWith("Local suggestion"),bad);
            }
        }
        System.out.println("PASS spoken 6 fresh selections, 48 scope guards");
    }
    private static void secondOpinion(LocalExpert live) throws Exception {
        String q="what is the word tally for my memo";
        Shell s=approved(4);
        s.routing(Collections.singletonMap(Router.ENABLED,true),10);
        require(s.submitLocal(q).startsWith("Local suggestion: Count words") && q.equals(s.doryCandidate()),q);
        s.beginDory();
        long start=System.nanoTime();
        String label=live.run(q);
        long ms=(System.nanoTime()-start)/1000000;
        require(label.equals("Count words") && s.proposeDory(q,label).contains("Use it?"),label);
        s.submitLocal("yes");require(s.waitingForData() && !s.reviewing(),"old selection");
        s.submitLocal(DATA[4]);require(s.reviewing() && s.takeLesson()==null,"early lesson");
        require(s.submitLocal("run").endsWith("\n5") && s.takeLesson()!=null,"teacher handoff");
        System.out.println("PASS explicit live Dory handoff ms="+ms);
    }
    private static void local() {
        String[][] cases={
            {"Sum","combine all of my grocery purchases","add all of those travel payments","sum of all my household bills","total of those travel expenses"},
            {"Maximum","give me the highest of those payments","biggest of these household costs","largest of those travel fees","maximum of all my grocery expenses"},
            {"Average","average of all my grocery purchases","mean of my household costs"},
        };
        String[][] reads=readCases();
        cases=Arrays.copyOf(cases,cases.length+reads.length);
        System.arraycopy(reads,0,cases,3,reads.length);
        int count=0;
        long[] times=new long[28*20];
        for(int i=0;i<cases.length;i++) {
            int d=i<3?1:i+1;
            String action=cases[i][0];
            for(int j=1;j<cases[i].length;j++) {
                String q=cases[i][j];
                Shell baseline=approved(d);baseline.submit(q);
                require(baseline.shouldEscalate(q),"old candidate "+q);
                for(int r=0;r<20;r++) {
                    Shell s=approved(d);
                    long start=System.nanoTime();
                    String offer=s.submitLocal(q);
                    times[count++]=System.nanoTime()-start;
                    require(offer.startsWith("Local suggestion: "+action) && !s.shouldEscalate(q) && s.suggesting(),q+" "+offer);
                    s.submitLocal("yes");require(s.waitingForData() && !s.reviewing(),"stale data");
                    s.submitLocal(DATA[d]);require(s.reviewing() && s.result().isEmpty(),"no review");
                    require(s.submitLocal("run").endsWith("\n"+result(action)) && s.takeLesson()==null,q);
                }
                Shell opt=approved(d);
                opt.routing(Collections.singletonMap(Router.ENABLED,true),20);
                opt.submitLocal(q);require(q.equals(opt.doryCandidate()),q);
                opt.beginDory();require(opt.shouldEscalate(q) && opt.doryCandidate()==null,"second opinion");
                require(opt.proposeDory(q,action).contains("Use it?") && opt.doryCandidate()==null,"repeat teacher");
                opt.submitLocal("yes");opt.submitLocal(DATA[d]);opt.submitLocal("run");
                require(opt.takeLesson()!=null,"teaching "+q);
                Shell expired=approved(d);expired.submitLocal(q);expired.routing(Collections.emptyMap(),120010);
                require(expired.doryCandidate()==null && expired.submitLocal("yes").contains("expired"),"expiry");
                Shell cancelled=approved(d);cancelled.submitLocal(q);cancelled.submitLocal("cancel");
                require(cancelled.doryCandidate()==null && !cancelled.suggesting(),"cancel");
            }
        }
        for(String q:new String[]{"word tally for my memo then send","word count for my receipts","move my date range",
                "category breakdown for my ledger except food","word count for this memo: private text","pay my bills",
                "total of those travel expenses under twenty","average and highest of my bills","weekday count for my calendar",
                "total of my bills after tax","average my purchases except refunds","category totals for these bills and email"}) {
            Shell guard=new Shell();
            require(!guard.submitLocal(q).startsWith("Local suggestion") && guard.doryCandidate()==null,q);
        }
        Arrays.sort(times);require(count==times.length,"count");
        System.out.println("PASS local 28 candidates, zero automatic escalations, "+count+
            " replays median_us="+times[count/2-1]/1000+" p95_us="+times[count*95/100-1]/1000);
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
        if(args.length==3 && args[0].equals("second")) {
            secondOpinion(new LocalExpert(new File(args[1]),new File(args[2]),new File(args[2])));
            return;
        }
        if(args.length==1 && args[0].equals("spoken")) {spoken();return;}
        if(args.length==1 && args[0].equals("local")) {local();return;}
        if(args.length>0 && args[0].equals("reads")) {
            if(args.length!=1 && args.length!=3 && args.length!=4)throw new IllegalArgumentException("reads [libDir modelAndCacheDir [WORD|DAY|COST]]");
            reads(args.length==1?null:new LocalExpert(new File(args[1]),new File(args[2]),new File(args[2])),
                args.length==4?ReadIntent.valueOf(args[3]):null);
            return;
        }
        if(args.length>0 && args[0].equals("multi")) {
            if(args.length!=1 && args.length!=3)throw new IllegalArgumentException("multi [libDir modelAndCacheDir]");
            multi(args.length==1?null:new LocalExpert(new File(args[1]),new File(args[2]),new File(args[2])));
            return;
        }
        if(args.length>0 && args[0].equals("distill")) {
            if(args.length!=1 && args.length!=3)throw new IllegalArgumentException("distill [libDir modelAndCacheDir]");
            distill(args.length==1?null:new LocalExpert(new File(args[1]),new File(args[2]),new File(args[2])));
            return;
        }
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
        if(args.length>0 && args[0].equals("blind")) {
            Map<String,Integer> results=new TreeMap<>();
            Set<String> seen=new HashSet<>();
            for(Case c:cases) {
                require(seen.add(Engine.key(c.query)),"duplicate "+c.query);
                c.production=true;
                String outcome=c.score(false);
                results.put(outcome,results.getOrDefault(outcome,0)+1);
                System.out.println(outcome+"\t"+c.expected+"\t"+c.query);
            }
            System.out.println(results);
            if(args.length==4) {
                require(cases.size()==Integer.parseInt(args[1])
                        && results.getOrDefault("stop",0)==Integer.parseInt(args[2])
                        && results.getOrDefault("miss",0)<=Integer.parseInt(args[3]),"coverage "+results);
            }
            require(!cases.isEmpty() && !results.containsKey("wrong") && !results.containsKey("unwanted")
                && !results.containsKey("eligible"),"blind "+results);
            return;
        }
        if(args.length>0 && args[0].equals("production")) {
            Map<String,Integer> results=new TreeMap<>();
            for(Case c:cases) {
                c.production=true;
                String outcome=c.score(false);
                require(!outcome.matches("wrong|unwanted|eligible"),outcome+" "+c.query);
                results.put(outcome,results.getOrDefault(outcome,0)+1);
            }
            require(cases.size()==252 && results.getOrDefault("stop",0)==132 && results.getOrDefault("miss",0)<=2,"production "+results);
            System.out.println("PASS production "+results);
            return;
        }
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
