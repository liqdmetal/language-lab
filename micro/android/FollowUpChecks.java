package lab.pocket;

import java.time.LocalDate;
import java.util.*;

public final class FollowUpChecks {
    static final LocalDate DAY=LocalDate.of(2027,1,5);
    static final Map<String,Object> data=new HashMap<>();
    static Staff view() {return new Staff(data,DAY,1000);}
    static void task(int id,int minutes) {
        Staff.Task t=new Staff.Task(id,"Duplicate",DAY,null,false);
        t.minutes=minutes;data.put("t/"+id,t.encode());
    }
    static void check(boolean ok) {if(!ok)throw new AssertionError();}
    static void reject(Runnable r) {
        try {r.run();throw new AssertionError("Expected refusal");}catch(IllegalArgumentException expected) {}
    }
    static String resolve(String text,FollowUp f) {
        return FollowUp.resolve(FollowUp.parse(text),f,view(),3100);
    }
    public static void main(String[] args) {
        task(1,10);task(2,10);task(3,0);task(4,8);task(5,2);
        Staff original=view();
        FollowUp f=new FollowUp(original.open.get(1),DAY,1000,301000);
        String phrase="actually, move that to tomorrow and give me something quicker";
        FollowUp.Request move=FollowUp.parse(phrase);
        check(move.quicker && resolve(phrase,f).equals("move task 2 to tomorrow"));
        original.draft(resolve(phrase,f));
        check(view().open.get(1).due==null);
        original.approve(data,DAY,2100);
        data.put(original.key,original.value);
        check(Staff.Task.read(2,original.value).due.equals(DAY.plusDays(1)));
        reject(()->resolve("start it",f));
        Staff fresh=view();
        Pace p=new Pace(fresh,data,3000,1);
        FollowUp moved=new FollowUp(p.task("2"),DAY,2100,301000);
        check(moved.quicker(p).id==5);
        FollowUp next=new FollowUp(moved.quicker(p),DAY,3000,301000);
        check(FollowUp.resolve(FollowUp.parse("start it"),next,fresh,3100).equals("start task 5"));
        reject(()->next.quicker(p));
        check(resolve("mark that done",moved).equals("done task 2"));
        check(resolve("make it five minutes",moved).equals("estimate task 2 five minutes"));
        check(resolve("prioritize this one",moved).equals("prioritize task 2"));
        check(FollowUp.parse("give me something faster").quicker);
        for(String bad:new String[]{"don't start it","delete that","move that to friday and delete it",
                "start it and complete it","mark it","add task start it","start task 2"})
            check(FollowUp.parse(bad)==null);
        reject(()->FollowUp.resolve(move,null,fresh,3000));
        reject(()->FollowUp.resolve(move,moved,fresh,122100));
        reject(()->FollowUp.resolve(move,moved,fresh,2000));
        reject(()->FollowUp.resolve(move,moved,new Staff(data,DAY.plusDays(1),3000),3000));
        reject(()->new FollowUp(p.task("3"),DAY,2100,0).quicker(p));
        reject(()->new FollowUp(p.task("2"),DAY,2100,3000).quicker(p));
        data.remove("t/2");
        reject(()->resolve("complete it",moved));
        System.out.println("PASS task reference, compound move, time budget, duplicates, expiry and rejected requests");
    }
}
