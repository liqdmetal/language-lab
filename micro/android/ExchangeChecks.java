package lab.pocket;

import java.time.*;
import java.util.*;

public final class ExchangeChecks {
    private static final LocalDate DAY=LocalDate.of(2027,1,1);
    private static final ZonedDateTime CLOCK=DAY.atTime(12,0).atZone(ZoneId.systemDefault());
    private static final String ASK="check my spending this month",COMPARE="compare it with last month";
    private static final String REMIND="remind me friday to review it";
    private static final String INPUT="2027-01-01 14.50 private; 2026-12-01 20 food; 2027-01-01 -2 refund; 2027-02-01 500 other";
    private static void check(boolean value) {if(!value)throw new AssertionError();}
    private static void reject(Runnable action) {
        try {action.run();throw new AssertionError("Expected refusal");}catch(IllegalArgumentException expected) {}
    }
    private static String send(Exchange x,String raw,long now) {return x.route(raw,Engine.key(raw),"",DAY,now);}
    public static void main(String[] args) {
        Exchange x=new Exchange();
        reject(()->send(x,COMPARE,0));
        reject(()->x.draft(REMIND,"09:00",CLOCK,0));
        check(send(x,ASK,1).contains("Paste") && x.waiting());
        check(send(x,INPUT,2).contains("2 entries") && x.reviewing());
        reject(()->x.draft(REMIND,"09:00",CLOCK,3));
        check(x.approve(DAY,4).startsWith("2027-01 net 12.50"));
        reject(()->x.approve(DAY,5));
        check(send(x,COMPARE,6).contains("2026-12 (1 entry)"));
        check(x.approve(DAY,7).contains("7.50 less"));
        Owner event=x.draft(REMIND,"09:00",CLOCK,8);
        check(event.title.equals("Review spending 2027-01 vs 2026-12"));
        check(event.start==DAY.plusWeeks(1).atTime(9,0).atZone(CLOCK.getZone()).toInstant().toEpochMilli());
        check(x.draft("remind me friday at 3 pm to review that","09:00",CLOCK,9).start==
            DAY.atTime(15,0).atZone(CLOCK.getZone()).toInstant().toEpochMilli());
        reject(()->x.draft("remind me today at 8 am to review it","09:00",CLOCK,9));
        Staff tasks=new Staff(Collections.emptyMap(),DAY,10);
        tasks.draft(x.task("put that on my task list due tomorrow",DAY,10));
        check(tasks.preview.contains(event.title) && tasks.preview.contains("due tomorrow"));
        reject(()->x.draft(REMIND,"09:00",CLOCK,120007));
        reject(()->x.task("add it to my tasks",DAY.plusDays(1),10));
        x.clear();
        reject(()->send(x,COMPARE,11));
        String combined=ASK+", "+COMPARE+", then "+REMIND;
        check(x.route(combined,combined,INPUT,DAY,12).contains(REMIND));
        check(x.approve(DAY,13).contains("7.50 less") && x.next().equals(REMIND));
        check(send(x,"help",14)==null);
        reject(()->x.draft(REMIND,"09:00",CLOCK,15));
        reject(()->send(x,ASK+" then delete everything",15));
        reject(()->send(x,combined.replace("friday","friday at 25:00"),15));
        reject(()->x.route(ASK,ASK,"2026-12-01 4 food",DAY,16));
        reject(()->x.route(combined,combined,"2027-01-01 2 food",DAY,17));
        x.route(ASK,ASK,INPUT,DAY,18);
        reject(()->x.approve(DAY.plusDays(1),19));
        x.route(ASK,ASK,INPUT,DAY,20);
        reject(()->x.approve(DAY,120020));
        x.route(ASK,ASK,"2027-01-01 2 food",DAY,20);
        x.approve(DAY,21);
        check(send(x,COMPARE,22).contains("both months") && x.waiting());
        check(send(x,INPUT,23).contains("vs") && x.approve(DAY,24).contains("7.50 less"));
        check(send(x,ASK+" "+COMPARE+" then "+REMIND,25).contains("Paste"));
        x.clear();
        Shell s=new Shell();
        s.submit("sum 1 2");s.run();
        x.completed(s.mode(),DAY,21);
        check(x.draft(REMIND,"09:00",CLOCK,22).title.equals("Review calculation"));
        check(x.task("add it to my tasks",DAY,22).equals("add task Review calculation"));
        reject(()->send(x,COMPARE,23));
        s.spending(INPUT,"checked");
        check(s.expenses().equals(INPUT));
        s.clear();check(s.expenses().isEmpty());
        System.out.println("PASS cross-expert review, refunds, year rollover, missing periods, private titles, expiry and task drafts");
    }
}
