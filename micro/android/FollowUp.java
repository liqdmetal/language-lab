package lab.pocket;

import java.time.LocalDate;
import java.util.*;
import java.util.regex.*;

/** One visible recommendation, never persisted or inferred from task titles. */
final class FollowUp {
    private static final String REF="(?:that|it|this)(?: task| one)?";
    private static final String QUICK="(?:(?:give|show|find) me )?something (?:quicker|shorter|faster)";
    private static final Pattern MOVE=Pattern.compile("(?:move|push|reschedule) "+REF+" to ([a-z]+|[0-9]{4}-[0-9]{2}-[0-9]{2})(?:,? (?:and|then) ("+QUICK+"))?");
    private static final Pattern CHANGE=Pattern.compile("(?:make|estimate) "+REF+" (.+)");
    private static final Pattern ACTION=Pattern.compile("(start|prioritize|unprioritize|complete|mark) "+REF+"( done)?");
    final int id;
    final String group;
    final long deadline;
    private final String record;
    private final long shown;
    private final LocalDate day;

    FollowUp(Staff.Task task,LocalDate day,long shown,long deadline) {
        this(task,day,shown,deadline,"");
    }
    FollowUp(Staff.Task task,LocalDate day,long shown,long deadline,String group) {
        this.group=group;
        id=task.id;record=task.encode();this.day=day;this.shown=shown;this.deadline=deadline;
    }
    static final class Request {
        final String command;
        final boolean quicker;
        Request(String command,boolean quicker) {this.command=command;this.quicker=quicker;}
    }
    static Request parse(String query) {
        if(query.length()>256)return null;
        String q=query.replaceFirst("^actually,? ","").replaceFirst("[!.?]$","");
        if(q.matches(QUICK))return new Request("",true);
        Matcher m=MOVE.matcher(q);
        if(m.matches())return new Request("move task @ to "+m.group(1),m.group(2)!=null);
        m=CHANGE.matcher(q);
        if(m.matches())return new Request("estimate task @ "+m.group(1),false);
        m=ACTION.matcher(q);
        if(m.matches() && m.group(1).equals("mark")== (m.group(2)!=null))
            return new Request((m.group(2)==null?m.group(1):"done")+" task @",false);
        return null;
    }
    static String resolve(Request r,FollowUp last,Staff view,long now) {
        if(last==null)throw new IllegalArgumentException("Which task? Ask what's next or use a task number.");
        if(now<last.shown || now-last.shown>=120000 || !view.today.equals(last.day)
                || view.open.stream().noneMatch(t->t.id==last.id && last.record.equals(t.encode())))
            throw new IllegalArgumentException("That suggestion changed or expired. Ask what's next.");
        return r.command.replace("@",Integer.toString(last.id));
    }
    Staff.Task quicker(Pace p) {
        Staff.Task source=p.task(Integer.toString(id));
        int limit=p.remainingWork(source);
        if(limit<=0)throw new IllegalArgumentException("I need a current estimate for #"+id+" to compare.");
        int available=deadline==0?Integer.MAX_VALUE:Pace.remaining(deadline,p.now);
        if(available==0)throw new IllegalArgumentException("Time window ended. Give me a new time budget.");
        for(Staff.Task candidate:p.list.open) {
            if(!group.isEmpty() && !candidate.group.equals(group))continue;
            int left=p.remainingWork(candidate);
            if(candidate.id!=id && left>0 && left<limit && left<=available)return candidate;
        }
        throw new IllegalArgumentException("No shorter estimated task fits. Try adding an estimate.");
    }
}
