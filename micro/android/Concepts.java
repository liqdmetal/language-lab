package lab.pocket;

import java.util.*;

/** Last local vote. Unknown qualifiers, repeated concepts and training conflicts abstain. */
final class Concepts {
    private static final Map<String,Character> vocabulary=new HashMap<>();
    private static final Map<String,String> actions=new HashMap<>();
    private static final Map<String,String> folds=new LinkedHashMap<>();
    static {
        for(String pair:ExpertData.FOLDS.split("\\|")) {
            int colon=pair.indexOf(':');
            folds.put(" "+pair.substring(0,colon)+" "," "+pair.substring(colon+1)+" ");
        }
        String codes="ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz";
        int i=0;
        for(String group:ExpertData.ALIASES.split("\\|")) {
            for(String word:group.split(" "))vocabulary.put(word,codes.charAt(i));
            i++;
        }
        for(String word:ExpertData.SKIP.split(" "))vocabulary.put(word,' ');
        for(String row:ExpertData.PROTOTYPES.split("\\|")) {
            int cut=Math.max(row.indexOf('+'),row.indexOf('?'));
            actions.put(row.substring(0,cut),row.substring(cut));
        }
    }
    static String vote(String q) {
        if(q.length()>96 || Ensemble.blocked(q))return null;
        q=" "+q+" ";
        for(Map.Entry<String,String> e:folds.entrySet())
            if(q.contains(e.getKey()))q=q.replace(e.getKey(),e.getValue());
        char[] key=new char[4];
        int n=0;
        for(String word:q.trim().split(" ")) {
            Character c=vocabulary.get(word);
            if(c==null)return null;
            if(c==' ')continue;
            if(n==key.length)return null;
            key[n++]=c;
        }
        if(n<2)return null;
        Arrays.sort(key,0,n);
        return actions.get(new String(key,0,n));
    }
}
