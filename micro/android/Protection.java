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
        int left=free.minutes,urgent=0;
        boolean blocked=false;
        List<String> current=new ArrayList<>(),review=new ArrayList<>();
        SortedMap<Instant,String> later=new TreeMap<>();
        int[] used=new int[free.later.size()];
        for(Agenda.Item item:items) {
            boolean running=item.rank==-1;
            if(!blocked && item.minutes>0 && item.minutes<=left) {
                left-=item.minutes;
                current.add(item.text);
                continue;
            }
            if(running)blocked=true;
            boolean important=item.rank<=4;
            if(important)urgent++;
            int slot=-1;
            if(item.minutes>0 && !running) {
                for(int n=0;n<used.length;n++) {
                    if(free.later.get(n).minutes-used[n]>=item.minutes) {slot=n;break;}
                }
            }
            if(slot>=0) {
                Instant at=free.later.get(slot).start.plusSeconds(used[slot]*60L);
                used[slot]+=item.minutes;
                later.put(at,Availability.clock(at,zone)+"  "+item.text);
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
            +"\n\nLive while open. No changes made.";
    }
    private static String section(String title,Collection<String> lines) {
        return lines.isEmpty()?"":"\n\n"+title+"\n"+String.join("\n\n",lines);
    }
}
