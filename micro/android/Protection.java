package lab.pocket;

import java.time.*;
import java.util.*;

/** A fresh recommendation only. Never reserves time or changes a task, timer or event. */
final class Protection {
    static boolean handles(String q) {
        return q.matches("protect my schedule(?: (?:before|with) .+)?");
    }
    static Availability.Request request(String q,ZonedDateTime now) {
        String suffix=q.substring("protect my schedule".length());
        return new Availability.Request((suffix.startsWith(" before ")?"agenda":"calendar agenda")+suffix,now);
    }
    final String report,spoken;
    final int risk,planned,postponed;
    Protection(Availability free,ZoneId zone,List<Agenda.Item> items) {
        this(free,zone,items,true);
    }
    Protection(Availability free,ZoneId zone,List<Agenda.Item> items,boolean live) {
        int left=free.minutes,urgent=0;
        boolean blocked=false;
        List<String> current=new ArrayList<>(),review=new ArrayList<>();
        SortedMap<Instant,String> later=new TreeMap<>();
        NavigableMap<Instant,Instant> booked=new TreeMap<>();
        long spacing=free.pause*60L;
        for(Agenda.Item item:items) {
            boolean running=item.rank==-1;
            int rest=current.isEmpty()?0:free.pause;
            Instant finish=free.origin.plusSeconds((free.minutes-left+rest+item.minutes)*60L);
            if(!blocked && item.minutes>0 && rest+item.minutes<=left &&
                    (later.isEmpty() || !finish.plusSeconds(spacing).isAfter(later.firstKey()))) {
                left-=rest+item.minutes;
                booked.put(free.origin,finish);
                current.add(item.text);
                continue;
            }
            if(running)blocked=true;
            boolean important=item.rank<=4;
            if(important)urgent++;
            Instant slot=null;
            if(item.minutes>0 && !running) {
                for(Availability.Gap gap:free.later) {
                    Instant at=gap.start;
                    Instant boundary=gap.start.plusSeconds(gap.minutes*60L);
                    Map.Entry<Instant,Instant> previous=booked.lowerEntry(boundary);
                    if(previous!=null && previous.getValue().plusSeconds(spacing).isAfter(at))
                        at=previous.getValue().plusSeconds(spacing);
                    Instant end=at.plusSeconds(item.minutes*60L);
                    if(end.isAfter(boundary))continue;
                    Instant next=booked.ceilingKey(boundary);
                    if(next!=null && end.plusSeconds(spacing).isAfter(next))continue;
                    booked.put(at,end);slot=at;break;
                }
            }
            if(slot!=null) {
                later.put(slot,Availability.clock(slot,zone)+"  "+item.text);
            } else {
                String why=running?"Review the timer. Consider pausing.":item.minutes==0?"Estimate needed.":
                    blocked?"Review after the timer.":"No confirmed fit.";
                review.add(why+"\n"+item.text);
            }
        }
        risk=urgent;planned=current.size();postponed=later.size();
        String alert=blocked?"Running task at risk. ":free.minutes==0?"Hold off starting work. ":
            free.minutes<=5?"Wrap up soon. ":"";
        if(risk>0)alert+=risk+" priority "+(risk==1?"item needs":"items need")+" attention. ";
        spoken=alert+free.minutes+" min available. "+planned+" fit now. "+postponed+" suggested later.";
        report=alert+free.note+(items.isEmpty()?"\n\nNo open tasks or missions.":"")
            +section("Now",current)+section("Later today (proposed)",later.values())+section("Review",review)
            +(live?"\n\nLive while open. No changes made.":"");
    }
    private static String section(String title,Collection<String> lines) {
        return lines.isEmpty()?"":"\n\n"+title+"\n"+String.join("\n\n",lines);
    }
}
