package lab.pocket;

import java.util.regex.*;

/** Whole requests only. Share wrappers across tools, never discard unknown qualifiers. */
final class Phrasing {
    private static final Pattern WRAP=Pattern.compile(
        "(?:please )?(?:(?:can|could|would) you )?(?:(?:show|tell|give) (?:me )?|what is |find )?"
        +"(?:(?:the|my) )?([a-z ]+?)(?: please)?");
    private static final Pattern[] FORMS={
        Pattern.compile("(?:word (?:count|tally)|(?:number|count|total number) of words|how many words(?: are there)?)"),
        Pattern.compile("(?:(?:count|how many|number of) (?:nonempty lines|lines (?:with text|containing text|that (?:contain text|are not empty)|contain text)))"),
        Pattern.compile("(?:(?:which |list |show )?(?:duplicate lines|repeated lines|lines (?:that )?(?:repeat|are repeated|are duplicates)))"),
        Pattern.compile("(?:category (?:totals|breakdown)|(?:sum |total |group |break down )?(?:my )?(?:expenses|spending|costs|purchases) (?:by|per) category|how much (?:went to|did i spend in) each category)"),
        Pattern.compile("(?:(?:recurring|repeating) (?:charges|payments|expenses)|(?:which )?(?:charges|payments|expenses) (?:that )?(?:recur|repeat)(?: every month| monthly)?)"),
        Pattern.compile("(?:working day|weekday) count"),
        Pattern.compile("(?:days|(?:number of|count the) days) (?:between (?:these|the) dates|from start to finish)"),
        Pattern.compile("(?:url|hyperlink) count"),
        Pattern.compile("how many (?:controls|switches|toggles) are (?:currently |turned )?on"),
        Pattern.compile("how many (?:controls|switches|toggles) are (?:currently |turned )?off")
    };
    private static final String[] COMMAND={"Count words","Count nonblank lines","Duplicate lines",
        "Category totals","Recurring","Weekdays","Days between","Count links","Count enabled controls","Count disabled controls"};
    private static final Pattern VALUES=Pattern.compile(
        "(combine|sum|total|average|mean|highest|maximum|largest|biggest|greatest) "
        +"(?:my |these |the )?(?:grocery |household |shopping |travel )?"
        +"(?:bills|costs|purchases|prices|amounts|expenses|charges|receipts|payments|fees)");
    static String match(String q) {
        Matcher wrapper=WRAP.matcher(q);
        if(!wrapper.matches())return null;
        String core=wrapper.group(1);
        for(int i=0;i<FORMS.length;i++)if(FORMS[i].matcher(core).matches())return COMMAND[i];
        Matcher amount=VALUES.matcher(core);
        if(!amount.matches())return null;
        switch(amount.group(1)) {
            case "combine":case "sum":case "total":return "Sum";
            case "mean":case "average":return "Average";
            default:return "Maximum";
        }
    }
}
