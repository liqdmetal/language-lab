package lab.pocket;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import java.util.regex.*;

/** Transient, typed result references. Never interpret a result or a label as a command. */
final class Exchange {
    private static final String START="(?:check|show|review) (?:my )?spending this month";
    private static final String COMPARE="compare (?:it|that|this) (?:with|to) last month";
    private static final String JOIN="(?:, ?(?:and then |then |and )?| (?:and then|then|and) | (?=compare |remind me ))";
    private static final String WHEN="(?:today|tomorrow|monday|tuesday|wednesday|thursday|friday|saturday|sunday)";
    private static final String REVIEW="remind me (?:on )?("+WHEN+")(?: at ([0-9:amp ]{1,12}))? to review (?:it|that|this|the result)";
    private static final Pattern FLOW=Pattern.compile("("+START+")(?:"+JOIN+"("+COMPARE+"))?(?:"+JOIN+"("+REVIEW+"))?");
    private static final Pattern NEXT=Pattern.compile(COMPARE+"(?:"+JOIN+"("+REVIEW+"))?");
    private static final Pattern REMIND=Pattern.compile(REVIEW);
    private static final String[] TOPICS={"","calculation","web summary","phone summary","text summary","date calculation","spending"};
    private static final String ASK="Paste up to 12 expenses. Use YYYY-MM-DD amount category, separated by semicolons or new lines. Or say cancel.";
    private long since;
    private LocalDate day;
    private String topic="",after="";
    private boolean compare,waiting,review;
    private Extra rows;
    boolean waiting() {return waiting;}
    boolean reviewing() {return review;}
    String selection() {return rows.data;}
    String next() {return after;}
    void clear() {topic=after="";waiting=review=compare=false;rows=null;}
    void completed(int mode,LocalDate today,long now) {
        clear();day=today;since=now;topic=TOPICS[mode];
    }
    private void fresh(LocalDate today,long now) {
        if(!today.equals(day) || now<since || now-since>=120000)
            throw new IllegalArgumentException("That reference expired. Run the request again.");
    }
    String checkpoint(String result,LocalDate date,long now) {
        if(review || waiting || topic.isEmpty() || result.isEmpty())
            throw new IllegalArgumentException("Run a calculation or report first.");
        fresh(date,now);
        return result;
    }
    private static final Pattern TASK=Pattern.compile("(?:add|put) (?:it|that|this) (?:to|on) my (?:tasks|task list)(?: due ("+WHEN+"))?");
    String task(String q,LocalDate today,long now) {
        Matcher m=TASK.matcher(q);
        if(!m.matches() || waiting)return null;
        if(review || topic.isEmpty())throw new IllegalArgumentException("Run a calculation or report first.");
        fresh(today,now);
        return "add task Review "+topic+(m.group(1)==null?"":" due "+m.group(1));
    }
    static boolean reminder(String q) {return REMIND.matcher(q).matches();}
    Owner draft(String q,String preferred,ZonedDateTime clock,long now) {
        Matcher m=REMIND.matcher(q);
        if(!m.matches() || topic.isEmpty() || review || waiting)
            throw new IllegalArgumentException("Which result? Run a calculation or report first.");
        fresh(clock.toLocalDate(),now);
        LocalTime time=Schedule.clock(m.group(2)==null?preferred:m.group(2).trim());
        LocalDate date=Staff.date(m.group(1),day);
        if(!date.atTime(time).isAfter(clock.toLocalDateTime())) {
            if(m.group(1).equals("today"))throw new IllegalArgumentException("Choose a future time.");
            date=date.plusWeeks(1);
        }
        return Owner.parse("event "+date+" "+time+" Review "+topic,Collections.emptyMap(),"");
    }
    private String amounts(YearMonth period) {
        String values=rows.amountsIn(period);
        if(values.isEmpty())throw new IllegalArgumentException("No entries for "+period+". Supply expenses for the requested months.");
        return values;
    }
    private BigDecimal total(YearMonth period) {
        String values=amounts(period);
        Engine.Preview sum=new Engine.Preview(1,values,"Sum");
        return new BigDecimal(sum.approve(1,values,"Sum")).setScale(2);
    }
    private String count(YearMonth month) {
        int n=amounts(month).split(" ").length;
        return month+" ("+n+(n==1?" entry)":" entries)");
    }
    private String preview(String input) {
        if(input.length()>4096)throw new IllegalArgumentException("Use a shorter expense selection.");
        rows=new Extra(6,Extra.TOTALS,input.replaceAll("; *","\n").replaceAll("(?<=[^\\s]) +(?=[0-9]{4}-[0-9]{2}-[0-9]{2} )","\n"),"Category totals");
        YearMonth month=YearMonth.from(day);
        String scope=count(month);
        if(compare)scope+=" vs "+count(month.minusMonths(1));
        review=true;waiting=false;
        return "Net spending from supplied rows only\n"+scope+(after.isEmpty()?"":"\nThen review separately: "+after)+"\nRun this?";
    }
    String approve(LocalDate today,long now) {
        if(!review)throw new IllegalArgumentException("Review a report first.");
        review=false;fresh(today,now);
        YearMonth month=YearMonth.from(day);
        BigDecimal net=total(month);
        String text=month+" net "+net;
        if(compare) {
            BigDecimal past=total(month.minusMonths(1)),delta=net.subtract(past);
            text+="\n"+month.minusMonths(1)+" net "+past+"\n"+delta.abs()+
                (delta.signum()>0?" more":delta.signum()<0?" less":" change");
        }
        topic="spending "+month+(compare?" vs "+month.minusMonths(1):"");
        since=now;
        return text+"\nFrom supplied entries only.";
    }
    String route(String raw,String q,String selected,LocalDate today,long now) {
        if(waiting) {
            fresh(today,now);
            return preview(raw);
        }
        if(q.length()>256) {clear();return null;}
        Matcher start=FLOW.matcher(q),next=NEXT.matcher(q);
        boolean initial=start.matches(),follow=next.matches();
        if(initial || follow) {
            String time=initial?start.group(5):next.group(3);
            if(time!=null)Schedule.clock(time.trim());
        }
        if(initial) {
            clear();day=today;since=now;compare=start.group(2)!=null;
            after=start.group(3)==null?"":start.group(3);
            if(selected.isEmpty()) {waiting=true;return ASK;}
            return preview(selected);
        }
        if(follow) {
            if(rows==null || review || topic.isEmpty())throw new IllegalArgumentException("Check my spending this month first.");
            fresh(today,now);
            compare=true;after=next.group(1)==null?"":next.group(1);
            if(rows.amountsIn(YearMonth.from(day).minusMonths(1)).isEmpty()) {
                clear();day=today;since=now;compare=true;waiting=true;
                after=next.group(1)==null?"":next.group(1);
                return "Missing last month. Replace the selection with both months. "+ASK;
            }
            return preview(rows.data);
        }
        if(q.startsWith("check my spending this month ") || q.startsWith("compare it with last month "))
            throw new IllegalArgumentException("Unsupported step. Ask for a spending check, comparison or review reminder.");
        clear();return null;
    }
}
