package lab.pocket;

import java.util.*;
import java.util.regex.*;

/** Stateful command conversation. No Android dependencies, disk, or shell execution. */
final class Shell {
    static final String[] MODES={"","numbers","web","phone","text","time","spend"};
    private static final String[] SMALL="zero one two three four five six seven eight nine ten eleven twelve thirteen fourteen fifteen sixteen seventeen eighteen nineteen twenty".split(" ");
    static final String[] ASK={"","Enter numbers, for example 12 8 5.","Enter link, button or other for each item.",
        "Enter on or off for each control.","Paste your text.","Enter two dates as YYYY-MM-DD YYYY-MM-DD.",
        "Enter one expense per line as YYYY-MM-DD amount category."};
    private static final Pattern DATES=Pattern.compile("(.+?) (\\d{4}-\\d\\d-\\d\\d) (?:and |to )?(\\d{4}-\\d\\d-\\d\\d)");
    private int current,waiting;
    private String data="",requested="",proposed="";
    private Plan plan;
    private Clarification question;
    Clarification question() {return question;}
    boolean clarifying() {return question!=null;}
    boolean awaitingInput() {return clarifying() || waitingForData();}
    private String result="";
    private Map<String,?> nicknames=Collections.emptyMap();
    private Map<String,?> routing=Collections.emptyMap();
    private Router pendingRoute,completedRoute;
    private Lesson teacher,student,completedLesson;
    Lesson takeLesson() {
        Lesson done=completedLesson;completedLesson=null;return done;
    }
    private long now,routeTime,approvedAt;
    private boolean referable,reusing;
    boolean forgetReference() {
        referable=false;
        if(!reusing)return false;
        clear();return true;
    }
    private boolean localOffer,expertOffer,missed,freshInput;
    private Router.Match learnedOffer;
    boolean missed() {return missed;}
    boolean shouldEscalate(String query) {
        return missed && !awaitingInput() && !reviewing() && !suggesting() && ExpertCli.escalatable(query);
    }
    private String routeQuery="",lastMiss="";
    void routing(Map<String,?> prefs,long elapsed) {routing=prefs;now=elapsed;}
    private void track(Router route,String query) {
        localOffer=false;learnedOffer=null;teacher=student=null;
        pendingRoute=route;routeTime=now;routeQuery=route==null?"":query;
    }
    Router takeCredit() {
        Router done=completedRoute;completedRoute=null;return done;
    }
    private boolean freshRoute() {
        if(freshInput && (now<routeTime || now-routeTime>=120000))return false;
        if(student!=null && !student.current(nicknames,routing,true))return false;
        if(teacher!=null && !teacher.current(nicknames,routing,false))return false;
        if(pendingRoute==null)return true;
        if(now<routeTime || now-routeTime>=120000 || !pendingRoute.current(nicknames,routing))return false;
        if(pendingRoute.candidate!=null)return true;
        if(learnedOffer!=null) {
            return learnedOffer.same(Router.match(routeQuery,nicknames,routing))
                && Router.find(routeQuery,nicknames,routing)==null;
        }
        Router live=Router.find(routeQuery,nicknames,routing);
        return live!=null && live.key.equals(pendingRoute.key) && live.fast()==pendingRoute.fast();
    }
    private String staleRoute() {
        String reason=freshInput?"Selection expired or changed. Ask again.":"Shortcut changed or expired. Ask again.";
        clear();return reason;
    }
    void nicknames(Map<String,?> prefs) {nicknames=prefs;}
    boolean inferredInput() {return freshInput && waiting!=0;}
    private String inputPrompt() {
        return requested+"\n"+ASK[waiting]+" Or say cancel.";
    }
    // A high-confidence local read can ask for data immediately. It cannot
    // reuse a previous selection, execute, or earn credit merely by asking.
    private String askFresh(String action,String inline) {
        for(int d=1;d<MODES.length;d++) {
            if(!Arrays.asList(Engine.EXAMPLES[d]).contains(action))continue;
            requested=action;waiting=d;freshInput=true;
            proposed="";expertOffer=false;missed=false;
            if(inline!=null && !inline.isEmpty())return freshReview(inline);
            return inputPrompt();
        }
        return staleRoute();
    }
    private String freshReview(String raw) {
        String value=waiting==1?numbers(raw):raw;
        if(value==null) return ASK[waiting]+" Or say cancel.";
        try {return review(waiting,requested,value);}
        catch(IllegalArgumentException bad) {return bad.getMessage()+" Or say cancel.";}
    }
    boolean waitingForData() {return waiting!=0;}
    String result() {return result;}
    int mode() {return current;}
    String expenses() {return current==6 && !result.isEmpty()?data:"";}
    void spending(String rows,String answer) {
        clear();current=6;data=rows;result=answer;
    }

