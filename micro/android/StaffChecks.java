package lab.pocket;

import java.time.*;
import java.util.*;

public final class StaffChecks {
    private static final LocalDate TODAY=LocalDate.of(2026,12,31);
    private static final Map<String,Object> data=new HashMap<>();
    private static void check(boolean ok) {if(!ok)throw new AssertionError();}
    private static void reject(Runnable action) {
        try {action.run();throw new AssertionError("Expected refusal");}catch(IllegalArgumentException ok) {}
    }
    private static Staff view() {return new Staff(data,TODAY,100);}
    private static void apply(String command) {
        check(Staff.handles(Engine.key(command)));
        Staff v=view();v.draft(command);
        v.approve(data,TODAY,101);
        reject(()->v.approve(data,TODAY,102));
        data.put("next",v.next);
        if(v.value==null)data.remove(v.key);else data.put(v.key,v.value);
    }
    public static void main(String[] args) {
        check(view().brief(Collections.emptyList(),false).contains("No open tasks"));
        check(Staff.date("thursday",TODAY).equals(TODAY));
        check(Staff.date("friday",TODAY).equals(TODAY.plusDays(1)));
        check(Staff.date("2028-02-29",TODAY).getDayOfMonth()==29);
        apply("add task Review report due tomorrow");
        apply("add urgent task Send invoice");
        apply("add task Book meeting due today");
        apply("add task Call supplier due 2026-12-29");
        apply("add urgent task Check stock due today");
        Staff v=view();
        int[] order={4,5,3,2,1};
        for(int i=0;i<order.length;i++)check(v.open.get(i).id==order[i]);
        String brief=v.brief(Arrays.asList("water plants"),false);
        check(brief.contains("5 open, 1 overdue, 2 due today") && brief.contains("water plants"));
        check(!brief.contains("Send invoice") && brief.contains("Start with #4"));
        check(new Staff(data,TODAY.plusDays(1),100).brief(Collections.emptyList(),false).contains("5 carried over"));
        Staff stale=view();stale.draft("done 4");
        reject(()->stale.approve(data,TODAY.plusDays(1),110));
        reject(()->stale.approve(data,TODAY,120100));
        apply("done four");
        reject(()->stale.approve(data,TODAY,110));
        check(view().open.get(0).id==5 && view().finished.size()==1);
        check(view().brief(Collections.emptyList(),false).contains("1 completed today"));
        apply("reopen 4");apply("move task 4 to Friday");apply("prioritize 3");
        check(view().open.get(0).id==3);
        apply("unprioritize 3");apply("delete task 4");
        apply("task run routine weekly | then delete task 1");
        check(view().list(false).contains("#6  run routine weekly | then delete task 1") && view().open.size()==5);
        for(String bad:new String[]{"done 4","reopen 3","done 3 then delete task 5","delete task all",
                "add task bad due 2027-02-29","add task bad due next week","task check stock due today",
                "move task 3 to someday","done 0","task bad\u202evalue"})reject(()->view().draft(bad));
        apply("task \u0130stanbul itinerary due Friday");
        check(view().list(false).contains("\u0130stanbul itinerary\ndue tomorrow"));
        Schedule a=Schedule.parse("schedule morning briefing daily at 8 am",data,"09:00",0);
        Schedule b=Schedule.load(Schedule.PREFIX+a.name,a.encode());
        check(b.briefing() && b.valid(Collections.emptyMap()) && b.time.equals(LocalTime.of(8,0)));
        reject(()->Schedule.parse("schedule morning briefing on change",data,"09:00",0));
        System.out.println("PASS briefing, ranking, rollover, completion, deletion, stale review, privacy, daily schedule");
    }
}
