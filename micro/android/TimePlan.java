package lab.pocket;

import java.time.*;
import java.util.*;
import java.util.regex.*;

/** Select complete tasks only. No calendar access, timers or completion side effects. */
final class TimePlan {
    static final int MAX=1440;
    private static final Pattern ASK=Pattern.compile("(?:what fits in|what can i (?:do|finish) in|i have|i've got|plan(?: for)?) (.+)");
    private static final Pattern DURATION=Pattern.compile("([0-9]{1,4}|[a-z]+(?:[ -][a-z]+)?)[ -]?(minutes?|mins?|hours?|hrs?)");
    private static final String[] TENS={"","","twenty","thirty","forty","fifty"};
    private static final String[] ONES={"","one","two","three","four","five","six","seven","eight","nine"};
    static boolean handles(String q) {
        return q.startsWith("plan until ") || ASK.matcher(q).matches();
    }
    private static IllegalArgumentException invalid() {
        return new IllegalArgumentException("Use 1 to 1440 whole minutes. Try I have 20 minutes.");
    }
    static int minutes(String words) {
        String text=Engine.key(words);
        if(text.equals("half an hour") || text.equals("half hour"))return 30;
        if(text.equals("an hour"))return 60;
        Matcher m=DURATION.matcher(text);
        if(!m.matches())throw invalid();
        String n=m.group(1).replace('-',' ');
        int amount=0;
        if(n.matches("[0-9]+"))amount=Integer.parseInt(n);
        else {
            String number=n.contains(" ")?null:Shell.numbers(n);
            if(number!=null)amount=Integer.parseInt(number);
            else for(int i=2;i<TENS.length;i++) {
                if(TENS[i].equals(n))amount=10*i;
                for(int j=1;j<ONES.length;j++)if(n.equals(TENS[i]+" "+ONES[j]))amount=10*i+j;
            }
        }
        if(m.group(2).startsWith("h"))amount*=60;
        if(amount<=0 || amount>MAX)throw invalid();
        return amount;
    }
    static int budget(String q,ZonedDateTime now) {
        if(q.startsWith("plan until ")) {
            LocalDateTime end=now.toLocalDate().atTime(Schedule.clock(q.substring(11)));
            List<ZoneOffset> offsets=now.getZone().getRules().getValidOffsets(end);
            if(offsets.size()!=1)throw new IllegalArgumentException("Choose a time outside the clock change.");
            long left=Duration.between(now.toInstant(),end.toInstant(offsets.get(0))).toMinutes();
            if(left<1 || left>MAX)throw new IllegalArgumentException("Choose a later time today with at least one full minute left.");
            return (int)left;
        }
        Matcher match=ASK.matcher(q);
        if(!match.matches())throw invalid();
        return minutes(match.group(1));
    }

    final List<Staff.Task> chosen=new ArrayList<>(),skipped=new ArrayList<>();
    final int budget;
    int used,unknown;
    private final LocalDate today;

    // Each digit counts a priority group. At most 100 tasks, so no carry across groups.
    static long value(Staff.Task t,LocalDate today) {
        int rank=t.rank(today);
        int power=rank<2?5-2*rank+(t.urgent?1:0):4-rank;
        long v=1;
        for(int k=0;k<power;k++)v*=101;
        return v;
    }
    TimePlan(Staff staff,int limit) {
        if(limit<1 || limit>MAX)throw invalid();
        budget=limit;today=staff.today;
        List<Staff.Task> tasks=staff.open;
        long[] best=new long[limit+1];
        BitSet[] use=new BitSet[tasks.size()];
        // Reverse order and include on equal scores to prefer earlier deadlines and IDs.
        for(int i=tasks.size()-1;i>=0;i--) {
            Staff.Task t=tasks.get(i);
            use[i]=new BitSet(limit+1);
            if(t.minutes==0) {unknown++;continue;}
            long score=value(t,today);
            for(int left=limit;left>=t.minutes;left--) {
                long candidate=score+best[left-t.minutes];
                if(candidate>=best[left]) {
                    best[left]=candidate;
                    use[i].set(left);
                }
            }
        }
        for(int i=0;i<tasks.size();i++) {
            Staff.Task t=tasks.get(i);
            if(use[i].get(limit-used)) {chosen.add(t);used+=t.minutes;}
            else skipped.add(t);
        }
    }
    String summary() {
        String total=used+" of "+budget+" min planned, "+(budget-used)+" min free.";
        if(chosen.isEmpty())return skipped.isEmpty()?"No open tasks.":total+" No estimated task fits.";
        return total+"\nStart with "+chosen.get(0).display(today);
    }
    String report() {
        StringBuilder out=new StringBuilder(summary());
        for(int i=1;i<chosen.size();i++)out.append("\n\nThen ").append(chosen.get(i).display(today));
        int important=0;
        for(Staff.Task t:skipped)if(t.overrun || t.urgent || t.rank(today)<=1) {
            if(important++==0)out.append("\n\nStill needs attention");
            if(important<=3)out.append("\n").append(t.display(today))
                .append(t.minutes==0?" (estimate needed)":t.minutes>budget?" (too long)":" (outside this plan)");
        }
        if(important>3)out.append("\nAnd ").append(important-3).append(" more. Type tasks.");
        if(unknown>0) {
            for(Staff.Task t:skipped)if(t.minutes==0) {
                out.append("\n\nNeeds an estimate: ").append(unknown).append(". Try estimate task ")
                    .append(t.id).append(" 10 minutes.");
                break;
            }
        } else if(chosen.isEmpty() && !skipped.isEmpty()) {
            int shortest=Integer.MAX_VALUE;
            for(Staff.Task t:skipped)shortest=Math.min(shortest,t.minutes);
            out.append("\n\nShortest task needs ").append(shortest).append(" min.");
        }
        return out.toString();
    }
}
