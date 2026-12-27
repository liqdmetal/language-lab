package lab.pocket;

import java.time.LocalDate;
import java.util.*;

public final class CoordinationChecks {
    private static final LocalDate DAY=LocalDate.of(2027,1,2);
    private final Map<String,Object> records=new HashMap<>();
    private static void check(boolean ok,String why) {if(!ok)throw new AssertionError(why);}
    private MissionBoard board(int minutes) {return new MissionBoard(records,DAY,minutes);}
    private void put(String key,int age,Integer due,int minutes) {
        records.put(key,new Mission(key,"sum,average-on-same-data",1,DAY.minusDays(age),
            due==null?null:DAY.plusDays(due),minutes).encode());
    }
    private void test() {
        put("old",3,null,10);put("new",2,null,5);
        check(board(0).proactive() && board(-1).list().contains("3 days without progress"),"three days");
        check(!board(-1).list().contains("new ") && board(0).first().name.equals("old"),"stalled only");
        put("tomorrow",0,1,15);put("today",0,0,25);put("late",0,-1,0);
        check(board(0).first().name.equals("late") && board(0).counts().contains("1 overdue"),"overdue");
        check(board(25).first().name.equals("today") && board(24).first().name.equals("tomorrow"),"fit");
        check(board(9).first().name.equals("new") && board(4).first()==null,"no guess");
        check(board(4).list().startsWith("No estimated session fits.") && board(5).spoken().equals("One mission fits."),"fit copy");
        put("alpha",0,-1,0);
        check(board(0).first().name.equals("alpha"),"alphabetical");
        put("zulu",2,-1,0);check(board(0).first().name.equals("zulu"),"older wins tie");
        records.put("closed","v1|2026-01-01|1|sum");
        records.put("corrupt","v2|2027-01-01|0||9999|sum");
        check(board(0).counts().startsWith("7 active") && !board(-1).list().contains("closed"),"inactive");
        check(board(0).top().contains("refresh input"),"dependent step");
        MissionBoard prior=board(0);
        check(prior.current(records,DAY,119999) && !prior.current(records,DAY,120000)
            && !prior.current(records,DAY.plusDays(1),1) && !prior.current(records,DAY,-1),"expiry");
        put("other",0,-5,12);check(!prior.current(records,DAY,1),"new priority");
        Map<String,Object> prefs=new HashMap<>();
        check(!MissionBoard.automatic(prefs,DAY),"default off");
        prefs.put(MissionBoard.ENABLED,true);prefs.put(Suggestion.QUIET,DAY.toString());
        check(!MissionBoard.automatic(prefs,DAY) && MissionBoard.automatic(prefs,DAY.plusDays(1)),"quiet");
        records.clear();records.put("atlas","v1|2026-12-30|0|sum,count-words");
        MissionBoard.Edit edit=new MissionBoard.Edit("set mission atlas due tomorrow",records,DAY,1);
        check(!edit.valid(records,DAY.plusDays(1),2) && !edit.valid(records,DAY,120001),"edit expiry");
        check(edit.valid(records,DAY,2) && !edit.valid(records,DAY,3),"once");
        records.put("atlas",edit.after.encode());
        edit=new MissionBoard.Edit("estimate mission atlas ten minutes",records,DAY,5);
        check(edit.after.minutes==10 && edit.after.due.equals(DAY.plusDays(1))
            && edit.after.day.equals(DAY.minusDays(3)),"metadata does not count as progress");
        records.put("atlas",edit.after.encode());
        check(!edit.valid(records,DAY,6),"changed");
        Workflow w=new Workflow();w.missions(records);
        for(String s:new String[]{"resume mission","start","10 12","run"})w.submit(s,Collections.emptyMap(),10,DAY);
        Mission.Change update=w.takeMissionChange();check(update!=null && update.valid(records,DAY,11),"progress");
        Mission m=Mission.read("atlas",update.value);
        check(m.done==1 && m.day.equals(DAY) && m.minutes==10 && m.due.equals(DAY.plusDays(1)),"carry scheduling");
        records.put("atlas",m.encode());
        for(String s:new String[]{"estimate mission atlas none","set mission atlas due none"})
            records.put("atlas",new MissionBoard.Edit(s,records,DAY,12).after.encode());
        check(records.get("atlas").equals("v1|2027-01-02|1|sum,count-words"),"clear");
        for(int i=0;i<19;i++)put("sample "+(char)('a'+i)+"a",i,i-4,10);
        long[] ns=new long[100];
        for(int i=-10;i<ns.length;i++) {
            long start=System.nanoTime();String text=board(0).brief();long elapsed=System.nanoTime()-start;
            check(text.contains("20 active"),"full board");
            if(i>=0)ns[i]=elapsed;
        }
        Arrays.sort(ns);
        System.out.println("PASS mission coordination, due order, fit, quiet, stale and progress median_us="+ns[49]/1000+" p95_us="+ns[94]/1000);
    }
    public static void main(String[] args) {new CoordinationChecks().test();}
}
