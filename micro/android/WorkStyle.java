package lab.pocket;

import java.time.*;
import java.util.*;
import java.util.regex.*;

/** Explicit daily preferences in local wall time. Never inferred from the calendar. */
final class WorkStyle {
    static final String HELP="Set working hours 9 am to 5 pm\nSet family time 4 pm to 6 pm\n"
        +"Set focus time 9 am to 11 am\nSet peak energy 1 pm to 3 pm\nSet minimum break 5 minutes\n"
        +"My work preferences\nClear family time\nReset work preferences";
    private static final String WORK="working hours",FAMILY="family time",FOCUS="focus time",ENERGY="peak energy",BREAK="minimum break";
    private static final Pattern EDIT=Pattern.compile("(set|clear) (working hours|family time|focus time|peak energy|minimum break)(?: (.+))?");
    static final WorkStyle DEFAULT=new WorkStyle(Collections.emptyMap());
    static boolean handles(String q) {
        return q.matches("my work preferences|work preferences|work preferences help|reset work preferences") || EDIT.matcher(q).matches();
    }
    static final class Range {
        final LocalTime start,end;
        Range(String text) {
            String[] parts=text.split(" to ",-1);
            if(parts.length!=2)throw new IllegalArgumentException("Try 9 am to 5 pm.");
            start=Schedule.clock(parts[0]);end=Schedule.clock(parts[1]);
            if(!end.isAfter(start))throw new IllegalArgumentException("Choose an end later the same day.");
        }
        public String toString() {return start+" to "+end;}
        boolean contains(LocalTime t) {return !t.isBefore(start) && t.isBefore(end);}
    }
    final Range work,family,focus,energy;
    final int pause;
    private static Range range(Map<String,?> data,String key) {
        return data.containsKey(key)?new Range(String.valueOf(data.get(key))):null;
    }
    WorkStyle(Map<String,?> data) {
        work=range(data,WORK);family=range(data,FAMILY);
        focus=range(data,FOCUS);energy=range(data,ENERGY);
        pause=data.containsKey(BREAK)?TimePlan.minutes(String.valueOf(data.get(BREAK))):0;
    }
    boolean bounded() {return work!=null || family!=null;}
    boolean allowsSuggestions(LocalTime t) {
        return (work==null || work.contains(t)) && (family==null || !family.contains(t));
    }
    boolean active(LocalTime t) {return focus!=null && focus.contains(t) || energy!=null && energy.contains(t);}
    String hint(LocalTime t) {
        String mode=active(t)?"Focus or peak energy now. Prefer 30+ min for flexible work.":"";
        if(pause>0)mode+=(mode.isEmpty()?"":" ")+pause+" min between planned items.";
        return mode;
    }
    String summary() {
        return "Daily local time\nWorking hours: "+(work==null?"unrestricted":work)
            +"\nFamily time: "+(family==null?"off":family)+"\nFocus time: "+(focus==null?"off":focus)
            +"\nPeak energy: "+(energy==null?"off":energy)+"\nMinimum break: "+pause+" min";
    }
    static final class Edit {
        final Map<String,String> values=new HashMap<>();
        final String preview;
        private final Map<String,?> before;
        private final long opened;
        private boolean used;
        Edit(String q,Map<String,?> data,long now) {
            before=new HashMap<>(data);opened=now;
            if(!q.equals("reset work preferences")) {
                Matcher m=EDIT.matcher(q);
                if(!m.matches() || m.group(1).equals("set")!=(m.group(3)!=null))
                    throw new IllegalArgumentException(HELP);
                for(String key:data.keySet())values.put(key,String.valueOf(data.get(key)));
                String key=m.group(2),value=m.group(3);
                if(value==null)values.remove(key);
                else values.put(key,key.equals(BREAK)?TimePlan.minutes(value)+" minutes":new Range(value).toString());
            }
            preview=new WorkStyle(values).summary()+"\n\nApplies to agendas and schedule protection. Home suggestions pause outside work and during family time. No calendar edits.";
        }
        boolean valid(Map<String,?> data,long now) {
            if(used || now<opened || now-opened>=120000 || !before.equals(data))return false;
            used=true;return true;
        }
    }
    // Refuse ambiguous or missing endpoints instead of borrowing protected time on clock changes.
    private static Instant at(ZonedDateTime now,LocalTime t) {
        LocalDateTime local=now.toLocalDate().atTime(t);
        List<ZoneOffset> offsets=now.getZone().getRules().getValidOffsets(local);
        if(offsets.size()!=1)throw new IllegalArgumentException("Work preference falls on a clock change. Review work preferences.");
        return local.toInstant(offsets.get(0));
    }
    void exclude(ZonedDateTime now,List<Availability.Block> blocks) {
        if(work!=null) {
            blocks.add(new Availability.Block(now.toLocalDate().atStartOfDay(now.getZone()).toInstant(),at(now,work.start),true));
            blocks.add(new Availability.Block(at(now,work.end),now.toLocalDate().plusDays(1).atStartOfDay(now.getZone()).toInstant(),true));
        }
        if(family!=null)blocks.add(new Availability.Block(at(now,family.start),at(now,family.end),true));
    }
}
