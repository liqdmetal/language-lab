package lab.pocket;

import java.time.*;
import java.util.*;
import java.util.regex.*;

/** One wall-clock or input-change trigger per routine. Never computes a result. */
final class Schedule {
    static final String BRIEF="morning briefing";
    static final String DEFAULT="default", PREFIX="schedule/";
    static final long LIFE=12*60*60*1000L;
    private static final String DAYS="monday|tuesday|wednesday|thursday|friday|saturday|sunday";
    private static final Pattern SET=Pattern.compile("schedule ([a-z ]{1,32}?) (daily|on change|on (?:"+DAYS+"))(?: at (.+))?");
    private static final Pattern PERSONAL=Pattern.compile("remind me (daily|every day|every (?:"+DAYS+"))(?: at ([0-9:amp ]+?))? to ([a-z0-9 ]{1,48})");
    private static final Pattern CLOCK=Pattern.compile("([0-9]{1,2})(?::([0-5][0-9]))? ?(am|pm)?");
    final String name,source;
    final int day; // 0 daily, ISO 1..7, 8 on change
    final LocalTime time;
    long last,due;
    Schedule(String name,String source,int day,LocalTime time,long last,long due) {
        this.name=name;this.source=source;this.day=day;this.time=time;this.last=last;this.due=due;
    }
    static LocalTime clock(String raw) {
        Matcher m=CLOCK.matcher(raw);
        if(!m.matches())throw new IllegalArgumentException("Use 09:00 or 9 am.");
        int h=Integer.parseInt(m.group(1));
        if(m.group(3)!=null) {
            if(h<1 || h>12)throw new IllegalArgumentException("Use 1 to 12 with am or pm.");
            h=h%12+(m.group(3).equals("pm")?12:0);
        } else if(h>23 || m.group(2)==null)throw new IllegalArgumentException("Use 24-hour time or include am or pm.");
        return LocalTime.of(h,m.group(2)==null?0:Integer.parseInt(m.group(2)));
    }
    static Schedule parse(String q,Map<String,?> data,String preferred,long now) {
        Matcher personal=PERSONAL.matcher(q);
        if(personal.matches()) {
            String when=personal.group(1),task=personal.group(3);
            int day=when.equals("daily") || when.equals("every day")?0:
                DayOfWeek.valueOf(when.substring(6).toUpperCase(Locale.ROOT)).getValue();
            return new Schedule(task,"",day,clock(personal.group(2)==null?preferred:personal.group(2)),now,0);
        }
        Matcher m=SET.matcher(q);
        if(!m.matches())throw new IllegalArgumentException("Try schedule weekly daily at 9 am.");
        String name=m.group(1),when=m.group(2);
        String source=name.equals(BRIEF)?"@brief":Memory.parse("run routine "+name,data).name;
        int day=when.equals("daily")?0:when.equals("on change")?8:
            DayOfWeek.valueOf(when.substring(3).toUpperCase(Locale.ROOT)).getValue();
        if(day==8 && m.group(3)!=null)throw new IllegalArgumentException("Choose a time or on change.");
        LocalTime time=clock(m.group(3)==null?preferred:m.group(3));
        if(day==8 && name.equals(BRIEF))throw new IllegalArgumentException("Choose daily or a weekday for your briefing.");
        return new Schedule(name,source,day,time,now,0);
    }
    static String normalize(String q) {
        return q.replaceFirst("^(?:actually,? )?i prefer reminders at ","prefer reminders at ");
    }
    Schedule correct(String q,long now) {
        if(day==8 || !q.matches("no,? make that .+"))throw new IllegalArgumentException("Set a new schedule instead.");
        String replacement=q.replaceFirst("^no,? make that ","").replaceFirst(" instead$","");
        if(replacement.matches(DAYS))return new Schedule(name,source,
            DayOfWeek.valueOf(replacement.toUpperCase(Locale.ROOT)).getValue(),time,now,0);
        return new Schedule(name,source,day,clock(replacement),now,0);
    }
    boolean briefing() {return source.equals("@brief");}
    boolean personal() {return source.isEmpty();}
    String describe() {
        if(day==8)return name+" when "+source+" changes";
        return name+(day==0?" daily":" on "+DayOfWeek.of(day).name().toLowerCase(Locale.ROOT))+" at "+time;
    }
    String encode() {return source+"|"+day+"|"+time+"|"+last+"|"+due;}
    static Schedule load(String key,String encoded) {
        String[] fields=encoded.split("\\|");
        return new Schedule(key.substring(PREFIX.length()),fields[0],Integer.parseInt(fields[1]),
            LocalTime.parse(fields[2]),Long.parseLong(fields[3]),Long.parseLong(fields[4]));
    }
    boolean valid(Map<String,?> data) {
        if(personal() || briefing())return true;
        Object routine=data.get(name);
        return routine instanceof String && ((String)routine).startsWith("routine\n") && data.containsKey(source);
    }
    void changed(String key,long now) {
        if(source.equals(key))due=day==8?now:0;
    }
    long refresh(long now,ZoneId zone) {
        if(due>now || now-due>=LIFE)due=0;
        long next=Long.MAX_VALUE;
        if(last>now)last=now;
        if(day!=8) {
            LocalDate date=Instant.ofEpochMilli(now).atZone(zone).toLocalDate();
            for(int offset=-1;offset<=7;offset++) {
                LocalDate d=date.plusDays(offset);
                if(day!=0 && d.getDayOfWeek().getValue()!=day)continue;
                // Local time follows travel. Gaps shift forward, overlaps use the first offset.
                long slot=d.atTime(time).atZone(zone).toInstant().toEpochMilli();
                if(slot<=last)continue;
                if(slot>now) {next=slot;break;}
                last=slot;
                if(now-slot<LIFE)due=slot;
            }
        }
        return due==0?next:Math.min(next,due+LIFE);
    }
}
