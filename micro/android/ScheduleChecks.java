package lab.pocket;

import java.time.*;
import java.util.*;

public final class ScheduleChecks {
    static void check(boolean ok) {if(!ok)throw new AssertionError();}
    static long ms(String iso) {return Instant.parse(iso).toEpochMilli();}
    public static void main(String[] args) {
        Map<String,String> p=new HashMap<>();
        p.put("groceries","numbers\n12 8");
        p.put("weekly","routine\nsum using groceries then save result");
        ZoneId utc=ZoneOffset.UTC;
        long start=ms("2026-12-27T18:00:00Z"), monday=ms("2026-12-28T09:00:00Z");
        Schedule s=Schedule.parse("schedule weekly on monday at 9 am",p,"08:00",start);
        check(s.refresh(start,utc)==monday && s.due==0);
        s.refresh(monday,utc);check(s.due==monday);
        s=Schedule.load("schedule/weekly",s.encode());
        s.due=0;
        check(s.refresh(monday+1,utc)==monday+7*86400000L && s.due==0);
        Schedule replacement=s.correct("no, make that friday instead",monday);
        check(replacement.day==5 && replacement.name.equals("weekly") && replacement.time.equals(s.time));
        check(replacement.correct("no make that 8:30",monday).time.equals(LocalTime.of(8,30)));
        check(Schedule.normalize("actually, i prefer reminders at 9:30am").equals("prefer reminders at 9:30am"));
        Schedule daily=Schedule.parse("remind me every day at 7 am to stretch",p,"09:00",start);
        check(daily.personal() && daily.refresh(start,utc)==monday-7200000L);
        daily.refresh(monday+Schedule.LIFE,utc);check(daily.due==0);
        Schedule change=Schedule.parse("schedule weekly on change",p,"09:00",start);
        check(change.refresh(start,utc)==Long.MAX_VALUE && change.due==0);
        change.changed("other",start);check(change.due==0);
        change.changed("groceries",start);check(change.due==start);
        check(change.refresh(start,utc)==start+Schedule.LIFE);
        change.refresh(start+Schedule.LIFE,utc);check(change.due==0);
        check(Schedule.parse("schedule weekly daily",p,"08:00",start).time.equals(LocalTime.of(8,0)));
        check(Schedule.clock("12 am").equals(LocalTime.MIDNIGHT) && Schedule.clock("12pm").equals(LocalTime.NOON));
        ZoneId ny=ZoneId.of("America/New_York");
        long spring=ms("2027-03-14T05:00:00Z"),fall=ms("2027-11-07T04:00:00Z");
        Schedule gap=Schedule.parse("schedule weekly daily at 02:30",p,"09:00",spring);
        check(gap.refresh(spring,ny)==ms("2027-03-14T07:30:00Z"));
        Schedule repeated=Schedule.parse("schedule weekly daily at 01:30",p,"09:00",fall);
        check(repeated.refresh(fall,ny)==ms("2027-11-07T05:30:00Z"));
        repeated.refresh(fall+5400000L,ny);repeated.due=0;
        repeated.refresh(fall+9000000L,ny);check(repeated.due==0);
        for(String bad:new String[]{"schedule weekly daily at 25:00","schedule weekly on change at 8 pm",
                "schedule missing on monday","schedule weekly daily at 9 am then run","schedule groceries daily"}) {
            try {Schedule.parse(bad,p,"09:00",start);throw new AssertionError(bad);} catch(IllegalArgumentException ok) {}
        }
        p.remove("groceries");check(!change.valid(p) && daily.valid(p));
        Owner fix=Owner.correct("morning check","i meant average",Collections.emptyMap());
        check(fix.kind==Owner.Kind.TEACH && fix.title.equals("Average"));
        try {Owner.correct("send my report","i meant average",p);throw new AssertionError();}catch(IllegalArgumentException ok) {}
        System.out.println("PASS daily, weekly, changes, expiry, DST, preference and correction checks");
    }
}
