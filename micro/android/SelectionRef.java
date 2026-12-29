package lab.pocket;

import java.util.regex.*;

/** Only whole references to an approved selection. Never interpret its contents. */
final class SelectionRef {
    private static final Pattern FOLLOW=Pattern.compile(
        "(?:and|what about|how about|now show me) (?:the )?([a-z ]+?)"
        +"|(?:give me |show me )?(?:the )?([a-z ]+?) (?:of|for|from|on) (?:those|these|the same (?:data|selection))");
    private static final Pattern OFF=Pattern.compile("how many (?:of them )?are (?:off|disabled)");
    private static final Pattern ON=Pattern.compile("how many (?:of them )?are (?:on|enabled)");
    static String action(String q) {
        if(q.length()>96)return null;
        if(OFF.matcher(q).matches())return "Count disabled controls";
        if(ON.matcher(q).matches())return "Count enabled controls";
        Matcher m=FOLLOW.matcher(q);
        if(!m.matches())return null;
        String noun=m.group(1)==null?m.group(2):m.group(1);
        switch(noun) {
            case "total":case "sum":return "Sum";
            case "mean":case "average":return "Average";
            case "minimum":case "smallest":case "lowest":return "Minimum";
            case "maximum":case "largest":case "highest":return "Maximum";
            case "median":return "Median";
            case "range":return "Range";
            case "links":case "link count":return "Count links";
            case "buttons":case "button count":return "Count buttons";
            case "disabled ones":return "Count disabled controls";
            case "enabled ones":return "Count enabled controls";
            case "word count":return "Count words";
            case "nonblank lines":return "Count nonblank lines";
            case "duplicate lines":return "Duplicate lines";
            case "dates in it":return "Extract dates";
            case "days between":return "Days between";
            case "weekdays":return "Weekdays";
            case "due day":return "Due day";
            case "weekly dates":return "Weekly dates";
            case "category totals":return "Category totals";
            case "recurring expenses":case "recurring charges":return "Recurring";
            default:return null;
        }
    }
}
