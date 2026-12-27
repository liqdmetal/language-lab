package lab.pocket;

import java.util.*;
import java.util.regex.*;

/** One local stopwatch. Only explicitly confirmed durations contribute to planning. */
final class Pace {
    private static final long DAY=86400000L;
    static final String TIMER="focus", SAMPLE="actual/";
    static final Pattern START=Pattern.compile("start (?:task )?#?([1-9][0-9]{0,8}|[a-z]+)");
    static final Pattern FINISHED=Pattern.compile("(?:finished|finish|done|completed) (?:task )?#?([1-9][0-9]{0,8}|[a-z]+) in (.+)");
    static boolean handles(String q) {
        return q.matches("pace|my pace|reset pace|replan|pause|resume|finish|stop timing|timer status|focus help")
            || START.matcher(q).matches() || FINISHED.matcher(q).matches();
    }

    final Staff list;
    final int boot,count;
    private final Map<String,List<Double>> samples=new HashMap<>();
    final long now;
    Staff.Task active;
    long elapsed;
    boolean running,expired;
    Pace(Staff staff,Map<String,?> prefs,long now,int boot) {
        this.list=staff;this.boot=boot;this.now=now;
        int measured=0;
        for(Staff.Task t:staff.finished) {
            Object actual=prefs.get(SAMPLE+t.id);
            if(t.minutes>0 && actual instanceof Integer && (Integer)actual>0) {
                samples.computeIfAbsent(t.bucket(),key->new ArrayList<>()).add((Integer)actual/(double)t.minutes);
                measured++;
            }
        }
        count=measured;
        Object record=prefs.get(TIMER);
        if(!(record instanceof String))return;
        String[] f=((String)record).split("/");
        int id=Integer.parseInt(f[0]);
        long stamp=Long.parseLong(f[2]);
        running=stamp>=0;
        elapsed=Long.parseLong(f[3]);
        if(running)elapsed+=now-stamp;
        expired=boot<0 || Integer.parseInt(f[1])!=boot || stamp>now || elapsed<0 || elapsed>=DAY;
        for(Staff.Task t:staff.open)if(t.id==id)active=t;
        if(active==null)expired=true;
    }
    String timer(Staff.Task t,boolean run) {
        if(boot<0)throw new IllegalArgumentException("Use finished task with a duration on this device.");
        return t.id+"/"+boot+"/"+(run?now:-1)+"/"+(active==t && !expired?elapsed:0);
    }
    Staff.Task task(String id) {
        String n=Shell.numbers(id);
        for(Staff.Task t:list.open)if(Integer.toString(t.id).equals(n))return t;
        throw new IllegalArgumentException("Choose an open task. Type tasks.");
    }
    int measured() {
        if(expired || active==null || elapsed<60000)throw new IllegalArgumentException("Record at least one minute first, or enter a duration with finished task.");
        return (int)((elapsed+30000L)/60000);
    }
    String status() {
        if(expired)return "Timing expired. Use stop timing to discard it.";
        if(active==null)return "No task timed. Try start task 1.";
        return (running?"Timing ":"Paused ")+active.display(list.today)+"\n"+(elapsed/60000)+" min "+(elapsed/1000%60)+" sec worked"+(active.minutes==0?"":"\n"+Math.max(0,remainingWork(active))+" min estimated left");
    }
    private double factor(String bucket) {
        List<Double> ratios=samples.get(bucket);
        if(ratios==null || ratios.size()<3)return 1;
        Collections.sort(ratios);
        int n=ratios.size();
        double middle=(ratios.get((n-1)/2)+ratios.get(n/2))/2;
        return Math.max(0.5,Math.min(3,middle));
    }
    String pace() {
        StringBuilder text=new StringBuilder(count+" measured tasks with estimates.\n");
        for(String bucket:new TreeSet<>(samples.keySet())) {
            int n=samples.get(bucket).size();
            text.append("\n").append(bucket.replaceFirst("^(title|group)/","")).append(" - ")
                .append(n<3?n+" of 3 samples":Math.round(100*factor(bucket))+"% of estimate ("+n+")");
        }
        return text+"\n\nOnly matching names or groups adjust after three samples. Type reset pace to erase durations.";
    }
    int planned(Staff.Task t) {return (int)Math.ceil(t.minutes*factor(t.bucket())-1e-9);}
    int remainingWork(Staff.Task t) {
        return planned(t)-(t==active && !expired?(int)(elapsed/60000):0);
    }
    // Apply only to the transient planning copy. Preserve the owner's original estimate.
    void adapt() {
        for(Staff.Task t:list.open)if(t.minutes>0) {
            int minutes=remainingWork(t);
            if(t==active && !expired) {
                if(minutes<=0) {t.overrun=true;minutes=0;}
            }
            t.original=t.minutes;
            t.minutes=minutes;
        }
    }
    static int remaining(long until,long now) {
        return (int)Math.max(0,Math.min(TimePlan.MAX,(until-now)/60000));
    }
}
