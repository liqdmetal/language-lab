package lab.pocket;

import java.util.*;

public final class MemoryChecks {
    private static void check(boolean ok) {if(!ok)throw new AssertionError();}
    private static void reject(Runnable r) {
        try {r.run();throw new AssertionError("Expected refusal");}catch(IllegalArgumentException ok) {}
    }
    private static void save(Map<String,String> prefs,String command) {
        Memory m=Memory.parse(command,prefs);
        check(m.kind==Memory.Kind.WRITE);
        m.check(prefs);
        prefs.put(m.name,m.value);
    }
    public static void main(String[] args) {
        Map<String,String> p=new HashMap<>();
        Memory cancelled=Memory.parse("remember numbers groceries as twelve and eight",p);
        check(p.isEmpty() && cancelled.preview.contains("12 8"));
        check(Memory.handles("save 42 as supplies"));
        save(p,"save 42 as supplies");
        check(Memory.parse("recall supplies",p).preview.endsWith("\n42"));
        save(p,"save 7 as supplies");
        check(Memory.parse("recall supplies",p).preview.endsWith("\n7"));
        reject(()->Memory.parse("save 9 as sum",p));
        reject(()->Memory.parse("recall unknown",p));
        save(p,"remember numbers groceries as 12 8 4");
        save(p,"remember routine weekly as sum and average using groceries then remind me tomorrow at 3 pm");
        check(!p.get("weekly").contains("12 8"));
        Memory old=Memory.parse("run routine weekly",p);
        check(old.preview.contains("12 8 4") && old.preview.contains("separate approval"));
        save(p,"remember numbers groceries as 20 10");
        reject(()->old.compute(p));
        Memory fresh=Memory.parse("run routine weekly",new HashMap<>(p));
        String result=fresh.compute(p);
        check(result.equals("Total  30\nAverage  15"));
        Owner event=fresh.next();
        check(event.kind==Owner.Kind.EVENT && event.title.equals("Total  30 Average  15"));
        reject(()->fresh.compute(p));
        Memory export=Memory.parse("sum using groceries then save result",p);
        reject(export::next);
        export.compute(p);
        check(export.next().title.equals("Total\n30"));
        reject(export::next);
        export.transfer(p);
        reject(()->export.transfer(p));
        Memory stale=Memory.parse("sum using groceries then save result",p);
        stale.compute(p);stale.next();
        save(p,"remember numbers groceries as 1 2");
        reject(()->stale.transfer(p));
        save(p,"remember note errands as timer five minutes then save result");
        check(!Memory.parse("memories",p).preview.contains("timer"));
        check(Memory.parse("recall errands",p).preview.contains("timer five minutes"));
        Memory words=Memory.parse("count words using errands",p);
        check(words.compute(p).equals("Words\n6") && words.next()==null);
        save(p,"remember dates trip as 2028-02-28 and 2028-03-01");
        check(Memory.parse("days between using trip",p).compute(p).endsWith("\n2"));
        for(String bad:new String[]{"remember numbers groceries as 3 4 and email","remember note groceries as fake",
                "remember numbers bad as 1 2 3 4 5 6 7 8 9 10 11 12 13","remember routine bad as run routine weekly",
                "sum using groceries then email it","sum using groceries then save result then delete",
                "sum using groceries then remind me tomorrow at 33 pm","sum using weekly","sum using errands",
                "extract dates using errands","remember routine groceries as sum using groceries",
                "remember dates broken as 2027-02-29 2027-03-01","forget memory missing"}) {
            reject(()->Memory.parse(bad,p));
        }
        Memory del=Memory.parse("forget memory groceries",p);
        check(del.kind==Memory.Kind.DELETE);
        del.check(p);p.remove(del.name);
        reject(()->Memory.parse("run routine weekly",p));
        check(!Memory.handles("count words in a note using groceries"));
        check(!Memory.handles("remind me tomorrow at 3 pm to start using groceries"));
        check(Memory.handles("sum using groceries then remind me tomorrow at 3:15 pm"));
        System.out.println("PASS memory, changed values, note isolation, routine replay, file and calendar drafts");
    }
}
