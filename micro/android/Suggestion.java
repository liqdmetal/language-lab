package lab.pocket;

import java.time.LocalDate;
import java.util.Map;

/** One local recommendation. Never schedules an alarm or changes a task. */
final class Suggestion {
    static final String HELP="suggest something\nsuggest something for 15 minutes\n"
        +"enable suggestions\nlearning help\nquiet today\ndisable suggestions\n\n"
        +"Automatic suggestions appear only on the home screen. Asking directly still works on quiet days.";
    static final String ENABLED="enabled", QUIET="quietDay";
    private static final Habits OFF=new Habits(java.util.Collections.emptyMap(),java.util.Collections.emptyMap(),0);
    final Staff.Task task;
    final String heading,body,label,command;
    private Suggestion(Staff.Task task,String heading,String body,String label,String command) {
        this.task=task;this.heading=heading;this.body=body;this.label=label;this.command=command;
    }
    static boolean handles(String q) {
        return q.matches("enable suggestions|disable suggestions|suggestions? help|quiet today|suggest something(?: for .+)?");
    }
    static boolean enabled(Map<String,?> settings,LocalDate today) {
        return Boolean.TRUE.equals(settings.get(ENABLED)) && !today.toString().equals(settings.get(QUIET));
    }
    boolean validForReview(Pace original,Pace fresh,long deadline,String group,String lastProject,boolean automatic) {
        return validForReview(original,fresh,deadline,group,lastProject,automatic,OFF);
    }
    boolean validForReview(Pace original,Pace fresh,long deadline,String group,String lastProject,boolean automatic,Habits habits) {
        long age=fresh.now-original.now;
        if(age<0 || age>=120000 || !fresh.list.today.equals(original.list.today)
                || deadline!=0 && fresh.now>=deadline)return false;
        // Keep the displayed minute through the tap. The confirmation uses the real deadline.
        long checkAt=deadline==0?0:deadline+age%60000;
        Suggestion current=pick(fresh,checkAt,group,lastProject,automatic,habits);
        return current!=null && command.equals(current.command) && task.encode().equals(current.task.encode());
    }
    static Suggestion pick(Pace pace,long deadline,String group,String lastProject,boolean automatic) {
        return pick(pace,deadline,group,lastProject,automatic,OFF);
    }
    static Suggestion pick(Pace pace,long deadline,String group,String lastProject,boolean automatic,Habits habits) {
        Staff staff=pace.list;
        int left=deadline==0?Integer.MAX_VALUE:Pace.remaining(deadline,pace.now);
        if(pace.active!=null && !pace.expired) {
            Staff.Task t=pace.active;
            if(!group.isEmpty() && !group.equals(t.group))return null;
            int work=pace.remainingWork(t);
            boolean fits=left>0 && (deadline==0 || work>0 && work<=left);
            boolean resume=!pace.running && fits && (t.minutes==0 || work>0);
            String why=pace.running?"Timer running":resume?"Paused earlier":"Check your paused timer";
            String status=t.minutes>0 && work<=0?"Estimate used up":!fits?"Check the time left":
                work>0?work+" min estimated left":"No estimate yet";
            return new Suggestion(t,why,"#"+t.id+"  "+t.title+"\n"+status,
                resume?"Resume":"Status",resume?"resume":"timer status");
        }
        if(left==0)return null;
        Staff.Task best=null;
        int bestScore=0;
        boolean personalized=false;
        for(Staff.Task t:staff.open) {
            if(habits.hidden(t.id,pace.now) || !group.isEmpty() && !group.equals(t.group))continue;
            int work=pace.remainingWork(t);
            if(deadline!=0 && (work<=0 || work>left))continue;
            boolean recent=!lastProject.isEmpty() && t.group.equals(lastProject);
            if(automatic && deadline==0 && t.rank(staff.today)==4 && !recent
                    && !t.created.isBefore(staff.today))continue;
            // Staff already orders deadlines and urgency. Compare only exact ties.
            if(best!=null && (best.urgent!=t.urgent || !java.util.Objects.equals(best.due,t.due)))continue;
            int score=habits.score(work);
            if(best!=null && score!=bestScore)personalized=true;
            if(best==null || score>bestScore || score==bestScore && recent && !best.group.equals(lastProject)) {
                best=t;bestScore=score;
            }
        }
        if(best==null)return null;
        String reason;
        switch(best.rank(staff.today)) {
            case 0:reason="Overdue since "+best.due;break;
            case 1:reason="Due today";break;
            case 2:reason="Marked urgent";break;
            case 3:reason="Due tomorrow";break;
            default:reason=best.group.equals(lastProject) && !lastProject.isEmpty()?"Last saved project":
                best.created.isBefore(staff.today)?"Still open from "+best.created:"Suggested next task";
        }
        int work=pace.remainingWork(best);
        String details=work==0?"No estimate yet":work+" min"+(work==best.minutes?"":" at your pace");
        if(deadline!=0)details+=" of "+left+" min available";
        if(personalized)reason+=" - Based on your choices";
        return new Suggestion(best,reason,"#"+best.id+"  "+best.title+
            (best.group.isEmpty()?"":" ["+best.group+"]")+"\n"+details,"Start #"+best.id,"start task "+best.id);
    }
}
