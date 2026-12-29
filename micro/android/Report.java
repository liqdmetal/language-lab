package lab.pocket;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.*;
import java.util.regex.*;

/** Fixed read-only recipes. Every component is validated before any result is published. */
final class Report {
    static final int SPEND=24, BUDGET=25, TIME=26, TEXT=27;
    private static final Pattern LIMIT=Pattern.compile("budget report ([0-9]{1,9}(?:[.][0-9]{1,2})?)");
    private final String input,request;
    private final int domain,op;
    final int size;
    private final List<Step> steps=new ArrayList<>();
    private String period;
    private BigDecimal limit;

    private static final class Step {
        final int domain;
        final String data,query;
        final Engine.Preview preview;
        Step(int domain,String data,String query,int expected) {
            this.domain=domain; this.data=data; this.query=query;
            if(Engine.predict(domain,query)!=expected || expected>=SPEND)
                throw new IllegalArgumentException("Unsupported report step.");
            preview=new Engine.Preview(domain,data,query);
        }
        String run() {return preview.approve(domain,data,query);}
    }

    static int predict(int d,String q) {
        String s=Engine.key(q);
        if(d==6) {
            if(s.equals("spend report") || s.equals("summarize my spending")) return SPEND;
            if(LIMIT.matcher(s).matches()) return BUDGET;
        }
        if(d==5 && (s.equals("deadline brief") || s.equals("summarize my deadline"))) return TIME;
        if(d==4 && (s.equals("text brief") || s.equals("prepare a text brief"))) return TEXT;
        return 0;
    }

    Report(int domain,int op,String input,String request) {
        this.domain=domain; this.op=op; this.input=input; this.request=request;
        if(op==TEXT) {
            size=input.length();
            steps.add(new Step(4,input,"Count words",Document.WORDS));
            steps.add(new Step(4,input,"Count nonblank lines",Document.LINES));
            steps.add(new Step(4,input,"Extract dates",Extra.DATES));
            steps.add(new Step(4,input,"Duplicate lines",Extra.DUPES));
        } else if(op==TIME) {
            size=2;
            steps.add(new Step(5,input,"Days between",Extra.DAYS));
            steps.add(new Step(5,input,"Weekdays",Extra.WORK));
            steps.add(new Step(5,input,"Due day",Extra.DUE));
        } else {
            if(op==BUDGET) {
                Matcher m=LIMIT.matcher(Engine.key(request));
                if(!m.matches()) throw new IllegalArgumentException("Enter a budget.");
                limit=new BigDecimal(m.group(1)).setScale(2);
                if(!Learned.valid(1,Engine.LEFT,2) || !Learned.valid(1,Engine.USED,2))
                    throw new IllegalArgumentException("Budget calculations unavailable.");
                if(limit.signum()<=0) throw new IllegalArgumentException("Budget must be positive.");
            }
            Extra all=new Extra(6,Extra.REPEAT,input,"Recurring");
            size=all.size;
            YearMonth month=all.latest();
            period=month.toString();
            String rows=all.rowsIn(month);
            steps.add(new Step(6,rows,"Category totals",Extra.TOTALS));
            steps.add(new Step(1,all.amountsIn(month),"Sum",1));
            steps.add(new Step(6,input,"Recurring",Extra.REPEAT));
        }
        if(!Learned.validExtra(domain,op,size)) throw new IllegalArgumentException("Unsupported report.");
    }

    String scope() {
        if(op==TEXT) return "Count words and nonblank lines, then list dates and duplicate lines. Includes excerpts.";
        if(op==TIME) return "Count days and weekdays before the deadline, then name its weekday. No events created.";
        return period+" only ("+steps.get(0).preview.size()+" entries) for category totals and net spending"
            +(limit==null?".":", balance and percent of "+limit+".")
            +" Check all "+size+" entries for possible repeats.";
    }

    String approve(int current,String data,String q) {
        if(limit!=null && (!Learned.valid(1,Engine.LEFT,2) || !Learned.valid(1,Engine.USED,2)))
            throw new IllegalStateException("Budget calculations unavailable.");
        if(current!=domain || !input.equals(data) || !request.equals(q) ||
            predict(current,q)!=op || !Learned.validExtra(domain,op,size))
            throw new IllegalStateException("Report changed. Review again.");
        List<String> results=new ArrayList<>();
        for(Step step:steps) results.add(step.run());
        if(op==TEXT) return results.get(0)+" words, "+results.get(1)+" nonblank lines\n\nDates\n"+results.get(2)
            +"\n\nDuplicate lines\n"+results.get(3);
        if(op==TIME) return input.trim().replaceAll("\\s+"," to ")+"\nDue "+results.get(2)
            +"\n"+results.get(0)+" days, "+results.get(1)+" weekdays before deadline";
        BigDecimal net=new BigDecimal(results.get(1));
        String balance=limit==null?"":"\nBudget "+limit+"  ·  "+Engine.percent(net,limit)+" used"
                +"\nBalance "+limit.subtract(net);
        return period+"  ·  Net "+net+balance+"\n\nCategories\n"+results.get(0)
                +"\n\nPossible repeats across months\n"+results.get(2);
    }
}
