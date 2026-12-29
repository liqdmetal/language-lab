package lab.pocket;

import java.time.*;
import java.util.*;

/** One explicit, read-only view. Only the end of the requested window survives refresh. */
final class Agenda {
    static boolean handles(String q) {
        return q.matches("agenda|my agenda|daily agenda|plan my day|refresh agenda|replan my day|(?:agenda|plan my day) (?:for|until) .+");
    }
    static final class Window {
        final LocalDate day;
        final long end;
        Window(String q,ZonedDateTime now,long elapsed) {
            day=now.toLocalDate();
            String suffix=q.replaceFirst("^(?:agenda|plan my day) ","");
            if(suffix.startsWith("until ")) {
                int minutes=TimePlan.budget("plan "+suffix,now);
                end=elapsed+minutes*60000L+(60000-now.getSecond()*1000L-now.getNano()/1000000L)%60000;
            } else if(suffix.startsWith("for "))end=elapsed+TimePlan.minutes(suffix.substring(4))*60000L;
            else end=0;
        }
        int left(LocalDate date,long now) {
            if(!date.equals(day) || end!=0 && Pace.remaining(end,now)==0)
                throw new IllegalArgumentException("Agenda window ended. Try agenda for 30 minutes.");
            return end==0?0:Pace.remaining(end,now);
        }
    }
    // Running, urgent overdue, overdue, urgent today, today, urgent, tomorrow, stalled, later.
    private static int priority(LocalDate due,LocalDate today,boolean urgent,boolean stalled) {
        if(due!=null && due.isBefore(today))return urgent?0:1;
        if(today.equals(due))return urgent?2:3;
        if(urgent)return 4;
        if(today.plusDays(1).equals(due))return 5;
        return stalled?6:7;
    }
    static final class Item {
        final int rank,minutes,preference;
        final LocalDate due;
        final String text;
        Item(int rank,LocalDate due,int minutes,int preference,String text) {
            this.rank=rank;this.due=due;this.minutes=minutes;this.preference=preference;this.text=text;
        }
    }
    final String report,spoken;
    final int used,count;
    // The caller supplies a fresh transient task view, as for TimePlan.
    static List<Item> ranked(Pace pace,MissionBoard board,Habits habits) {
        return ranked(pace,board,habits,false);
    }
    static List<Item> ranked(Pace pace,MissionBoard board,Habits habits,boolean focus) {
        LocalDate today=pace.list.today;
        List<Item> items=new ArrayList<>();
        pace.adapt();
        for(Staff.Task t:pace.list.open) {
            boolean running=t==pace.active && pace.running && !pace.expired;
            int priority=running?-1:priority(t.due,today,t.urgent,false);
            int preference=priority==7?habits.score(t.minutes):0;
            items.add(new Item(priority,t.due,t.minutes,preference,
                (running?"In progress ":t==pace.active && !pace.expired?"Paused ":"Task ")+t.display(today)));
        }
        for(Mission m:board.activeMissions()) {
            int priority=priority(m.due,today,false,board.stalled(m));
            items.add(new Item(priority,m.due,m.minutes,0,"Mission "+m.summary()+"\n"+board.reason(m)));
        }
        items.sort(Comparator.comparingInt((Item i)->i.rank)
            .thenComparing(i->i.due,Comparator.nullsLast(Comparator.naturalOrder()))
            .thenComparingInt(i->focus && i.rank==7 && i.minutes>=30?0:1)
            .thenComparingInt(i->-i.preference));
        return items;
    }
    Agenda(Pace pace,MissionBoard board,Habits habits,int budget) {
        this(ranked(pace,board,habits),budget,0);
    }
    Agenda(List<Item> items,int budget,int pause) {
        List<String> selected=new ArrayList<>(),outside=new ArrayList<>();
        int total=0;
        boolean blocked=false;
        for(Item i:items) {
            int rest=selected.isEmpty() || budget==0?0:pause;
            if(budget!=0 && (blocked || i.minutes==0 || total+rest+i.minutes>budget)) {
                String why=i.minutes==0?"Estimate needed":blocked?"Waiting on running task":"Does not fit";
                outside.add(why+"\n"+i.text);
                if(i.rank==-1)blocked=true;
                continue;
            }
            selected.add((selected.size()+1)+". "+i.text+(i.minutes==0?"\nEstimate needed":""));
            total+=rest+i.minutes;
        }
        used=total;count=selected.size();
        String summary=items.isEmpty()?"No open tasks or missions.":budget==0?
            count+" open, "+used+" min estimated.":blocked?"Check the running task before planning more work.":
            used+" of "+budget+" min planned, "+(budget-used)+" min free.";
        spoken=summary+(outside.isEmpty()?"":" "+outside.size()+" outside this plan.");
        report=summary+(selected.isEmpty()?"":"\n\n"+String.join("\n\n",selected))
            +(outside.isEmpty()?"":"\n\nOutside this plan\n"+String.join("\n\n",outside))
            +(budget==0?"\n\nTry agenda for 30 minutes.":"");
    }
}
