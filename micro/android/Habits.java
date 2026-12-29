package lab.pocket;

import java.util.*;

/** Aggregate feedback only. No titles, task IDs, exact times or event log on disk. */
final class Habits {
    static final String ENABLED="enabled";
    static final String HELP="enable learning\nmy habits\nlater\nskip this\nreset learning\ndisable learning\n\n"
        +"After three responses for a time and length, choices can break ties. "
        +"Later pauses a suggestion for 15 minutes, skip for 5, in this session.";
    enum Response { START, LATER, SKIP }
    private static final String[] PERIOD={"Morning","Afternoon","Evening"};
    private static final String[] LENGTH={"1-10 min","11-30 min","31+ min"};
    private final Map<String,?> data;
    private final Map<Integer,Long> deferred;
    private final int period;
    final boolean enabled;
    Habits(Map<String,?> data,Map<Integer,Long> deferred,int hour) {
        this.data=data;this.deferred=deferred;
        period=hour<12?0:hour<18?1:2;
        enabled=Boolean.TRUE.equals(data.get(ENABLED));
    }
    static boolean handles(String q) {
        return q.matches("enable learning|disable learning|reset learning|my habits|learning help|later|not now|skip this|skip it");
    }
    boolean hidden(int id,long now) {return deferred.getOrDefault(id,0L)>now;}
    String key(int minutes) {
        return !enabled || minutes<=0?null:period+"/"+(minutes<=10?0:minutes<=30?1:2);
    }
    // Three byte counters per bucket. Halve old evidence to leave room for changing habits.
    private static int count(int packed,int index) {return (packed >>> (8*index)) & 255;}
    private static int total(int packed) {return count(packed,0)+count(packed,1)+count(packed,2);}
    private int read(String key) {
        Object v=key==null?null:data.get(key);
        return v instanceof Integer?(Integer)v:0;
    }
    int updated(String key,Response response) {
        int packed=read(key);
        if(total(packed)>=24)packed=(packed & 0xfefefe)>>>1;
        return packed+(1<<(response.ordinal()*8));
    }
    int score(int minutes) {
        int packed=read(key(minutes)),n=total(packed);
        if(n<3)return 0;
        return (2*count(packed,0)-count(packed,1)-2*count(packed,2))*100/(n+4);
    }
    String summary() {
        if(!enabled)return "Learning is off. Try enable learning.";
        StringBuilder out=new StringBuilder("Learning on. Recent counts by local time and task length.");
        for(int i=0;i<3;i++)for(int j=0;j<3;j++) {
            int v=read(i+"/"+j);
            if(total(v)==0)continue;
            out.append("\n\n").append(PERIOD[i]).append(", ").append(LENGTH[j]).append("\n")
                .append(count(v,0)).append(" started, ").append(count(v,1)).append(" later, ")
                .append(count(v,2)).append(" skipped").append(total(v)<3?" (learning)":"");
        }
        return out+"\n\nReset learning erases counts. Disable learning also turns it off.";
    }
}
