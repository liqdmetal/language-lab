package lab.pocket;

import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.regex.*;

/** A snapshot of today's time constraints. No event identifiers, names or locations. */
final class Availability {
    static final String HELP="Protect my schedule\nProtect my schedule before 5 pm\nCalendar agenda\nWhat should I get done before my next appointment?\n"
        +"Calendar agenda with 15 minutes travel\nAgenda before 3 pm with 10 minutes travel\n\n"
        +"Travel time is your estimate before each timed event. No route lookup. "
        +"Only calendar requests read visible calendars. Revoke Calendar in Android app permissions.";
    private static final Pattern ASK=Pattern.compile("(calendar agenda|(?:what (?:can|should) i (?:get done|do) |plan |agenda )?before my next appointment|agenda before (.+?))(?: with (.+) (?:travel|buffer))?");
    static boolean handles(String q) {return q.equals("calendar help") || ASK.matcher(q).matches();}
    static final class Request {
        final int buffer;
        final ZonedDateTime cutoff;
        Request(String q,ZonedDateTime now) {
            Matcher m=ASK.matcher(q);
            if(!m.matches())throw new IllegalArgumentException(HELP);
            buffer=m.group(3)==null?0:TimePlan.minutes(m.group(3));
            if(m.group(2)==null)cutoff=null;
            else {
                String clock=m.group(2);
                TimePlan.budget("plan until "+clock,now);
                cutoff=now.toLocalDate().atTime(Schedule.clock(clock)).atZone(now.getZone());
            }
        }
    }
    static final class Block {
        final Instant start,end;
        final boolean allDay;
        Block(Instant start,Instant end,boolean allDay) {
            if(end.isBefore(start))throw new IllegalArgumentException("Invalid event interval.");
            this.start=start;this.end=end;this.allDay=allDay;
        }
    }
    static String clock(Instant at,ZoneId zone) {
        return DateTimeFormatter.ofPattern("HH:mm z",Locale.US).format(at.atZone(zone));
    }
    static final class Gap {
        final Instant start;
        final int minutes;
        Gap(Instant start,Instant end) {
            this.start=start;minutes=(int)Duration.between(start,end).toMinutes();
        }
    }
    final List<Gap> later=new ArrayList<>();
    final int minutes;
    final String note;
    Availability(ZonedDateTime now,Request request,List<Block> events) {
        ZoneId zone=now.getZone();
        Instant start=now.toInstant(),midnight=now.toLocalDate().plusDays(1).atStartOfDay(zone).toInstant();
        Instant limit=midnight,busyUntil=start;
        boolean conflict=false;
        List<Block> blocks=new ArrayList<>();
        if(request.cutoff!=null) {
            if(!request.cutoff.getZone().equals(zone) || !request.cutoff.toLocalDate().equals(now.toLocalDate())
                || !request.cutoff.isAfter(now))throw new IllegalArgumentException("Choose a later appointment today.");
            limit=request.cutoff.toInstant().minusSeconds(request.buffer*60L);
        } else {
            for(Block b:events) {
                if(!b.end.isAfter(start) || b.start.equals(b.end))continue;
                Instant from=b.allDay?b.start:b.start.minusSeconds(request.buffer*60L);
                if(from.isBefore(midnight))blocks.add(new Block(from,b.end,b.allDay));
            }
            blocks.sort(Comparator.comparing(b->b.start));
            Instant previousEnd=null,cursor=start;
            for(Block b:blocks) {
                if(cursor.isAfter(start) && !b.start.isBefore(cursor.plusSeconds(60)))
                    later.add(new Gap(cursor,b.start));
                if(b.end.isAfter(cursor))cursor=b.end;
                if(previousEnd!=null && b.start.isBefore(previousEnd))conflict=true;
                if(previousEnd==null || previousEnd.isBefore(b.end))previousEnd=b.end;
                if(b.start.isBefore(busyUntil.plusSeconds(60))) {
                    if(b.end.isAfter(busyUntil))busyUntil=b.end;
                } else if(b.start.isBefore(limit))limit=b.start;
            }
            if(cursor.isAfter(start) && !midnight.isBefore(cursor.plusSeconds(60)))
                later.add(new Gap(cursor,midnight));
        }
        long available=Duration.between(busyUntil,limit).toMinutes();
        boolean busy=busyUntil.isAfter(start);
        minutes=busy?0:(int)Math.max(0,Math.min(TimePlan.MAX,available));
        String text=busy?(available<1?"No full minute free today.":"Busy or in travel time. Next gap at "
            +clock(busyUntil,zone)+" for "+available+" min. Refresh then."):
            minutes==0?"No full minute left before the cutoff.":
            limit.equals(midnight)?"No more busy time found today. Planning to midnight.":
            "Work until "+clock(limit,zone)+".";
        if(minutes>0)text+=" "+minutes+" min available.";
        if(request.buffer>0)text+=" Travel buffer: "+request.buffer+" min.";
        if(conflict)text+=" Busy or travel blocks overlap.";
        note=text;
    }
}
