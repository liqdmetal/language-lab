package lab.pocket;

import java.util.*;

/** A bounded personal layer over owner-approved, read-only shortcuts. */
final class Router {
    static final String STORE="routing", ENABLED="enabled";
    static final String HELP="enable routing\nteach morning check means average\nmorning check\n"
        +"my routes\nreset routing\ndisable routing\n\n"
        +"After a Dory result, Teach expert can save the operation word. After teaching two different phrases for the same action, try my routes or expand pattern maximum. Remove with forget expansion maximum or forget pattern highest. Tap Save phrase after an eligible suggestion. Two completed runs let an exact shortcut go straight to input or review. Variants always ask first. Save + learn lets Pocket suggest the same action for new wording with that operation word.\n\nTeach scan my memo means text brief. Run it and tap Learn pattern. Repeat with scan my draft, then try scan my notes.";
    static boolean handles(String q) {
        return Lesson.Family.command(q)!=null || Lesson.forgetKey(q)!=null || q.matches("enable routing|disable routing|reset routing|my routes|routing help");
    }

    // Old records encode index*100 + count. This bit records separate consent
    // to generalize an approved example, and disappears with its count.
    private static final int EXAMPLE=1<<16;
    final boolean example;
    final String key,phrase,command;
    final int index,uses;
    final boolean exact;
    final Owner candidate;
    private Router(String key,String command,int index,int uses,boolean exact,boolean example) {
        this.example=example;
        candidate=null;
        this.key=key;this.phrase=key.substring(2);this.command=command;
        this.index=index;this.uses=uses;this.exact=exact;
    }
    private Router(Owner action,boolean example) {
        this.example=example;
        candidate=action;key=action.key;index=action.value;phrase=key.substring(2);
        command=action.title;uses=0;exact=false;
    }
    static Router candidate(String q,String command,Map<String,?> names,Map<String,?> stats) {
        return candidate(q,command,names,stats,false);
    }
    static Router candidate(String q,String command,Map<String,?> names,Map<String,?> stats,boolean dory) {
        if(!enabled(stats) || !safe(q))return null;
        try {
            if(Owner.known(names,q)!=null)return null;
            return new Router(Owner.parse("teach "+q+" means "+command,names,""),dory && Distill.cue(q)!=null && ExpertCli.agrees(q,command));
        } catch(IllegalArgumentException unsupported) {return null;}
    }
    boolean fast() {return exact && uses>=2;}
    int credit() {return credit(example && candidate==null);}
    int credit(boolean learn) {return (learn && example?EXAMPLE:0) | (index*100+Math.min(99,uses+1));}
    static boolean enabled(Map<String,?> prefs) {return Boolean.TRUE.equals(prefs.get(ENABLED));}
    private static boolean safe(String text) {
        return Engine.teachable(text) && !Ensemble.blocked(text)
            && !text.matches(".*\\b(dont|stop|skip|erase|reset|wrong|without|unless|instead|forget|reject|avoid)\\b.*");
    }
    // Permit only a polite wrapper or one internal adjacent transposition.
    private static boolean near(String q,String phrase) {
        String bare=q.replaceFirst("^(?:please |can you |could you )","").replaceFirst(" please$","");
        if(bare.equals(phrase))return true;
        if(bare.length()!=phrase.length() || bare.length()<6)return false;
        int i=0;
        while(i<bare.length() && bare.charAt(i)==phrase.charAt(i))i++;
        return i>0 && i+2<bare.length() && bare.substring(i-1,i+3).indexOf(' ')==-1
            && bare.charAt(i)==phrase.charAt(i+1) && bare.charAt(i+1)==phrase.charAt(i)
            && bare.regionMatches(i+2,phrase,i+2,phrase.length()-i-2);
    }
    private static Router entry(String key,Map<String,?> names,Map<String,?> stats,boolean exact) {
        if(!key.matches("[1-6]/[a-z ]{2,40}") || !(names.get(key) instanceof Integer))return null;
        int d=key.charAt(0)-'0',i=(Integer)names.get(key);
        if(i<0 || i>=Engine.EXAMPLES[d].length-(d==6?1:0))return null;
        Object count=stats.get(key);
        int n=count instanceof Integer?(Integer)count:-1;
        boolean example=(n&EXAMPLE)!=0;
        n&=~EXAMPLE;
        int uses=n>=0 && n/100==i?n%100:0;
        return new Router(key,Engine.EXAMPLES[d][i],i,uses,exact,example && uses>0);
    }
    boolean canLearn() {
        return exact && !example && Distill.allowed(Distill.family(phrase),command);
    }
    int markExample(Map<String,?> names,Map<String,?> stats) {
        Router live=find(phrase,names,stats);
        if(!canLearn() || live==null || !live.exact || !key.equals(live.key)
                || index!=live.index || live.uses!=Math.min(99,uses+1) || live.example)
            throw new IllegalArgumentException("Shortcut changed. Run it again.");
        return EXAMPLE | (index*100+live.uses);
    }
    static final class Match {
        final Router first,second;
        Match(Router a,Router b) {first=a;second=b;}
        boolean same(Match other) {
            return other!=null && first.key.equals(other.first.key) && first.index==other.first.index
                && Objects.equals(second==null?null:second.key,other.second==null?null:other.second.key);
        }
        String prompt() {
            return "Learned from "+first.phrase+(second==null?"":" and "+second.phrase)
                +"\n"+first.command+(second==null?" for all values":" on a new selection")+". Use it?";
        }
    }
    static Match match(String query,Map<String,?> names,Map<String,?> stats) {
        if(!enabled(stats) || names.isEmpty())return null;
        String family=Distill.family(query);
        if(family==null) {
            Router source=learned(query,names,stats);
            return source==null?null:new Match(source,null);
        }
        Router first=null,second=null;
        String command=null;
        // Sorted keys keep the evidence shown to the owner stable between checks.
        for(String key:new TreeSet<>(names.keySet())) {
            if(key.length()<4 || !family.equals(Distill.family(key.substring(2))))continue;
            Router r=entry(key,names,stats,false);
            if(r==null || query.equals(r.phrase) || !r.current(names,stats)
                    || !Distill.allowed(family,r.command) || !safe(r.phrase)
                    || command!=null && !command.equals(r.command))return null;
            command=r.command;
            if(!r.example)continue;
            if(first==null)first=r;
            else if(second==null)second=r;
        }
        return second==null?null:new Match(first,second);
    }
    static Router learned(String query,Map<String,?> names,Map<String,?> stats) {
        if(!enabled(stats) || names.isEmpty() || stats.size()<2)return null;
        String cue=Distill.cue(query);
        if(cue==null)return null;
        Router best=null;
        String action=null;
        for(String key:names.keySet()) {
            if(key.length()<4 || !cue.equals(Distill.cue(key.substring(2))))continue;
            Router r=entry(key,names,stats,false);
            if(r==null || query.equals(r.phrase) || !r.current(names,stats))return null;
            if(action!=null && !action.equals(r.command))return null;
            action=r.command;
            if(!r.example || !key.startsWith("1/") || !safe(r.phrase))continue;
            if(best==null || key.compareTo(best.key)<0)best=r;
        }
        return best!=null && ExpertCli.agrees(query,best.command)
                && ExpertCli.agrees(best.phrase,best.command)?best:null;
    }
    static Router find(String query,Map<String,?> names,Map<String,?> stats) {
        if(!enabled(stats) || names.isEmpty() || !safe(query))return null;
        Router match=null;
        for(int d=1;d<=6;d++) {
            String key=d+"/"+query;
            if(!names.containsKey(key))continue;
            if(match!=null)return null;
            match=entry(key,names,stats,true);
            if(match==null)return null;
        }
        if(match!=null)return match;
        for(String key:names.keySet()) {
            if(key.length()<4 || !near(query,key.substring(2)))continue;
            Router route=entry(key,names,stats,false);
            if(route==null || !safe(route.phrase) || match!=null)return null;
            match=route;
        }
        if(match==null || match.uses<2)return null;
        for(int d=1;d<=6;d++) {
            int i=Ensemble.index(d,query);
            if(i>=0 && !Engine.EXAMPLES[d][i].equals(match.command))return null;
        }
        return match;
    }
    boolean current(Map<String,?> names,Map<String,?> stats) {
        if(candidate!=null)return candidate(phrase,command,names,stats)!=null;
        if(!enabled(stats) || !Integer.valueOf(index).equals(names.get(key)))return false;
        for(int d=1;d<=6;d++)if(names.containsKey(d+"/"+phrase) && !key.equals(d+"/"+phrase))return false;
        return true;
    }
    private String patternStatus(Map<String,?> names,Map<String,?> stats) {
        if(!example)return "";
        String family=Distill.family(phrase);
        if(family==null)return "\nLearns wording with "+Distill.cue(phrase);
        int count=0;
        for(String k:names.keySet()) {
            if(k.length()<4 || !family.equals(Distill.family(k.substring(2))))continue;
            Router other=entry(k,names,stats,false);
            if(other==null || !command.equals(other.command) || !other.current(names,stats))
                return "\nPattern paused: shortcuts disagree";
            if(other.example)count++;
        }
        return "\n"+family.substring(2)+" pattern: "+(count<2?"needs one more example":count+" examples");
    }
    static String summary(Map<String,?> names,Map<String,?> stats) {
        if(!enabled(stats))return "Personal routing off. Try enable routing.";
        StringBuilder text=new StringBuilder("Personal routing on. Exact shortcuts adapt after two approved runs.");
        for(String key:new TreeSet<>(names.keySet())) {
            Router r=entry(key,names,stats,true);
            if(r!=null && r.uses>0 && r.current(names,stats))
                text.append("\n\n").append(r.phrase).append(" -> ").append(r.command)
                    .append("\n").append(r.uses).append(r.fast()?" approved, direct review":" approved, learning")
                    .append(r.patternStatus(names,stats));
        }
        return text.append(Lesson.summary(names,stats)).append("\n\nReset routing erases counts and learned patterns and keeps taught shortcuts.").toString();
    }
}
