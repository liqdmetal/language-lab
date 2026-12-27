package lab.pocket;

import java.util.regex.*;

/** One replaceable noun group. Keep the owner's operation word fixed. */
final class Distill {
    private static final Pattern REQUEST=Pattern.compile(
        "(?:please |can you |could you )?(?:show me |give me )?"
        +"(?:the |my )?(combine|combined|add|typical|biggest|greatest) "
        +"(?:all (?:of )?)?(?:my |these |the )?(?:grocery |shopping |household |travel )?"
        +"(?:bills|costs|purchases|prices|amounts|expenses|values|numbers|figures|entries|items|charges|receipts|payments|fees)"
        +"(?: please)?");
    // No free-form slots. The verb and domain identify a family, while two
    // different nouns must independently demonstrate the same read operation.
    private static final Pattern FAMILY=Pattern.compile(
        "(scan|review|check|inspect) my (?:(memo|draft|notes|document|outline|transcript)"
        +"|(timeline|window|interval|span|timeframe)|(receipts|purchases|charges|payments|bills))");
    static String family(String phrase) {
        Matcher m=FAMILY.matcher(phrase);
        if(!m.matches())return null;
        int mode=m.group(2)!=null?4:m.group(3)!=null?5:6;
        return mode+"/"+m.group(1);
    }
    static boolean allowed(String family,String command) {
        if(family==null)return false;
        switch(family.charAt(0)) {
            case '4':return command.equals("Text brief") || command.equals("Count words");
            case '5':return command.equals("Deadline brief") || command.equals("Days between");
            case '6':return command.equals("Spend report") || command.equals("Category totals");
            default:return false;
        }
    }
    static String cue(String phrase) {
        Matcher m=REQUEST.matcher(phrase);
        return m.matches()?m.group(1):null;
    }
}
