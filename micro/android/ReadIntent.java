package lab.pocket;

import java.util.regex.*;

/** A closed menu of reads on new selections. Never open a file or calendar. */
enum ReadIntent {
    WORD("Count words","word count|word tally|number of words|word total",
        "draft|memo|excerpt|passage|paragraph|document|note|transcript"),
    DAY("Weekdays","weekday count|weekday tally|number of weekdays|total weekdays",
        "date range|period|interval|span|window"),
    COST("Category totals","category totals|category breakdown|totals by category|spending by category",
        "receipts|charges|bills|expenses|purchases|ledger|statement|transactions|invoices");

    final String action,cues;
    final Pattern request;
    ReadIntent(String action,String cues,String inputs) {
        this.action=action;this.cues=cues;
        request=Pattern.compile("(?:please )?(?:(?:can|could|would) you )?(?:show me |show |give me |get |what is )?"
            +"(?:the )?("+cues+") (?:for|in|of) (?:my |this |the |these )?(?:"+inputs+")(?: please)?");
    }
    static ReadIntent match(String q) {
        if(q.length()<=96)for(ReadIntent r:values())if(r.request.matcher(q).matches())return r;
        return null;
    }
    String cue(String q) {
        Matcher m=request.matcher(q);
        return m.matches()?m.group(1):null;
    }
}
