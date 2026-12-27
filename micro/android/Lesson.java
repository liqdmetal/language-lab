package lab.pocket;

import java.util.*;

/** Owner-approved Dory operation labels. Only the cue and label persist. */
final class Lesson {
    private static final String PREFIX="dory/";
    final String cue,action,key;
    private final String query;
    private Lesson(String query,String cue,String action) {
        this.query=query;this.cue=cue;this.action=action;key=PREFIX+cue;
    }
    private boolean valid(Map<String,?> names,Map<String,?> routes) {
        if(!Router.enabled(routes) || !ExpertCli.agrees(query,action))return false;
        for(String name:names.keySet()) {
            if(name.length()<4)continue;
            String phrase=name.substring(2);
            if(phrase.equals(query))return false;
            if(!cue.equals(ExpertCli.wholeCue(phrase)))continue;
            if(!name.startsWith("1/") || !Integer.valueOf(Arrays.asList(Engine.EXAMPLES[1]).indexOf(action)).equals(names.get(name)))
                return false;
        }
        return true;
    }
    boolean current(Map<String,?> names,Map<String,?> routes,boolean saved) {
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
        String cue=ExpertCli.wholeCue(q);
        if(cue==null)return null;
        Object value=routes.get(PREFIX+cue);
        if(!(value instanceof String))return null;
        Lesson item=new Lesson(q,cue,(String)value);
        return item.current(names,routes,true)?item:null;
    }
    static String forgetKey(String q) {
        if(!q.startsWith("forget pattern "))return null;
        String cue=q.substring(15);
        return cue.equals(ExpertCli.wholeCue(cue+" bills"))?PREFIX+cue:null;
    }
    static String summary(Map<String,?> routes) {
        StringBuilder result=new StringBuilder();
        for(String key:new TreeSet<>(routes.keySet())) {
            if(!key.startsWith(PREFIX))continue;
            String cue=key.substring(PREFIX.length());
            if(!key.equals(forgetKey("forget pattern "+cue)))continue;
            Object label=routes.get(key);
            if(Arrays.asList("Sum","Average","Maximum").contains(label))
                result.append("\n\nDory pattern: ").append(cue).append(" -> ").append(label)
                    .append("\nRemove with: forget pattern ").append(cue);
        }
        return result.toString();
    }
}
