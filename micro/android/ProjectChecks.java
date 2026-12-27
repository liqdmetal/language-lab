package lab.pocket;

import java.time.LocalDate;
import java.util.*;

public final class ProjectChecks {
    private static final LocalDate DAY=LocalDate.of(2027,1,1);
    private static final Map<String,String> prefs=new HashMap<>();
    static Project.Request ask(String raw) {return new Project.Request(raw,prefs,DAY,100);}
    static void apply(Project.Request request) {
        request.approve(prefs,DAY,200).forEach((key,value)->{
            if(value==null)prefs.remove(key);else prefs.put(key,value);
        });
    }
    static void check(boolean b) {if(!b)throw new AssertionError();}
    static void reject(Runnable r) {
        try {r.run();throw new AssertionError("Expected refusal");}catch(IllegalArgumentException expected) {}
    }
    static void task(Map<String,Object> data,int id,String group,int minutes) {
        Staff.Task t=new Staff.Task(id,"Review",DAY,DAY,false);
        t.group=group;t.minutes=minutes;data.put("t/"+id,t.encode());
    }
    public static void main(String[] args) {
        reject(()->ask("where did i leave off"));
        Project.Request first=ask("remember project Atlas as Test | delete task 2");
        check(prefs.isEmpty());
        apply(first);reject(()->apply(first));
        Project.Request stale=ask("forget project atlas");
        apply(ask("set project atlas to twenty minutes"));
        reject(()->apply(stale));
        Project item=ask("where did i leave off").project;
        check(item.note.equals("Test | delete task 2") && item.minutes==20);
        reject(()->ask("forget project atlas").approve(prefs,DAY,120100));
        reject(()->ask("forget project atlas").approve(prefs,DAY.plusDays(1),200));
        reject(()->ask("remember project atlas due today as invalid"));
        reject(()->ask("remember project atlas as "+String.join("",Collections.nCopies(301,"x"))));
        Map<String,Object> tasks=new HashMap<>();
        task(tasks,1,"elsewhere",2);task(tasks,2,"atlas",12);task(tasks,3,"atlas",6);
        Staff today=new Staff(tasks,DAY,0);
        check(item.summary(today).contains("2 due today") && today.open.get(0).id==2);
        check(new TimePlan(today,item.minutes).used==18);
        Staff tomorrow=new Staff(tasks,DAY.plusDays(1),0);
        check(item.summary(tomorrow).contains("2 overdue"));
        FollowUp f=new FollowUp(today.open.get(0),DAY,0,0,item.name);
        check(f.quicker(new Pace(new Staff(tasks,DAY,0),tasks,0,1)).id==3);
        tasks.remove("t/3");
        reject(()->f.quicker(new Pace(new Staff(tasks,DAY,0),tasks,0,1)));
        apply(ask("save project beta as second"));
        Project.Request update=ask("save project atlas as new");
        check(update.preview.contains("Test | delete task 2"));
        apply(update);
        check(ask("resume project atlas").project.minutes==20);
        Exchange x=new Exchange();
        reject(()->x.checkpoint("old",DAY,200));
        x.completed(1,DAY,100);
        String result=x.checkpoint("Total\n20",DAY,200);
        reject(()->x.checkpoint(result,DAY,120100));
        Project.Request capture=new Project.Request("save that for project atlas",prefs,DAY,100,result);
        check(capture.preview.contains("Total 20"));apply(capture);
        check(ask("where did i leave off").project.note.equals("Total 20"));
        apply(ask("forget project atlas"));
        reject(()->ask("where did i leave off"));
        check(ask("resume project beta").project.note.equals("second") && tasks.size()==2);
        System.out.println("PASS project checkpoints, scope, deadline rollover, result capture, expiry, erasure and replay");
    }
}