    boolean reviewing() {return plan!=null;}
    // The UI can ask for a second opinion only on the current, unexpired local offer.
    String doryCandidate() {
        if(!localOffer || !expertOffer || !suggesting() || lastMiss.isEmpty() || !freshRoute()
                || now<routeTime || now-routeTime>=120000 || !ExpertCli.escalatable(lastMiss))return null;
        return lastMiss;
    }
    void beginDory() {
        if(doryCandidate()==null)throw new IllegalStateException("No current suggestion");
        dismissExpert();
        missed=true;
    }

    // Keep submit() as the baseline for calibration, learned rules and the native teacher tests.
    String submitLocal(String input) {
        boolean waiting=awaitingInput();
        String answer=submit(input);
        if(waiting || lastMiss.isEmpty() || !missed || reviewing() || suggesting() || awaitingInput())return answer;
        if(!shouldEscalate(lastMiss)) {
            String action=SpokenRead.match(lastMiss);
            if(action==null)return answer;
            track(null,"");
            proposed=action;expertOffer=true;missed=false;
            return "Local suggestion: "+action+" on a new selection. Use it?";
        }
        Lesson.Family family=Lesson.Family.of(ExpertCli.wholeCue(lastMiss));
        if(family==null)return answer;
        String offer=proposeExpert(lastMiss,family.action);
        if(!suggesting())return answer;
        localOffer=true;missed=false;
        return "Local suggestion: "+offer;
    }

    // Only the completed native runner path can nominate a new operation rule.
    String proposeDory(String query,String action) {
        if(!lastMiss.equals(query) || !shouldEscalate(query))return "Please rephrase.";
        String message=proposeExpert(query,action);
        if(suggesting())teacher=Lesson.offer(query,action,nicknames,routing);
        return message;
    }
    String proposeExpert(String query,String action) {
        if(reviewing() || awaitingInput() || suggesting() || !ExpertCli.agrees(query,action))return "Please rephrase.";
        proposed=action;expertOffer=true;
        track(ReadIntent.match(query)==null?Router.candidate(query,action,nicknames,routing,true):null,query);
        return offerText(query,action);
    }
    private static String offerText(String query,String action) {
        return action+(ReadIntent.match(query)==null?" for all values":" on a new selection")+". Use it?";
    }
    boolean dismissExpert() {
        if(clarifying() || freshInput && (waitingForData() || reviewing())) {clear();return true;}
        if(!expertOffer)return false;
        proposed="";expertOffer=false;freshInput=false;track(null,"");return true;
    }
    boolean suggesting() {return !proposed.isEmpty();}
    String context() {return current==0?"No active data":MODES[current]+" in memory";}
    String clear() {
        track(null,"");completedRoute=null;completedLesson=null;expertOffer=false;freshInput=false;
        question=null;lastMiss="";referable=reusing=false;
        current=waiting=0; data=requested=proposed=result=""; plan=null;
        return "Cleared. What can I help with?";
    }

    static String numbers(String text) {
        String[] parts=Engine.key(text).replaceAll("\\s*,\\s+"," ").replaceAll(" (?:and|plus) "," ").split(" ");
        List<String> values=new ArrayList<>();
        for(String part:parts) {
            int n=Arrays.asList(SMALL).indexOf(part);
            if(n>=0) part=Integer.toString(n);
            if(!Engine.NUMBER.matcher(part).matches()) return null;
            values.add(part);
        }
        return String.join(" ",values);
    }

    private static String alias(String s) {
        switch(s) {
            case "add": case "add up": case "total": return "sum";
            case "mean": return "average";
            case "count the words": return "count words";
            default:return s;
        }
    }

    private String review(int d,String q,String input) {
        Plan candidate=new Plan(d,input,q);
        current=d; data=input; requested=q; plan=candidate; waiting=0;
        String selected=d==1||d==5?"\n"+input:"";
        return candidate.title()+selected+"\n"+candidate.scope()+"\nRun this?";
    }

