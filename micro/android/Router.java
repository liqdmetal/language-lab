package lab.pocket;

import java.util.*;

/** A bounded personal layer over owner-approved, read-only shortcuts. */
final class Router {
    static final String STORE="routing", ENABLED="enabled";
    static final String HELP="enable routing\nteach morning check means average\nmorning check\n"
        +"my routes\nreset routing\ndisable routing\n\n"
        +"Tap Save phrase after an eligible suggestion. Two completed runs let an exact shortcut go straight to input or review. Variants always ask first.";
    static boolean handles(String q) {
        return q.matches("enable routing|disable routing|reset routing|my routes|routing help");
    }

    final String key,phrase,command;
    final int index,uses;
    final boolean exact;
    final Owner candidate;
    private Router(String key,String command,int index,int uses,boolean exact) {
        candidate=null;
        this.key=key;this.phrase=key.substring(2);this.command=command;
        this.index=index;this.uses=uses;this.exact=exact;
    }
    private Router(Owner action) {
        candidate=action;key=action.key;index=action.value;phrase=key.substring(2);
        command=action.title;uses=0;exact=false;
    }
    static Router candidate(String q,String command,Map<String,?> names,Map<String,?> stats) {
        if(!enabled(stats) || !safe(q))return null;
        try {
            if(Owner.known(names,q)!=null)return null;
            return new Router(Owner.parse("teach "+q+" means "+command,names,""));
        } catch(IllegalArgumentException unsupported) {return null;}
    }
    boolean fast() {return exact && uses>=2;}
    int credit() {return index*100+Math.min(99,uses+1);}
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
        return new Router(key,Engine.EXAMPLES[d][i],i,n>=0 && n/100==i?n%100:0,exact);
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
    static String summary(Map<String,?> names,Map<String,?> stats) {
        if(!enabled(stats))return "Personal routing off. Try enable routing.";
        StringBuilder text=new StringBuilder("Personal routing on. Exact shortcuts adapt after two approved runs.");
        for(String key:new TreeSet<>(names.keySet())) {
            Router r=entry(key,names,stats,true);
            if(r!=null && r.uses>0 && r.current(names,stats))
                text.append("\n\n").append(r.phrase).append(" -> ").append(r.command)
                    .append("\n").append(r.uses).append(r.fast()?" approved, direct review":" approved, learning");
        }
        return text.append("\n\nReset routing erases counts and keeps taught shortcuts.").toString();
    }
}
