package lab.pocket;

import java.util.*;

/** Owner-approved Dory operation labels. Only the cue and label persist. */
final class Lesson {
    private static final String PREFIX="dory/";
    final String cue,action,key;
    private final String query;
    private final Expansion expansion;
    /** A consent record binds one fixed vocabulary to its exact supporting cues. */
    enum Family {
        SUM("Sum","sum total combine combined add"),
        MAXIMUM("Maximum","maximum largest highest biggest greatest"),
        AVERAGE("Average","average mean"),
        WORDS(ReadIntent.WORD), WEEKDAYS(ReadIntent.DAY), CATEGORIES(ReadIntent.COST);
        final String action,key,slug;
        final List<String> words;
        Family(ReadIntent read) {
            this(read.action,read.cues.split("\\|"));
        }
        Family(String action,String words) {
            this(action,words.split(" "));
        }
        Family(String action,String[] words) {
            this.action=action;this.words=Arrays.asList(words);
            slug=action.toLowerCase(Locale.ROOT);key="expand/v1/"+slug;
        }
        static Family of(String cue) {
            for(Family f:values())if(f.words.contains(cue))return f;
            return null;
        }
        static Family command(String q) {
            for(Family f:values())if(q.equals("expand pattern "+f.slug) || q.equals("forget expansion "+f.slug))return f;
            return null;
        }
        Expansion evidence(Map<String,?> names,Map<String,?> routes) {
            if(!Router.enabled(routes))return null;
            List<String> sources=new ArrayList<>(),extra=new ArrayList<>();
            for(String word:words) {
                if(!routes.containsKey(PREFIX+word))extra.add(word);
                else if(action.equals(routes.get(PREFIX+word)))sources.add(word);
                else return null;
            }
            if(sources.size()<2)return null;
            if(this==AVERAGE)Collections.addAll(extra,"arithmetic mean","arithmetic average");
            if(extra.isEmpty())return null;
            for(String name:names.keySet()) {
                if(name.length()<4)continue;
                String cue=ExpertCli.wholeCue(normalize(name.substring(2)));
                if(cue==null || !words.contains(cue))continue;
                if(!agreesWithShortcut(name,names.get(name),action))
                    return null;
            }
            return new Expansion(this,String.join(", ",sources),String.join(", ",extra));
        }
    }
    static final class Expansion {
        final Family family;
        final String sources,extra;
        Expansion(Family family,String sources,String extra) {
            this.family=family;this.sources=sources;this.extra=extra;
        }
        boolean current(Map<String,?> names,Map<String,?> routes,boolean saved) {
            Expansion live=family.evidence(names,routes);
            return live!=null && sources.equals(live.sources) && extra.equals(live.extra)
                && (saved?sources.equals(routes.get(family.key)):!routes.containsKey(family.key));
        }
    }
    private static String normalize(String q) {
        return q.replaceFirst("^(.*?)(?:\\barithmetic )(mean|average) ","$1$2 ");
    }
    private Lesson(String query,String cue,String action) {
        this(query,cue,action,null);
    }
    private Lesson(String query,String cue,String action,Expansion expansion) {
        this.query=query;this.cue=cue;this.action=action;key=PREFIX+cue;this.expansion=expansion;
    }
    String source() {
        return expansion==null?cue:expansion.sources+" -> "+cue;
    }
    private static boolean agreesWithShortcut(String key,Object value,String action) {
        for(int d=1;d<Engine.EXAMPLES.length;d++) {
            int i=Arrays.asList(Engine.EXAMPLES[d]).indexOf(action);
            if(i>=0)return key.startsWith(d+"/") && Integer.valueOf(i).equals(value);
        }
        return false;
    }
    private boolean valid(Map<String,?> names,Map<String,?> routes) {
        if(!Router.enabled(routes) || !ExpertCli.agrees(query,action))return false;
        for(String name:names.keySet()) {
            if(name.length()<4)continue;
            String phrase=name.substring(2);
            if(phrase.equals(query))return false;
            if(!cue.equals(ExpertCli.wholeCue(phrase)))continue;
            if(!agreesWithShortcut(name,names.get(name),action))
                return false;
        }
        return true;
    }
    boolean current(Map<String,?> names,Map<String,?> routes,boolean saved) {
        if(expansion!=null)return saved && expansion.current(names,routes,true) && valid(names,routes);
        return (saved?action.equals(routes.get(key)):!routes.containsKey(key)) && valid(names,routes);
    }
    static Lesson offer(String q,String action,Map<String,?> names,Map<String,?> routes) {
        String cue=ExpertCli.wholeCue(q);
        if(cue==null)return null;
        Lesson item=new Lesson(q,cue,action);
        return item.current(names,routes,false)?item:null;
    }
    static Lesson recall(String q,Map<String,?> names,Map<String,?> routes) {
        if(!Router.enabled(routes))return null;
        if(q.length()>96)return null;
        String normalized=normalize(q);
        String cue=ExpertCli.wholeCue(normalized);
        if(cue==null)return null;
        String word=normalized.equals(q)?cue:"arithmetic "+cue;
        Lesson item;
        if(word.equals(cue) && routes.containsKey(PREFIX+cue)) {
            Object value=routes.get(PREFIX+cue);
            if(!(value instanceof String))return null;
            item=new Lesson(q,cue,(String)value);
        } else {
            Family family=Family.of(cue);
            if(family==null || !routes.containsKey(family.key))return null;
            Expansion grant=family.evidence(names,routes);
            if(grant==null || !Arrays.asList(grant.extra.split(", ")).contains(word))return null;
            item=new Lesson(normalized,word,family.action,grant);
        }
        return item.current(names,routes,true)?item:null;
    }
    static String forgetKey(String q) {
        if(!q.startsWith("forget pattern "))return null;
        String cue=q.substring(15);
        return Family.of(cue)!=null?PREFIX+cue:null;
    }
    static String summary(Map<String,?> names,Map<String,?> routes) {
        StringBuilder result=new StringBuilder();
        for(String key:new TreeSet<>(routes.keySet())) {
            if(!key.startsWith(PREFIX))continue;
            String cue=key.substring(PREFIX.length());
            if(!key.equals(forgetKey("forget pattern "+cue)))continue;
            Object label=routes.get(key);
            if(Family.of(cue).action.equals(label))
                result.append("\n\nDory pattern: ").append(cue).append(" -> ").append(label)
                    .append("\nRemove with: forget pattern ").append(cue);
        }
        for(Family f:Family.values()) {
            Expansion grant=f.evidence(names,routes);
            if(routes.containsKey(f.key)) {
                result.append("\n\n").append(f.action).append(" expansion: ")
                    .append(grant!=null && grant.current(names,routes,true)?grant.extra:"paused")
                    .append("\nRemove with: forget expansion ").append(f.slug);
            } else if(grant!=null)result.append("\n\nAvailable: expand pattern ").append(f.slug);
        }
        return result.toString();
    }
}
