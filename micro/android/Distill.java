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
    static String cue(String phrase) {
        Matcher m=REQUEST.matcher(phrase);
        return m.matches()?m.group(1):null;
    }
}
