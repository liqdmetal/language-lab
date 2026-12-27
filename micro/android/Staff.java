package lab.pocket;

import java.time.*;
import java.time.temporal.*;
import java.util.*;
import java.util.regex.*;

/** Local tasks only. Titles are display data, never action proposals. */
final class Staff {
    static final String HELP="Work preferences help\nCalendar help\nPlan my day\nAgenda for 30 minutes\nRefresh agenda\nadd task call supplier due today takes 10 minutes\nestimate task 1 15 minutes\nI have twenty minutes\nplan until 3 pm\nadd urgent task check invoice due Friday\n"
        +"move that to tomorrow and give me something quicker\nstart it\nfocus help\nbrief me\nwhat's next\ntasks\ncompleted tasks\n"
        +"done 1\nreopen 1\nmove task 1 to tomorrow\nprioritize 1\nunprioritize 1\ndelete task 1\n"
        +"schedule morning briefing daily at 8 am";
    private static final Pattern ADD=Pattern.compile("(?i)^(?:add )?(urgent )?task (.+)$");
    private static final Pattern ESTIMATE=Pattern.compile("estimate (?:task )?#?([1-9][0-9]{0,8}|[a-z]+) (?:at |to )?(.+)");
    private static final Pattern EFFORT=Pattern.compile("(?i) takes (.+?)(?= due |$)");
    private static final Pattern EDIT=Pattern.compile("(done|complete|reopen|delete task|prioritize|unprioritize|move task) (?:task )?#?([1-9][0-9]{0,8}|[a-z]+)(?: to (.+))?");
    static boolean handles(String q) {
        return Pace.handles(q) || TimePlan.handles(q) || q.matches("(?:brief me|morning briefing|briefing|what's next|what is next|what should i do next|tasks|completed tasks|task help)")
            || q.matches("(?:estimate|add task|add urgent task|urgent task|task|done|complete|reopen|delete task|prioritize|unprioritize|move task)(?: .*)?");
    }
    static LocalDate date(String s,LocalDate today) {
        if("today".equals(s))return today;
        if("tomorrow".equals(s))return today.plusDays(1);
        for(DayOfWeek d:DayOfWeek.values())if(d.name().equalsIgnoreCase(s))return today.with(TemporalAdjusters.nextOrSame(d));
        if(s.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}") && !s.startsWith("0000")) {
            try {return LocalDate.parse(s);}catch(DateTimeException ignored) {}
        }
        throw new IllegalArgumentException("Use today, tomorrow, a weekday or YYYY-MM-DD.");
    }
    private static LocalDate day(String value) {return value.isEmpty()?null:LocalDate.parse(value);}
    static final class Task {
        final int id;
        final String title;
        final LocalDate created;
        LocalDate due,done;
        boolean urgent;
        String group="";
        String bucket() {return group.isEmpty()?"title/"+Engine.key(title):"group/"+group;}
        int minutes,original;
        boolean overrun;
        Task(int id,String title,LocalDate created,LocalDate due,boolean urgent) {
            this.id=id;this.title=title;this.created=created;this.due=due;this.urgent=urgent;
        }
        String encode() {
            return "v3|"+group+"|"+minutes+"|"+created+"|"+(due==null?"":due)+"|"+(done==null?"":done)+"|"+urgent+"|"+title;
        }
        static Task read(int id,String text) {
            int minutes=0;
            String group="";
            if(text.startsWith("v3|")) {
                String[] fields=text.split("\\|",3);
                group=fields[1];text="v2|"+fields[2];
            }
            if(text.startsWith("v2|")) {
                String[] parts=text.split("\\|",3);
                minutes=Integer.parseInt(parts[1]);
                if(minutes<0 || minutes>TimePlan.MAX)throw new IllegalArgumentException("Invalid saved estimate.");
                text=parts[2];
            }
            String[] f=text.split("\\|",5);
            Task task=new Task(id,f[4],LocalDate.parse(f[0]),day(f[1]),Boolean.parseBoolean(f[3]));
            task.group=group;task.minutes=minutes;task.done=day(f[2]);return task;
        }
        int rank(LocalDate today) {
            if(due!=null && due.isBefore(today))return 0;
            if(today.equals(due))return 1;
            if(urgent)return 2;
            if(today.plusDays(1).equals(due))return 3;
            return 4;
        }
        String reason(LocalDate today) {
            String when=due==null?"no deadline":due.isBefore(today)?"overdue since "+due:
                today.equals(due)?"due today":today.plusDays(1).equals(due)?"due tomorrow":"due "+due;
            return (urgent?"urgent, ":"")+when+(overrun?", estimate used up":minutes==0?"":", "+minutes+" min")
                +(original>0 && original!=minutes?" (original "+original+" min)":"");
        }
        String display(LocalDate today) {
            return "#"+id+"  "+title+(group.isEmpty()?"":" ["+group+"]")+"\n"+(done==null?reason(today):"completed "+done);
        }
    }
    final LocalDate today;
    final List<Task> open=new ArrayList<>(),finished=new ArrayList<>();
    private final Map<String,?> snapshot;
    private final long opened;
    private boolean used;
    String key,value,preview;
    int next;
    Staff(Map<String,?> prefs,LocalDate today,long elapsed) {
        this.today=today;opened=elapsed;snapshot=new HashMap<>(prefs);
        next=prefs.containsKey("next")?(Integer)prefs.get("next"):1;
        for(String key:prefs.keySet())if(key.startsWith("t/")) {
            Task t=Task.read(Integer.parseInt(key.substring(2)),(String)prefs.get(key));
            (t.done==null?open:finished).add(t);
        }
        open.sort(Comparator.comparingInt((Task t)->t.rank(today)).thenComparing(t->!t.urgent)
            .thenComparing(t->t.due==null?LocalDate.MAX:t.due).thenComparingInt(t->t.id));
        finished.sort(Comparator.comparing((Task t)->t.done).reversed().thenComparingInt(t->t.id));
    }
    Task original(int id) {return Task.read(id,(String)snapshot.get("t/"+id));}
    String list(boolean completed) {
        List<String> rows=new ArrayList<>();
        for(Task t:completed?finished:open)rows.add(t.display(today));
        if(rows.isEmpty())return completed?"No completed tasks.":"No open tasks. Try add task call supplier due today.";
        return String.join("\n\n",rows);
    }
    String brief(List<String> prompts,boolean onlyNext) {
        int late=0,due=0,carried=0,closed=0;
        for(Task t:open) {
            if(t.rank(today)==0)late++;
            if(t.rank(today)==1)due++;
            if(t.created.isBefore(today))carried++;
        }
        for(Task t:finished)if(today.equals(t.done))closed++;
        StringBuilder b=new StringBuilder();
        if(!onlyNext)b.append(today).append("\n").append(open.size()).append(" open, ").append(late)
            .append(" overdue, ").append(due).append(" due today\n").append(carried)
            .append(" carried over, ").append(closed).append(" completed today\n\n");
        if(open.isEmpty())b.append("No open tasks. Try add task call supplier due today.");
        else {
            b.append("Start with ").append(open.get(0).display(today));
            if(!onlyNext)for(int i=1;i<Math.min(3,open.size());i++)b.append("\n\n").append(open.get(i).display(today));
            if(!onlyNext && open.size()>3)b.append("\n\n").append(open.size()-3).append(" more. Type tasks.");
        }
        if(!prompts.isEmpty() && (!onlyNext || open.isEmpty())) {
            b.append("\n\nAlso waiting for review");
            for(int i=0;i<Math.min(3,prompts.size());i++)b.append("\n").append(prompts.get(i));
            if(prompts.size()>3)b.append("\nType due for the rest.");
        }
        return b.toString();
    }
    void draft(String input) {
        if(key!=null)throw new IllegalStateException();
        String raw=input.trim().replaceAll("\\s+"," ").replaceFirst("[?.]$","");
        String q=Engine.key(raw);
        Matcher add=ADD.matcher(raw), edit=EDIT.matcher(q);
        if(add.matches()) {
            if(open.size()+finished.size()>=100)throw new IllegalArgumentException("Delete a task first. Limit 100.");
            String title=add.group(2);
            int minutes=0;
            String group="";
            Matcher tag=Pattern.compile("(?i) in group ([a-z][a-z ]{0,31})$").matcher(title);
            if(tag.find()) {
                group=Engine.key(tag.group(1));title=title.substring(0,tag.start());
                if(group.matches(".*\\b(due|takes)\\b.*"))throw new IllegalArgumentException("Put in group and the group name last.");
            }
            Matcher effort=EFFORT.matcher(title);
            if(effort.find()) {
                minutes=TimePlan.minutes(effort.group(1));
                title=title.substring(0,effort.start())+title.substring(effort.end());
                if(EFFORT.matcher(title).find())throw new IllegalArgumentException("Use one estimate per task.");
            }
            LocalDate due=null;
            int cut=-1;
            Matcher delimiter=Pattern.compile("(?i) due ").matcher(title);
            while(delimiter.find())cut=delimiter.start();
            if(cut>=0) {
                due=date(Engine.key(title.substring(cut+5)),today);
                title=title.substring(0,cut);
            }
            if(!title.equals(title.trim()) || title.isEmpty() || title.length()>120 || title.matches(".*[\\p{Cc}\\p{Cf}].*"))
                throw new IllegalArgumentException("Use a short, plain task title.");
            for(Task existing:open)if(existing.title.equalsIgnoreCase(title) && Objects.equals(existing.due,due))
                throw new IllegalArgumentException("Already open as task "+existing.id+".");
            Task t=new Task(next++,title,today,due,add.group(1)!=null);
            t.group=group;t.minutes=minutes;
            key="t/"+t.id;value=t.encode();preview="Add this task?\n"+t.display(today);
            return;
        }
        Matcher estimate=ESTIMATE.matcher(q);
        if(estimate.matches()) {
            String id=Shell.numbers(estimate.group(1));
            String k="t/"+id;
            if(id==null || !snapshot.containsKey(k))throw new IllegalArgumentException("Unknown task. Type tasks.");
            Task t=Task.read(Integer.parseInt(id),(String)snapshot.get(k));
            if(t.done!=null)throw new IllegalArgumentException("Reopen the task first.");
            String before=t.display(today);
            t.minutes=TimePlan.minutes(estimate.group(2));
            key=k;value=t.encode();preview="Change estimate?\n"+before+"\n\nNew estimate: "+t.minutes+" min";
            return;
        }
        if(!edit.matches() || edit.group(1).equals("move task")!=(edit.group(3)!=null))
            throw new IllegalArgumentException("Try task help. Use the number next to a task.");
        String id=Shell.numbers(edit.group(2));
        String k="t/"+id;
        if(id==null || !snapshot.containsKey(k))throw new IllegalArgumentException("Unknown task. Type tasks or completed tasks.");
        Task t=Task.read(Integer.parseInt(id),(String)snapshot.get(k));
        String op=edit.group(1);
        String before=t.display(today);
        if(op.equals("delete task")) {
            key=k;preview="Permanently delete this task?\n"+before;return;
        }
        if((t.done!=null)!=op.equals("reopen"))throw new IllegalArgumentException("Check the task status first.");
        switch(op) {
            case "done":case "complete":t.done=today;break;
            case "reopen":t.done=null;break;
            case "move task":t.due=date(edit.group(3),today);break;
            case "prioritize":t.urgent=true;break;
            case "unprioritize":t.urgent=false;break;
            default:throw new IllegalArgumentException("Unknown task action.");
        }
        key=k;value=t.encode();preview="Update this task?\n"+before+"\n\nNew status\n"+t.display(today);
    }
    void approve(Map<String,?> prefs,LocalDate day,long elapsed) {
        if(key==null || used || !snapshot.equals(prefs) || !day.equals(today) || elapsed-opened>=120000L)
            throw new IllegalArgumentException("Tasks changed or review expired. Try again.");
        used=true;
    }
}
