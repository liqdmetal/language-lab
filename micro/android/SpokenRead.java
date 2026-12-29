package lab.pocket;

import java.util.regex.*;

/** Match an entire spoken request. Unknown words cannot be silently dropped. */
final class SpokenRead {
    private static final Pattern FRAME=Pattern.compile(
        "(?:hey |okay |ok )?(?:(?:could|can|would) (?:you|we) |i (?:want|need)(?: to)? |is there a way (?:you|we) can )?(?:please )?"
        +"(?:help me )?(?:tell me |show me |give me |work out |figure out |calculate |find |check |get me |get )?"
        +"(.+?)(?: for me)?(?: please|,? can you help|,? can you find it for me)?");
    private static final String NUM="(?:every (?:single )?(?:number|value|price|amount|figure)|(?:all (?:of )?)?(?:(?:my|these|those|the) )?"
        +"(?:listed |given )?(?:numbers|values|figures|amounts|prices|costs|fees|charges|payments|bills|expenses|purchases))(?: in (?:this|the) list| listed above)?";
    private static final String TEXT="(?:(?:my|this|that|the) )?(?:text|draft|memo|passage|paragraph|document|note|article|essay|message|excerpt|transcript|input|line|sentence|phrase|next line|string)";
    private static final String DATES="(?:(?:in|during|over|for) (?:this|the|that|my) (?:period|range|interval|date range|span|window)|between (?:these|the|those) (?:two )?dates)";
    private static final String COST="(?:(?:my|these|the|those) )?(?:expenses|spending|purchases|costs|payments|charges|transactions)";
    private static final String ASK="(?:(?:what is|what's|whats) )?(?:the )?";
    private static final Pattern SUM=Pattern.compile(
        "(?:add up|sum up|total up|tally up|add|sum|total) "+NUM+"(?: up| together)?"
        +"|(?:what|how much) do "+NUM+" (?:come|add up|amount) to"
        +"|"+ASK+"(?:grand total|sum|total) (?:of|for) "+NUM);
    private static final Pattern AVG=Pattern.compile(
        ASK+"(?:average|arithmetic mean|mean) (?:of|for|across) "+NUM
        +"|(?:average|average out) "+NUM+"|what do "+NUM+" average out to");
    private static final Pattern MAX=Pattern.compile(
        "(?:(?:which|what) (?:one )?of "+NUM+" is (?:the )?(?:highest|biggest|largest|greatest)"
        +"|"+ASK+"(?:highest|largest|biggest|greatest|maximum|top) (?:value|number|amount|price|figure)"
        +"(?: here| there| in (?:the|this) list| (?:in|among|out of|from) "+NUM+")?)");
    private static final Pattern WORD=Pattern.compile(
        "how many words(?: are there| are)? in "+TEXT
        +"|how many words does "+TEXT+" (?:have|contain)"
        +"|(?:count|tally|tally up|add up) (?:every word|(?:all )?(?:the )?(?:number of )?words) in "+TEXT
        +"|"+ASK+"(?:word count|number of words) (?:in|of|for) "+TEXT);
    private static final Pattern DAY=Pattern.compile(
        "(?:how many weekdays(?: are there| are| fall)?|(?:count|tally) (?:the )?weekdays|"
        +ASK+"(?:number of weekdays|weekday count)) "+DATES);
    private static final Pattern CATEGORY=Pattern.compile(
        "(?:break down|total up|total|sum|add up) "+COST+" (?:by|per|for each|for every) category"
        +"|(?:sum|total|total up|add up) (?:each|every) category's (?:expenses|spending|costs)"
        +"|"+ASK+"totals? (?:in|for) each (?:spending |expense )?category"
        +"|how much (?:did i spend|was spent|went) (?:in|on|for) each category"
        +"|"+ASK+"(?:total|totals|breakdown) (?:of|for) "+COST+" (?:by|per) category");

    static String match(String query) {
        if(query.length()>96 || Ensemble.blocked(query))return null;
        Matcher m=FRAME.matcher(query);
        if(!m.matches())return null;
        String q=m.group(1);
        if(SUM.matcher(q).matches())return "Sum";
        if(AVG.matcher(q).matches())return "Average";
        if(MAX.matcher(q).matches())return "Maximum";
        if(WORD.matcher(q).matches())return "Count words";
        if(DAY.matcher(q).matches())return "Weekdays";
        if(CATEGORY.matcher(q).matches())return "Category totals";
        return null;
    }
}