    String run() {
        if(plan==null) return "Enter a command first.";
        if(!freshRoute())return staleRoute();
        Plan p=plan; plan=null;
        String answer=p.approve(current,data,requested);
        result=p.multiple()?answer:p.title()+"\n"+answer;
        completedLesson=teacher;
        completedRoute=learnedOffer!=null?null:pendingRoute;track(null,"");freshInput=false;
        reusing=false;referable=true;approvedAt=now;
        return result;
    }

    private String resolve(String input) {
        Clarification choice=question;
        String raw=input.trim();
        String q=Engine.key(raw).replaceFirst("[?.]$","");
        if(q.matches("cancel|no|neither|/?clear|/?help")) {
            clear();
            return submitBase(q.equals("neither")?"cancel":q);
        }
        if(now<routeTime || now-routeTime>=120000) {
            clear();return "Question expired. Ask again.";
        }
        int colon=raw.indexOf(':');
        String action=choice.choose(colon<0?q:Engine.key(raw.substring(0,colon)));
        if(action==null)return choice.prompt();
        String selection=choice.inline;
        if(colon>=0) {
            if(selection!=null && !selection.isEmpty())return "Cancel before replacing the selection.\n"+choice.prompt();
            selection=raw.substring(colon+1).trim();
        }
        question=null;
        long started=routeTime;
        track(Router.candidate(choice.query,action,nicknames,routing),choice.query);
        routeTime=started;
        return askFresh(action,selection);
    }

