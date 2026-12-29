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
    final int pause;
    final Instant origin;
    Availability(ZonedDateTime now,Request request,List<Block> events) {
        this(now,request,events,WorkStyle.DEFAULT);
    }
    Availability(ZonedDateTime now,Request request,List<Block> events,WorkStyle style) {
        this(now,request,events,style,0);
    }
    Availability(ZonedDateTime now,WorkStyle style,int budget) {
        this(now,null,Collections.emptyList(),style,budget);
    }
    private Availability(ZonedDateTime now,Request request,List<Block> events,WorkStyle style,int budget) {
        pause=style.pause;origin=now.toInstant();
        ZoneId zone=now.getZone();
        Instant start=now.toInstant(),midnight=now.toLocalDate().plusDays(1).atStartOfDay(zone).toInstant();
        Instant end=midnight;
        int buffer=request==null?0:request.buffer;
        boolean conflict=false;
        List<Block> blocks=new ArrayList<>();
        if(request!=null && request.cutoff!=null) {
            if(!request.cutoff.getZone().equals(zone) || !request.cutoff.toLocalDate().equals(now.toLocalDate())
                || !request.cutoff.isAfter(now))throw new IllegalArgumentException("Choose a later appointment today.");
            end=request.cutoff.toInstant().minusSeconds(buffer*60L);
        } else if(request!=null) {
            for(Block b:events) {
                if(!b.end.isAfter(start) || b.start.equals(b.end))continue;
                Instant from=b.allDay?b.start:b.start.minusSeconds(buffer*60L);
                if(from.isBefore(end))blocks.add(new Block(from,b.end,b.allDay));
            }
            blocks.sort(Comparator.comparing(b->b.start));
            Instant previousEnd=null;
            for(Block b:blocks) {
                if(previousEnd!=null && b.start.isBefore(previousEnd))conflict=true;
                if(previousEnd==null || previousEnd.isBefore(b.end))previousEnd=b.end;
            }
        }
        if(budget>0 && start.plusSeconds(60L*budget).isBefore(end))end=start.plusSeconds(60L*budget);
        if(style.bounded()) {
            style.exclude(now,blocks);
            blocks.sort(Comparator.comparing(b->b.start));
        }
        Instant cursor=start,limit=start;
        for(Block b:blocks) {
            if(!b.start.isBefore(end))break;
            if(!b.end.isAfter(cursor) || b.start.equals(b.end))continue;
            if(!cursor.isAfter(start))limit=b.start;
            else if(!b.start.isBefore(cursor.plusSeconds(60)))later.add(new Gap(cursor,b.start));
            cursor=b.end;
        }
        if(cursor.equals(start))limit=end;
        else if(!end.isBefore(cursor.plusSeconds(60)))later.add(new Gap(cursor,end));
        minutes=(int)Math.max(0,Math.min(TimePlan.MAX,Duration.between(start,limit).toMinutes()));
        String text;
        if(minutes==0 && !later.isEmpty()) {
            Gap next=later.get(0);
            text="Next gap at "+clock(next.start,zone)+" for "+next.minutes+" min. Refresh then.";
        } else if(minutes==0)text=end.equals(midnight)?"No full minute free today.":"No full minute left before the cutoff.";
        else text=limit.equals(midnight)?"Planning to midnight.":"Work until "+clock(limit,zone)+".";
        if(minutes>0)text+=" "+minutes+" min available.";
        if(buffer>0)text+=" Travel buffer: "+buffer+" min.";
        if(conflict)text+=" Busy or travel blocks overlap.";
        if(style.bounded())text+=" Work preferences applied.";
        if(!style.hint(now.toLocalTime()).isEmpty())text+=" "+style.hint(now.toLocalTime());
        note=text;
    }
}
