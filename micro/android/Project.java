package lab.pocket;

import java.time.LocalDate;
import java.util.*;
import java.util.regex.*;

/** Only owner-written checkpoints are durable. Rebuild suggestions from live tasks. */
final class Project {
    static final String HELP="remember project atlas as Draft ready for review\n"
        +"add task check draft due tomorrow takes 10 minutes in group atlas\n"
        +"save that for project atlas\nset project atlas to 20 minutes\nresume project atlas\nwhere did I leave off\n"
        +"plan project atlas\nprojects\nforget project atlas";
    private static final String LAST="@last";
    private static final Pattern WRITE=Pattern.compile("(?i)(?:remember|save) project (.+?) as (.+)");
    static final Pattern CAPTURE=Pattern.compile("save (?:this|that|the result) for project ([a-z ]{1,32})");
    private static final Pattern SET=Pattern.compile("set project (.+?) to (.+)");
    private static final Pattern OPEN=Pattern.compile("(resume|plan|forget) project (.+)");
    static boolean handles(String q) {
        return q.matches("projects|project help|where did i leave off|pick up where i left off|(?:remember|save|set|resume|plan|forget) project(?: .*)?");
    }
    final String name,note;
    final int minutes;
    final LocalDate day;
    private Project(String name,String note,LocalDate day,int minutes) {
        this.name=name;this.note=note;this.day=day;this.minutes=minutes;
    }
    String encode() {return day+"|"+minutes+"|"+note;}
    static Project get(Map<String,?> data,String name) {
        Object raw=data.get(name);
        if(!(raw instanceof String) || LAST.equals(name))
            throw new IllegalArgumentException("No saved project. Try project help or projects.");
        String[] parts=((String)raw).split("\\|",3);
        return new Project(name,parts[2],LocalDate.parse(parts[0]),Integer.parseInt(parts[1]));
    }
    static String list(Map<String,?> data) {
        List<String> names=new ArrayList<>();
        for(String key:new TreeSet<>(data.keySet()))if(!key.equals(LAST))
            names.add(key+"  "+get(data,key).day+(key.equals(data.get(LAST))?"  (last saved)":""));
        return names.isEmpty()?"No saved projects. Try project help.":String.join("\n",names);
    }
    static final class Request {
        final Project project;
        final String action,preview;
        private final Map<String,?> snapshot;
        private final long opened;
        private final LocalDate today;
        private boolean used;
        Request(String raw,Map<String,?> data,LocalDate today,long now) {
            this(raw,data,today,now,null);
        }
        Request(String raw,Map<String,?> data,LocalDate today,long now,String result) {
            snapshot=new HashMap<>(data);opened=now;this.today=today;
            String text=raw.trim().replaceAll(" +"," ");
            String q=Engine.key(text).replaceFirst("[?.]$","");
            Matcher write=WRITE.matcher(text),set=SET.matcher(q),open=OPEN.matcher(q);
            Matcher capture=CAPTURE.matcher(q);
            if(result!=null && !capture.matches())throw new IllegalArgumentException("Choose a project name.");
            if(result!=null || write.matches()) {
                String name=result!=null?capture.group(1):Engine.key(write.group(1));
                String note=result!=null?result.replaceAll("\\s+"," ").trim():write.group(2);
                if(!name.matches("[a-z][a-z ]{0,31}") || name.matches(".*\\b(as|due|takes|to)\\b.*"))
                    throw new IllegalArgumentException("Choose a short group name in letters without as, due, takes or to.");
                if(note.isEmpty() || note.length()>300 || note.matches(".*[\\p{Cc}\\p{Cf}].*"))
                    throw new IllegalArgumentException("Use a plain checkpoint up to 300 characters.");
                boolean exists=data.containsKey(name);
                if(!exists && data.size()-(data.containsKey(LAST)?1:0)>=20)
                    throw new IllegalArgumentException("Forget a project first. Limit 20.");
                Project old=exists?get(data,name):null;
                project=new Project(name,note,today,exists?old.minutes:0);
                action="save";
                preview=(exists?"Replace "+name+"?\nPrevious note: "+old.note:"Save project "+name+"?")
                    +"\n\n"+note+"\n\nStored locally. Links tasks in group "+name+". Avoid secrets.";
            } else if(set.matches()) {
                Project old=get(data,set.group(1));
                project=new Project(old.name,old.note,old.day,TimePlan.minutes(set.group(2)));
                action="save";
                preview="Use "+project.minutes+" minutes for plans in "+old.name+"?";
            } else {
                if(open.matches()) {
                    project=get(data,open.group(2));action=open.group(1);
                } else if(q.equals("where did i leave off") || q.equals("pick up where i left off")) {
                    project=get(data,(String)data.get(LAST));action="resume";
                } else throw new IllegalArgumentException("Try project help.");
                preview=action.equals("forget")?"Forget "+project.name+" and its planning preference? Grouped tasks and recorded times stay saved.":"";
            }
        }
        Map<String,String> approve(Map<String,?> current,LocalDate date,long now) {
            if(used || preview.isEmpty() || !snapshot.equals(current) || !date.equals(today)
                    || now<opened || now-opened>=120000)
                throw new IllegalArgumentException("Project changed or review expired. Ask again.");
            used=true;
            Map<String,String> changed=new HashMap<>();
            if(action.equals("forget")) {
                changed.put(project.name,null);
                if(project.name.equals(current.get(LAST)))changed.put(LAST,null);
            } else {
                changed.put(project.name,project.encode());changed.put(LAST,project.name);
            }
            return changed;
        }
    }
    static void scope(Staff staff,String group) {
        if(!group.isEmpty())staff.open.removeIf(t->!group.equals(t.group));
    }
    String summary(Staff staff) {
        scope(staff,name);
        int late=0,due=0,done=0;
        for(Staff.Task t:staff.open) {
            if(t.rank(staff.today)==0)late++;
            if(t.rank(staff.today)==1)due++;
        }
        for(Staff.Task t:staff.finished)if(name.equals(t.group))done++;
        return "Saved "+day+"\n"+note+"\n\n"+staff.open.size()+" open, "+late+" overdue, "+due+" due today, "+done+" done"
            +(staff.open.isEmpty()?"\nAdd a task ending in group "+name:"\nStart with "+staff.open.get(0).display(staff.today))
            +(minutes>0?"\nPreferred window: "+minutes+" min":"");
    }
}