    String submit(String input) {
        completedLesson=null;lastMiss="";
        if(clarifying())return resolve(input);
        boolean available=referable;
        referable=false;
        if(!waitingForData() && input.length()<=96) {
            String q=Engine.key(input).replaceFirst("[?.]$","");
            String action=SelectionRef.action(q);
            if(action!=null) {
                if(reviewing() || suggesting()) {clear();return "Review closed. Start with fresh data.";}
                try {if(Owner.known(nicknames,q)!=null)return submitBase(input);}
                catch(IllegalArgumentException conflict) {clear();return conflict.getMessage();}
                missed=false;completedRoute=null;
                if(!available || now<approvedAt || now-approvedAt>=120000
                        || !Arrays.asList(Engine.EXAMPLES[current]).contains(action)) {
                    clear();
                    return "No recent matching selection. Say "+action+" and supply fresh data.";
                }
                result="";track(null,"");routeTime=approvedAt;
                try {
                    String prompt=review(current,action,data);
                    freshInput=reusing=true;
                    return "Using the last approved "+MODES[current]+" selection\n"+prompt;
                } catch(IllegalArgumentException bad) {clear();return bad.getMessage();}
            }
        }
        reusing=false;
        String answer=submitBase(input);
        if(!missed)return answer;
        int colon=input.indexOf(':');
        String command=colon<0?input:input.substring(0,colon);
        if(command.length()>96)return answer;
        String q=Engine.key(command).replaceFirst("[?.]$","");
        if(colon<0)lastMiss=q;
        Clarification ambiguous=Clarification.typical(q,colon<0?null:input.substring(colon+1).trim());
        if(ambiguous!=null) {
            clear();missed=false;question=ambiguous;
            return question.prompt();
        }
        String action=Phrasing.match(q);
        if(action==null) {
            String vote=Concepts.vote(q);
            if(vote==null) {
                Lesson match=colon<0?Lesson.recall(q,nicknames,routing):null;
                if(match==null)return answer;
                track(null,"");student=match;missed=false;
                proposed=match.action;expertOffer=true;
                return "Learned locally from Dory: "+match.source()+"\n"+offerText(q,proposed);
            }
            action=vote.substring(1);
            if(vote.charAt(0)=='?') {
                missed=false;
                return "Unsure. Say "+action+" if that is what you meant.";
            }
        }
        if(action.equals("Sum") || action.equals("Average") || action.equals("Maximum")) {
            if(!ExpertCli.agrees(q,action))return answer;
            track(Router.candidate(q,action,nicknames,routing,true),q);
        } else track(null,"");
        return askFresh(action,colon<0?null:input.substring(colon+1).trim());
    }
    // The independent 4B gate checks the original router without re-entering this fallback.
    String submitBase(String input) {
        missed=false;
        String raw=input.trim(), q=Engine.key(raw).replaceFirst("[?.]$","");
        completedRoute=null;
        if(raw.isEmpty()) return "Type or say a command.";
        boolean modelOffer=expertOffer && learnedOffer==null;
        if(expertOffer && (q.equals("yes") || q.equals("use suggestion")) &&
                (now<routeTime || now-routeTime>=120000)) {
            dismissExpert();return "Expert suggestion expired. Ask again.";
        }
        expertOffer=false;
        if(q.equals("clear") || q.equals("/clear")) return clear();
        if(q.equals("cancel") || q.equals("no")) {track(null,"");plan=null;waiting=0;proposed="";freshInput=false;return "Cancelled.";}
        if(q.equals("help")||q.equals("/help")) {
            track(null,"");plan=null;waiting=0;proposed="";freshInput=false;
            return "Try these commands\n\nmission help\nplanning help\nworkflow help\nexpert help\nrouting help\nsuggest something\nenable suggestions\nlearning help\nsuggestion help\nproject help\nwhere did I leave off\ncheck my spending this month\ncompare it with last month\nremind me Friday to review it\nfocus help\nhands free\nadd task call supplier due today takes 10 minutes\nwhat fits in 20 minutes\nbrief me\ntask help\nadd twelve and eight\naverage 10 20 30\nsum and median: 4 6 8\ncount words in a short note\ndays between 2028-02-28 and 2028-03-13\ncount links: link button link\n\nteach morning check means average\ntimer five minutes\nremind me tomorrow at 3 pm to call the shop\nevent 2028-05-12 14:30 Team meeting\nsave result\n\nremember numbers groceries as 12 8 4\nsum using groceries then save result\nmemories\nrecall groceries\nforget memory groceries\nmemory help\nschedule help\ndue\ni meant average\n\nFollow up on the same data, or type clear. Open Tools for imports and saved routines.";
        }
        if(plan!=null && (q.equals("run")||q.equals("confirm")||q.equals("yes"))) return run();
        plan=null;result="";
        if(!proposed.isEmpty() && (q.equals("yes")||q.equals("use suggestion"))) {
            if(!freshRoute())return staleRoute();
            if(modelOffer)return askFresh(proposed,null);
            if(learnedOffer!=null && learnedOffer.second!=null) {current=0;data="";}
            raw=proposed; q=Engine.key(raw);
        } else if(waiting==0)track(null,"");
        proposed="";
        if(waiting!=0) {
            if(!freshRoute())return staleRoute();
            if(freshInput && q.matches("yes|use suggestion|run|confirm"))return inputPrompt();
            return freshReview(raw);
        }
        freshInput=false;
        if(q.matches("(?:what is )?[0-9]+(?:[.][0-9]{1,2})?(?: *[+] *[0-9]+(?:[.][0-9]{1,2})?){1,11}"))
            q="sum "+q.replaceFirst("^what is ","").replaceAll(" *[+] *"," ");
        String inline=null;
        int d=0;
        int colon=raw.indexOf(':');
        Matcher note=Pattern.compile("(?is)^count\\s+words\\s+in\\s+(.+)$").matcher(raw);
        if(note.matches()) {
            inline=note.group(1);
            if(Engine.key(inline).matches("(?:my|our|the|this|these|that|those) (?:[a-z]+ ){0,3}(?:memos?|notes?|documents?|files?|drafts?|messages?|emails?|reports?)(?: .*|[?.])?"))
                return "Paste one selection after Count words: to count its text.";
            q="count words";d=4;
        } else if(colon>=0 && !q.startsWith("find:")) {
            inline=raw.substring(colon+1).trim();
            q=Engine.key(raw.substring(0,colon));

        } else {
            if(q.length()>256) return "Use a shorter command. Type help for examples.";
            if(q.contains(" plus ")) {
                String operands=numbers(q.replaceFirst("^what is ",""));
                if(operands!=null) q="sum "+operands;
            }
            Matcher steps=Pattern.compile("([a-z, ]+?) (-?[0-9]+(?:[.][0-9]{1,2})?(?: -?[0-9]+(?:[.][0-9]{1,2})?)*)").matcher(q);
            if(steps.matches() && steps.group(1).matches(".*(?: and | then |,).*")) {
                inline=steps.group(2); q=steps.group(1);d=1;
            }
            Matcher dates=DATES.matcher(q);
            if(dates.matches()) {
                q=dates.group(1);inline=dates.group(2)+" "+dates.group(3);d=5;
            } else if(inline==null && !q.startsWith("find:") && !q.startsWith("budget report ")) {
                for(int i=q.indexOf(' ');i>0;i=q.indexOf(' ',i+1)) {
                    String prefix=alias(q.substring(0,i).replaceFirst("^(?:please |what is the )","").replaceFirst(" of$",""));
                    if(!Arrays.asList("sum","average","minimum","maximum","median","range","budget left","budget used").contains(prefix)) continue;
                    String tail=numbers(q.substring(i+1));
                    if(tail!=null) {q=prefix;inline=tail;d=1;break;}
                }
            }
        }
        if(q.length()>256 || q.isEmpty()) return "Use a shorter command. Type help for examples.";
        q=alias(q);
        if(d==0) {
            for(int i=1;i<MODES.length;i++) {
                if(Engine.predict(i,q)!=0) {
                    if(d!=0) return "That matches multiple tools. Please be more specific.";
                    d=i;
                }
            }
        }
        if(d==0 && (q.contains(" and ")||q.contains(" then ")||q.contains(","))) {
            String first=q.split(" and | then |,",2)[0];
            for(int i=1;i<MODES.length;i++) if(Engine.predict(i,first)!=0) {d=i;break;}
        }
        if(d==0 && inline==null) {
            try {proposed=Owner.known(nicknames,q);}
            catch(IllegalArgumentException e) {return e.getMessage();}
            Router route=Router.find(q,nicknames,routing);
            if(route!=null) {
                if(route.fast()) {
                    proposed="";
                    String answer=submit(route.command);
                    if(reviewing() || waitingForData())track(route,q);
                    return "Your shortcut: "+route.command+"\n"+answer;
                }
                proposed=route.command;track(route,q);
                if(!route.exact)return "Did you mean "+route.phrase+" ("+route.command+")?";
            }
            if(proposed!=null)return "Your shortcut means "+proposed+". Use it?";
            proposed="";
        }
        if(d==0) {
            Clarification choice=Clarification.match(q,inline);
            if(choice!=null) {
                clear();question=choice;
                return choice.prompt();
            }
            if(q.matches(".*\\bdifference between (?:the |these |those |my )?(?:numbers|amounts|values|figures)"))
                return "Please specify the operation. Range uses the highest and lowest values.";
            boolean strong=false;
            for(int i=1;i<MODES.length;i++) {
                int index=Ensemble.index(i,q);
                if(index<0) continue;
                if(!proposed.isEmpty()) {proposed="";break;}
                strong=Ensemble.strong(i,q,index);
                proposed=Engine.EXAMPLES[i][index];
            }
            if(!proposed.isEmpty()) {
                String grammar=Phrasing.match(q);
                if((grammar!=null && !grammar.equals(proposed)) || ExpertCli.conflicting(q)) {
                    proposed="";
                    return "Please specify a single operation.";
                }
                if(grammar==null && !Ensemble.informative(q)) {
                    proposed="";
                    return "Please specify the operation and the items to read.";
                }
                if(strong || grammar!=null) {
                    track(Router.candidate(q,proposed,nicknames,routing),q);
                    return askFresh(proposed,inline);
                }
                String candidate=proposed;proposed="";
                return "Unsure. Say "+candidate+" if that is what you meant.";
            }
            proposed="";
            Router.Match source=inline==null?Router.match(q,nicknames,routing):null;
            if(source!=null) {
                proposed=source.first.command;track(source.first,q);learnedOffer=source;expertOffer=true;
                return source.prompt();
            }
            missed=true;
            return "I couldn't match that request. Type help for examples.";
        }
        if(inline==null && current==d) inline=data;
        if(inline==null || inline.isEmpty()) {
            if(Engine.predict(d,q)==0) {
                String[] sample={"","10 2","link","on","sample","2026-01-01 2026-01-02","2026-01-01 1 food"};
                try {new Plan(d,sample[d],q);}
                catch(IllegalArgumentException ex) {return ex.getMessage();}
            }
            requested=q;waiting=d;
            return ASK[d]+" Or say cancel.";
        }
        try {return review(d,q,inline);}
        catch(IllegalArgumentException bad) {return bad.getMessage();}
    }
}
