package lab.pocket;

import java.time.*;
import java.util.*;
import java.util.regex.*;

/** Durable metadata only. Neither a live Workflow nor a selection is serializable. */
final class Mission {
    static final String HELP="New mission atlas to review my numbers\nOr say save mission atlas during a plan review.\n\n"
        +"Missions\nResume mission atlas\nPause mission\nForget mission atlas\n\n"
        +"Approved steps are tracked locally. Linked steps need fresh data on resume. Use a non-sensitive name.";
    static final Pattern COMMAND=Pattern.compile("(new|save|resume|forget) mission ([a-z]{2,16}(?: [a-z]{2,16})?)(?: to (.+))?");
    static boolean handles(String q) {
        return q.matches("mission help|missions|(?:new|save|resume|forget) mission(?: .*)?");
    }
    final String name,ids;
    final int done;
    final LocalDate day;
    final List<Workflow.Step> steps;
    Mission(String name,String ids,int done,LocalDate day) {
        this.name=name;this.ids=ids;this.done=done;this.day=day;
        steps=Workflow.decode(ids,true);
        if(done<0 || done>steps.size())throw new IllegalArgumentException("Invalid mission progress.");
    }
    static Mission read(String name,Object value) {
        if(value==null)throw new IllegalArgumentException("Unknown mission. Try missions.");
        if(value instanceof String && ((String)value).length()<256) {
            String[] parts=((String)value).split("\\|",-1);
            if(parts.length==4 && parts[0].equals("v1") && parts[2].matches("[0-4]")) {
                try {return new Mission(name,parts[3],Integer.parseInt(parts[2]),LocalDate.parse(parts[1]));}
                catch(DateTimeException bad) { /* refuse a corrupt date */ }
            }
        }
        throw new IllegalArgumentException("Invalid mission. Forget it and save a new plan.");
    }
    String encode() {return "v1|"+day+"|"+done+"|"+ids;}
    boolean finished() {return done==steps.size();}
    int restart() {
        int start=done;
        while(start>0 && start<steps.size() && !steps.get(start).fresh())start--;
        return start;
    }
    String summary() {
        String progress=name+" · "+done+"/"+steps.size()+" · "+day;
        if(finished())return progress+"\nAnalysis complete"+(steps.get(done-1).terminal()?". Calendar actions aren't tracked.":".");
        int next=restart();
        return progress+"\nNext: "+steps.get(next).label+(next<done?" (refresh input for "+steps.get(done).label+")":"");
    }
    static Mission next(Map<String,?> records) {
        Mission first=null;
        for(String key:new TreeSet<>(records.keySet())) {
            try {
                Mission m=read(key,records.get(key));
                if(!m.finished() && (first==null || m.day.isBefore(first.day)))first=m;
            } catch(IllegalArgumentException ignored) { /* still listed for removal */ }
        }
        return first;
    }
    static String list(Map<String,?> records) {
        List<String> rows=new ArrayList<>();
        Mission first=next(records);
        for(String key:new TreeSet<>(records.keySet())) {
            try {
                Mission m=read(key,records.get(key));
                rows.add(m.summary());
            } catch(IllegalArgumentException bad) {rows.add(key+" (invalid)");}
        }
        if(rows.isEmpty())return "No missions. Try mission help.";
        return (first==null?"":"Try resume mission "+first.name+"\n\n")+String.join("\n\n",rows);
    }
    static final class Change {
        final String name,description,value;
        final boolean progress;
        private final Object previous;
        private final LocalDate day;
        private final long opened;
        private boolean used;
        Change(String name,Mission next,Object previous,LocalDate day,long now) {
            this.name=name;this.previous=previous;this.day=day;opened=now;
            progress=next!=null && previous!=null;
            value=next==null?null:next.encode();
            description=next==null?"Remove "+name+" and its progress?":next.summary()+"\n\n"+Workflow.describe(next.steps)
                +"\n\nSave the name, actions, date and progress on this device. Approved steps and accepted revisions update it. No inputs, results or approvals are saved.";
        }
        boolean valid(Map<String,?> current,LocalDate today,long now) {
            if(used || !today.equals(day) || now<opened || now-opened>=120000
                    || !Objects.equals(previous,current.get(name)) || previous==null && current.size()>=20)return false;
            used=true;return true;
        }
    }
}
