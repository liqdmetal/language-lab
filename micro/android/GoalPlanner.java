package lab.pocket;

import java.util.*;
import java.util.regex.*;

/** Full English clauses only. Compile outcomes to the same allowlisted IDs used by Workflow. */
final class GoalPlanner {
    static final String HELP="Try these goals\n\nCompare my spending with last month and remind me tomorrow\n"
        +"Find my largest category total\nCheck my document for dates and duplicate lines\n"
        +"Review my deadline\nPlan workflow sum and average then count words\n\n"
        +"Review the plan and say start plan. Each action needs approval. Say cancel to stop.";
    static final String[] INPUT={"","enter numbers","enter link and button labels","enter on or off states",
        "paste text","enter two dates","enter expense rows"};
    static final String QUESTION="Which spending review? Say compare months, largest category total, or check recurring charges.";
    private static final Pattern JOIN=Pattern.compile("(?:, ?(?:and then |and |then )?| (?:and then|then|and) )");
    private static final Pattern CATEGORY=Pattern.compile("(?:what is |find |show |calculate )?(?:my |the )?(largest|highest|smallest|lowest|average|median) category total");
    private static final Pattern COMPARE=Pattern.compile("compare (?:my )?(?:spending|expenses)(?: this month)? (?:with|to|against) last month");
    private static final String CHANGE="how has my spending changed since last month";
    private static final String DAYS="how many days and weekdays until my deadline";
    private static final Pattern CHECK=Pattern.compile("check (?:my |this )?(?:document|text|note) for (.+)");
    private static final Map<String,String> ACTIONS=new HashMap<>();
    private static void action(String id,String... phrases) {
        for(String phrase:phrases)ACTIONS.put(phrase,id);
    }
    static {
        action("sum","sum","total","add up my numbers","total my numbers");
        action("average","average","find the average","average my numbers");
        action("minimum","minimum","find the minimum");
        action("maximum","maximum","find the maximum");
        action("median","median","find the median");
        action("count-words","count words","count the words","word count");
        action("count-nonblank-lines","count nonblank lines");
        action("extract-dates","dates","find dates","extract dates","list dates");
        action("duplicate-lines","duplicate lines","find duplicate lines","list duplicate lines");
        action("days-between","days between","count calendar days");
        action("weekdays","weekdays","count weekdays");
        action("due-day","due day","find the due day");
        action("category-totals","category totals","total by category","break down my spending by category");
        action("recurring","check recurring charges","find recurring charges");
        action("count-links","count links");action("count-buttons","count buttons");
        action("count-enabled-controls","count enabled controls");
        action("count-disabled-controls","count disabled controls");
    }
    private static String normalize(String q) {
        return q.replaceFirst("^(?:please |can you |could you )","").replaceFirst(" please$","");
    }
    static boolean handles(String q) {
        if(q.startsWith("plan workflow ") || q.equals("plan workflow") || q.equals("planning help"))return true;
        if(q.length()>256)return false;
        String goal=normalize(q);
        return goal.matches("review my (?:spending|deadline|document|numbers)|check my (?:page|controls)")
            || goal.equals(DAYS) || goal.startsWith(CHANGE) || goal.startsWith("compare my spending ") || goal.startsWith("compare my expenses ")
            || CATEGORY.matcher(goal).matches() || CHECK.matcher(goal).matches();
    }
    private static IllegalArgumentException unsupported() {
        return new IllegalArgumentException("I couldn't plan the whole request. Try planning help.");
    }
    /** Empty means the owner must choose a spending goal first. */
    static List<String> goals(String query,boolean clarifying) {
        if(query.length()>256 || !query.matches("[a-z ,]+"))throw unsupported();
        String q=normalize(query.replaceFirst("^plan workflow ",""));
        if(clarifying && !q.matches("compare months|largest category total|check recurring charges"))throw unsupported();
        if(q.equals("review my spending"))return Collections.emptyList();
        if(q.equals(DAYS))return Arrays.asList("days-between","weekdays");
        Matcher doc=CHECK.matcher(q);
        boolean document=doc.matches();
        String[] clauses=JOIN.split(document?doc.group(1):q,-1);
        if(clauses.length>4)throw unsupported();
        List<String> out=new ArrayList<>();
        for(String clause:clauses) {
            String id=ACTIONS.get(clause);
            if(document && (id==null || !id.matches("extract-dates|duplicate-lines|count-words|count-nonblank-lines")))throw unsupported();
            Matcher category=CATEGORY.matcher(clause);
            if(category.matches()) {
                String metric=category.group(1);
                if(metric.matches("largest|highest"))metric="maximum";
                if(metric.matches("smallest|lowest"))metric="minimum";
                out.add(metric+"-on-totals");
            } else if(COMPARE.matcher(clause).matches() || clause.equals(CHANGE) || clause.equals("compare months"))out.add("compare-months");
            else if(clause.matches("remind me tomorrow(?: to review (?:it|that))?")) {
                if(out.isEmpty() || !out.get(out.size()-1).equals("compare-months"))throw unsupported();
                out.set(out.size()-1,"compare-months-and-remind-me-tomorrow");
            } else if(clause.equals("review my deadline"))Collections.addAll(out,"days-between","weekdays","due-day");
            else if(clause.equals("review my document"))Collections.addAll(out,"count-words","extract-dates","duplicate-lines");
            else if(clause.equals("review my numbers"))Collections.addAll(out,"sum","average","minimum","maximum");
            else if(clause.equals("check my page"))Collections.addAll(out,"count-links","count-buttons");
            else if(clause.equals("check my controls"))Collections.addAll(out,"count-enabled-controls","count-disabled-controls");
            else if(id!=null)out.add(id);
            else throw unsupported();
        }
        return out;
    }
}
