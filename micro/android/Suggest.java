package lab.pocket;

import java.util.*;

/** Tiny nearest-neighbor model over local examples. Output is only a shortcut index. */
final class Suggest {
    private static Set<String> grams(String phrase) {
        String text=" "+phrase+" ";
        Set<String> grams=new HashSet<>();
        for(int i=0;i+1<text.length();i++) grams.add(text.substring(i,i+2));
        return grams;
    }
    static int index(int domain,String query,Map<String,?> saved) {
        if(query.length()>96 || Ensemble.blocked(Engine.key(query))) return -1;
        int choice=spelling(domain,query,saved);
        return choice>=0 ? choice : Ensemble.index(domain,query);
    }
    static int spelling(int domain,String query,Map<String,?> saved) {
        if(query.length()>48) return -1;
        String q=Engine.key(query);
        if(!q.matches("[a-z ]{4,48}") || q.matches(".*\\b(no|not|never|only|except|and|or|then|send|email|delete|share|pay|post|save|schedule|cancel|transfer|upload|remove)\\b.*")) return -1;
        Set<String> input=grams(q);
        String[] examples=Engine.EXAMPLES[domain];
        double[] scores=new double[examples.length];
        for(int i=0;i<examples.length;i++) scores[i]=score(input,Engine.key(examples[i]));
        String prefix=domain+"/";
        for(Map.Entry<String,?> entry:saved.entrySet()) {
            if(!entry.getKey().startsWith(prefix) || !(entry.getValue() instanceof Integer)) continue;
            int i=(Integer)entry.getValue();
            String nickname=entry.getKey().substring(prefix.length());
            if(i>=0 && i<scores.length && Engine.teachable(nickname))
                scores[i]=Math.max(scores[i],score(input,nickname));
        }
        int best=-1;
        double high=0,second=0;
        for(int i=0;i<scores.length;i++) {
            if(scores[i]>high) {second=high;high=scores[i];best=i;}
            else second=Math.max(second,scores[i]);
        }
        return high>=0.68 && high-second>=0.15 ? best : -1;
    }
    private static double score(Set<String> input,String example) {
        Set<String> grams=grams(example);
        int same=0;
        for(String gram:grams) if(input.contains(gram)) same++;
        return 2.0*same/(input.size()+grams.size());
    }
}
