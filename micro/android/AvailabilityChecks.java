package lab.pocket;

import java.time.*;
import java.util.*;

public final class AvailabilityChecks {
    static final ZonedDateTime NOW=ZonedDateTime.of(2027,1,2,9,0,30,0,ZoneId.of("America/Denver"));
    static Availability.Block event(int from,int to) {
        return new Availability.Block(NOW.plusMinutes(from).toInstant(),NOW.plusMinutes(to).toInstant(),false);
    }
    static Availability plan(String q,Availability.Block... events) {
        return new Availability(NOW,new Availability.Request(q,NOW),Arrays.asList(events));
    }
    static void check(boolean ok,String reason) {if(!ok)throw new AssertionError(reason);}
    public static void main(String[] args) {
        String q="calendar agenda",travel=q+" with 10 minutes travel";
        check(Availability.handles("what should i get done before my next appointment") &&
            Availability.handles(travel) && !Availability.handles("agenda for 10 minutes"),"route");
        check(plan("agenda before 10 am with fifteen minutes travel").minutes==44,"manual");
        check(plan("agenda before 9:05 am with 10 minutes buffer").minutes==0,"leave now");
        check(plan(q).minutes==899,"midnight");
        check(plan(q,event(-50,0),event(5,5),event(60,80),event(20,30)).minutes==20,"sort");
        check(plan(travel,event(30,40)).minutes==20,"travel");
        check(plan(travel,event(5,20)).minutes==0,"in buffer");
        Availability busy=plan(q,event(30,50),event(-10,15),event(0,8),event(15,20));
        check(busy.minutes==0 && busy.note.contains("10 min.") && busy.note.contains("overlap"),"merged");
        check(plan(travel,event(905,920)).minutes==895,"tomorrow travel");
        check(plan(q,event(-20,900)).note.contains("No full minute"),"busy all day");
        Availability.Block imminent=new Availability.Block(NOW.plusSeconds(30).toInstant(),NOW.plusMinutes(5).toInstant(),false);
        check(plan(q,imminent,event(10,15)).note.contains("5 min."),"skip unusable gap");
        check(plan(q,event(0,30)).minutes==0,"boundary");
        check(plan(travel,event(30,60),event(65,80)).note.contains("overlap"),"travel conflict");
        ZonedDateTime spring=ZonedDateTime.of(2027,3,14,1,30,0,0,NOW.getZone());
        check(new Availability(spring,new Availability.Request("agenda before 3 am",spring),
            Collections.emptyList()).minutes==30,"spring forward");
        try {new Availability.Request("agenda before 2 am",spring);throw new AssertionError("gap");}
        catch(IllegalArgumentException expected) { /* nonexistent local time */ }
        System.out.println("PASS calendar windows, travel, overlaps, local midnight, DST and manual cutoff");
    }
}
