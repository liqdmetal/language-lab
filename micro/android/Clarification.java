package lab.pocket;

import java.util.regex.*;

/** A closed choice between two supported reads. No free-form command dispatch. */
final class Clarification {
    private enum Pair {
        CENTER("Average","Median","the mean","the middle after sorting",
            "(?:typical (?:value|amount|number|price|cost)|middle (?:figure|value)|central value)"),
        LIMIT("Minimum","Maximum","the lowest","the highest",
            "(?:extreme (?:value|number)|price extreme)"),
        TEXT("Count words","Count nonblank lines","words","nonblank lines",
            "(?:amount of text|text count|size of (?:this|my) text)"),
        PAGE("Count links","Count buttons","links","buttons",
            "(?:page count by type|clickable item count|count clickable items)"),
        PHONE("Count enabled controls","Count disabled controls","on","off",
            "(?:(?:switch|toggle|control) count by state|count (?:switches|toggles|controls) by state)"),
        PERIOD("Days between","Weekdays","calendar days","weekdays",
            "(?:day count|number of days|days to count)"),
        SPEND("Category totals","Recurring","totals by category","recurring charges",
            "(?:spending overview|expense overview|bill breakdown)");
        final String first,second,a,b;
        final Pattern form;
        Pair(String first,String second,String a,String b,String form) {
            this.first=first;this.second=second;this.a=a;this.b=b;
            this.form=Pattern.compile(form);
        }
    }
    private static final Pattern REQUEST=Pattern.compile(
        "(?:please )?(?:(?:can|could|would) you )?(?:check |show (?:me )?|give me |work out |what is |calculate )?"
        +"(?:(?:the|my) )?([a-z ]+?)(?: please)?");
    private final Pair pair;
    final String query,inline;
    private Clarification(Pair pair,String query,String inline) {
        this.pair=pair;this.query=query;this.inline=inline;
    }
    // Resolve an ambiguous statistic locally before considering the optional expert.
    private static final Pattern TYPICAL=Pattern.compile(
        "typical (?:grocery |shopping |household |travel )?"
        +"(?:bills|costs|purchases|prices|amounts|expenses|values|numbers|figures|charges|receipts|payments|fees)");
    static Clarification typical(String q,String inline) {
        Matcher m=REQUEST.matcher(q);
        return m.matches() && TYPICAL.matcher(m.group(1)).matches()?new Clarification(Pair.CENTER,q,inline):null;
    }
    static Clarification match(String q,String inline) {
        if(q.length()>96)return null;
        Matcher m=REQUEST.matcher(q);
        if(m.matches())for(Pair pair:Pair.values())
            if(pair.form.matcher(m.group(1)).matches())return new Clarification(pair,q,inline);
        return null;
    }
    String label(boolean first) {return first?pair.first:pair.second;}
    String prompt() {
        return "Which did you mean?\n1. "+pair.first+" ("+pair.a+")\n2. "+pair.second+" ("+pair.b+")"
            +"\nSay first, second or cancel.";
    }
    String choose(String q) {
        if(q.length()>64)return null;
        String answer=q.replaceFirst("^(?:i meant |use |choose |option |go with |i want )","").replaceFirst(" please$","");
        if(answer.matches("1|one|(?:the )?first(?: one)?") || answer.equals(Engine.key(pair.first)) || answer.equals(pair.a))return pair.first;
        if(answer.matches("2|two|(?:the )?second(?: one)?") || answer.equals(Engine.key(pair.second)) || answer.equals(pair.b))return pair.second;
        if(pair==Pair.CENTER && answer.matches("mean|the average|arithmetic mean"))return pair.first;
        if(pair==Pair.CENTER && answer.matches("the median|middle one|the middle one"))return pair.second;
        if(pair==Pair.LIMIT && answer.equals("lowest"))return pair.first;
        if(pair==Pair.LIMIT && answer.equals("highest"))return pair.second;
        return null;
    }
}
