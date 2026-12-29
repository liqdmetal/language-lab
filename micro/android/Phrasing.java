package lab.pocket;

import java.util.regex.*;

/** Whole requests only. Share wrappers across tools, never discard unknown qualifiers. */
final class Phrasing {
    private static final Pattern WRAP=Pattern.compile(
        "(?:please )?(?:(?:can|could|would) you )?(?:(?:show|tell|give) (?:me )?|what is |find |check )?"
        +"(?:(?:the|my|a) )?([a-z ]+?)(?: please)?");
    private static final Pattern[] FORMS={
        Pattern.compile("(?:how long is (?:this|that|the text) in words|word (?:count|tally)|(?:number|count|total number) of words|how many words(?: are there| altogether)?)"),
        Pattern.compile("(?:(?:count|how many|number of) (?:nonempty lines|lines (?:with text|containing text|that (?:contain text|are not empty)|contain text)))"),
        Pattern.compile("(?:(?:which |list |show )?(?:duplicate lines|repeated lines|lines (?:that )?(?:repeat|are repeated|are duplicates)))"),
        Pattern.compile("(?:where did (?:the|my) money go by category|category (?:totals|breakdown)|(?:sum |total |group |break down |tally |breakdown of |break )?(?:my )?(?:expenses|spending|costs|purchases) (?:grouped |down )?(?:by|per) (?:category|group)|how much (?:went to|did i spend in) each category)"),
        Pattern.compile("(?:(?:for |spot )?(?:recurring|repeating|repeated monthly) (?:bills|charges|payments|expenses)|(?:which )?(?:bills|charges|payments|expenses) (?:that )?(?:recur|repeat|keep repeating|happen regularly)(?: every month| monthly)?|are any (?:bills|charges|payments|expenses) showing up again)"),
        Pattern.compile("(?:how many monday to friday days|(?:working day|weekday) count|(?:count|tally) (?:the )?weekdays)"),
        Pattern.compile("(?:how far apart are (?:the|these) dates|how many days are between (?:the|these) dates|days separating (?:the|these) dates|duration in days|length of (?:this|the) interval in days|(?:days|(?:number of|count the) days) (?:between (?:these|the) dates|from start to finish))"),
        Pattern.compile("(?:(?:url|hyperlink) count|number of clickable urls|how many anchors do we have)"),
        Pattern.compile("how many (?:controls|switches|toggles) are (?:currently |turned )?on"),
        Pattern.compile("(?:(?:which count represents |number of )?(?:controls|switches|toggles) that are off|how many (?:controls|switches|toggles|settings) (?:are |do we have )(?:currently |turned )?off|number of inactive (?:controls|switches|toggles))"),
        Pattern.compile("(?:middle (?:number|value|figure) when sorted|median value)"),
        Pattern.compile("(?:gap|difference) between (?:high and low|highest and lowest|maximum and minimum)"),
        Pattern.compile("(?:cheapest|least expensive) (?:grocery |household |travel )?(?:purchase|item|cost|price)(?: here)?"),
        Pattern.compile("(?:button (?:count|tally)|count every button on this page|how many (?:push )?buttons (?:appear|are there)(?: here)?)"),
        Pattern.compile("(?:extract (?:the )?dates(?: here)?|pull (?:calendar )?dates out|pull (?:the )?dates from (?:my|this) note)"),
        Pattern.compile("(?:weekday of the end date|what day of the week is the deadline|(?:what|which) weekday does (?:the|my) (?:deadline|end date) (?:land|fall) on)"),
        Pattern.compile("(?:list )?dates (?:every week|seven days apart|at weekly intervals)")
    };
    private static final String[] COMMAND={"Count words","Count nonblank lines","Duplicate lines",
        "Category totals","Recurring","Weekdays","Days between","Count links","Count enabled controls","Count disabled controls",
        "Median","Range","Minimum","Count buttons","Extract dates","Due day","Weekly dates"};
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
