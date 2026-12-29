package lab.pocket;

import java.util.*;
import java.io.*;

/** Optional adb shell entry point for the isolated on-device model runner. */
public final class ExpertCli {
    static boolean eligible(String raw) {
        String q=Engine.key(raw).replaceFirst("[?.]$","");
        if(!q.matches("[a-z ]{3,96}") || Ensemble.blocked(q) ||
           q.matches(".*\\b(teach|forget|timer|event|call|message|text|book|schedule|skip|drop|filter|ignore|less|more|minus|over|under|above|below|top|bottom|outliers|refunds|third|some|each|tax|discount)\\b.*"))
            return false;
        Shell s=new Shell();
        s.submitBase(q);return s.missed();
    }

    private static final Set<String> TERMS=new HashSet<>(Arrays.asList(
        ("please can could you show give tell me what is the my this these those all of for in here together "
        +"sum total combine combined add mean average typical largest biggest highest maximum greatest "
        +"grocery groceries shopping household travel monthly weekly bills costs purchases prices amounts "
        +"expenses values numbers figures entries column items charges receipts payments fees").split(" ")));
    static boolean conflicting(String q) {
        int operations=0;
        for(String word:q.split(" "))
            if(word.matches("sum|combine|combined|add|mean|average|typical|largest|biggest|highest|maximum|greatest|minimum|median|range")
                    && ++operations>1)return true;
        return false;
    }
    static boolean supported(String query) {
        if(!query.matches("[a-z ]{3,96}") || !eligible(query))return false;
        int operations=0;
        boolean object=false;
        for(String word:query.split(" ")) {
            if(!TERMS.contains(word))return false;
            if(word.matches("sum|total|combine|combined|add|mean|average|typical|largest|biggest|highest|maximum|greatest"))operations++;
            if(word.matches("bills|costs|purchases|prices|amounts|expenses|values|numbers|figures|entries|column|items|charges|receipts|payments|fees"))object=true;
        }
        return operations==1 && object;
    }

    // Spend a model call only for an unambiguous whole-selection read.
    // Label validation and the user's review remain independent of this gate.
    private static final java.util.regex.Pattern WHOLE=java.util.regex.Pattern.compile(
        "(?:please )?(?:(?:can|could|would) you )?(?:(?:show|give|tell) me |what is )?"
        +"(?:the )?(sum|total|combine|combined|add|mean|average|largest|biggest|highest|maximum|greatest) "
        +"(?:of )?(?:all (?:of )?)?(?:my |these |those |the )?(?:grocery |shopping |household |travel )?"
        +"(?:bills|costs|purchases|prices|amounts|expenses|values|numbers|figures|entries|column|items|charges|receipts|payments|fees)"
        +"(?: together)?(?: please)?");
    static String wholeCue(String q) {
        if(q.length()>96)return null;
        java.util.regex.Matcher m=WHOLE.matcher(q);
        if(m.matches())return m.group(1);
        ReadIntent read=ReadIntent.match(q);
        return read==null?null:read.cue(q);
    }
    static boolean escalatable(String q) {
        return ReadIntent.match(q)!=null?eligible(q):wholeCue(q)!=null && supported(q);
    }

    static boolean agrees(String query,String action) {
        ReadIntent read=ReadIntent.match(query);
        if(read!=null)return read.action.equals(action) && eligible(query);
        if(!supported(query))return false;
        String label=action.equals("Sum")?"SUM":action.equals("Average")?"MEAN":action.equals("Maximum")?"MAX":"NONE";
        return !label.equals("NONE") && hint(query,label).equals(action);
    }

    static String hint(String raw,String label) {
        if(!eligible(raw))return "STOP";
        String q=Engine.key(raw);
        ReadIntent read=ReadIntent.match(q);
        if(read!=null)return read.name().equals(label)?read.action:"STOP";
        // The model can propose a menu item only with independent supporting terms.
        if(label.equals("SUM") && q.matches(".*\\b(sum|total|combine|combined|add)\\b.*"))return "Sum";
        if(label.equals("MEAN") && q.matches(".*\\b(mean|average|typical)\\b.*"))return "Average";
        if(label.equals("MAX") && q.matches(".*\\b(largest|biggest|highest|maximum|greatest)\\b.*"))return "Maximum";
        return "STOP";
    }

    public static void main(String[] args) throws IOException {
        String raw=new BufferedReader(new InputStreamReader(System.in,"UTF-8")).readLine();
        if(raw==null || raw.length()>96 || !raw.matches("[a-zA-Z ]{3,96}[?.]?")) {System.out.println("STOP");return;}
        System.out.println(args.length==0?(eligible(raw)?"ASK":"STOP"):hint(raw,args[0]));
    }
}
