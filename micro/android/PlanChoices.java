package lab.pocket;

import java.util.*;

/** Rank clarification choices only. No goals, dates, rows or reminder settings. */
final class PlanChoices {
    static final String ENABLED="enabled";
    private static final String[] OPTIONS={"compare months","largest category total","check recurring charges"};
    static boolean handles(String q) {
        return q.matches("enable plan learning|disable plan learning|plan preferences");
    }
    static String choice(String id) {
        switch(id) {
            case "compare-months":case "compare-months-and-remind-me-tomorrow":return OPTIONS[0];
            case "maximum-on-totals":return OPTIONS[1];
            case "recurring":return OPTIONS[2];
            default:return null;
        }
    }
    static boolean enabled(Map<String,?> prefs) {return Boolean.TRUE.equals(prefs.get(ENABLED));}
    static int count(Map<String,?> prefs,String option) {
        Object n=prefs.get(option);
        return enabled(prefs) && n instanceof Integer && (int)n>=0 && (int)n<=99?(int)n:0;
    }
    static String question(Map<String,?> prefs) {
        List<String> order=new ArrayList<>(Arrays.asList(OPTIONS));
        order.sort((a,b)->Integer.compare(count(prefs,b),count(prefs,a)));
        return "Which spending review? Say "+order.get(0)+", "+order.get(1)+", or "+order.get(2)+".";
    }
    static String status(Map<String,?> prefs) {
        if(!enabled(prefs))return "Plan learning off. Say enable plan learning.";
        StringBuilder text=new StringBuilder("Completed spending plans");
        for(String s:OPTIONS)text.append("\n").append(s).append("  ").append(count(prefs,s));
        return text.append("\nDisable plan learning erases counts.").toString();
    }
}
