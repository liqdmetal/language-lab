package lab.pocket;

import java.math.BigDecimal;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.regex.*;

/** Read-only operations on an immutable selection. Never reads a clock or calendar. */
final class Extra {
    static final int FIND=15, DUPES=16, DATES=17, DAYS=18, WORK=19, DUE=20, TOTALS=21, REPEAT=22, WEEKLY=23;
    private static final Pattern DATE=Pattern.compile("(?<![0-9])[0-9]{4}-[0-9]{2}-[0-9]{2}(?![0-9])");
    private static final Pattern BREAK=Pattern.compile("\\r\\n|[\\r\\n\\u0085\\u2028\\u2029]");
    private static final Pattern SEARCH=Pattern.compile("(?i)find: *([^\\r\\n]{1,64})");
    final int domain,op,size;
    final String data,request;
    private final List<LocalDate> dates=new ArrayList<>();
    private final List<String> labels=new ArrayList<>();
    private final List<BigDecimal> amounts=new ArrayList<>();

    static int predict(int domain,String q) {
        if(domain==4 && SEARCH.matcher(q.trim()).matches()) return FIND;
        String s=Engine.key(q);
        if(s.endsWith("?") || s.endsWith(".")) s=s.substring(0,s.length()-1);
        if(s.startsWith("please ")) s=s.substring(7);
        if(domain==4) {
            if(s.equals("duplicate lines") || s.equals("find duplicate lines")) return DUPES;
            if(s.equals("extract dates") || s.equals("list dates")) return DATES;
        } else if(domain==5) {
            if(s.equals("days between") || s.equals("days until deadline") || s.equals("how many days between these dates")) return DAYS;
            if(s.equals("weekdays") || s.equals("count weekdays")) return WORK;
            if(s.equals("weekly dates") || s.equals("list weekly dates")) return WEEKLY;
            if(s.equals("due day") || s.equals("what day is the deadline")) return DUE;
        } else if(domain==6) {
            if(s.equals("category totals") || s.equals("spending by category") || s.equals("total by category")) return TOTALS;
            if(s.equals("recurring") || s.equals("recurring charges") || s.equals("find monthly charges")) return REPEAT;
        }
        return 0;
    }

    private static LocalDate date(String s) {
        if(!DATE.matcher(s).matches() || s.startsWith("0000")) throw new IllegalArgumentException("Use YYYY-MM-DD.");
        try {return LocalDate.parse(s);}
        catch(DateTimeException bad) {throw new IllegalArgumentException("Check the calendar date.");}
    }

    Extra(int domain,int op,String data,String request) {
        this.domain=domain; this.op=op; this.data=data; this.request=request;
        if(data.isEmpty() || data.length()>(domain==4?Learned.MAX_TEXT:2048))
            throw new IllegalArgumentException("Check the length of your selection.");
        if(domain==4) size=data.length();
        else if(domain==5) {
            String[] parts=data.trim().split("\\s+");
            if(parts.length!=2) throw new IllegalArgumentException("Enter a start date and deadline.");
            for(String part:parts) dates.add(date(part));
            if(dates.get(1).isBefore(dates.get(0))) throw new IllegalArgumentException("Deadline precedes start.");
            if(op==WEEKLY && ChronoUnit.DAYS.between(dates.get(0),dates.get(1))>=140)
                throw new IllegalArgumentException("Use a shorter interval for up to 20 weekly dates.");
            size=2;
        } else {
            String[] rows=BREAK.split(data.trim());
            if(rows.length>12) throw new IllegalArgumentException("Use at most 12 expenses.");
            for(String row:rows) {
                String[] parts=row.trim().split("\\s+",3);
                if(parts.length!=3 || !Engine.NUMBER.matcher(parts[1]).matches() ||
                        !parts[2].matches("[\\p{L}0-9][\\p{L}0-9 _-]{0,31}"))
                    throw new IllegalArgumentException("Use YYYY-MM-DD amount category on each line.");
                dates.add(date(parts[0]));
                amounts.add(new BigDecimal(parts[1]).setScale(2));
                labels.add(parts[2].toLowerCase(Locale.ROOT));
            }
            size=rows.length;
        }
        if(!Learned.validExtra(domain,op,size)) throw new IllegalArgumentException("Check your selection.");
    }

    YearMonth latest() {return YearMonth.from(Collections.max(dates));}

    String rowsIn(YearMonth month) {
        List<String> rows=new ArrayList<>();
        for(int i=0;i<size;i++) if(YearMonth.from(dates.get(i)).equals(month))
            rows.add(dates.get(i)+" "+amounts.get(i)+" "+labels.get(i));
        return String.join("\n",rows);
    }

    String amountsIn(YearMonth month) {
        List<String> values=new ArrayList<>();
        for(int i=0;i<size;i++) if(YearMonth.from(dates.get(i)).equals(month))
            values.add(amounts.get(i).toPlainString());
        return String.join(" ",values);
    }

    private Map<String,BigDecimal> categoryTotals() {
        Map<String,BigDecimal> totals=new LinkedHashMap<>();
        for(int i=0;i<size;i++)totals.merge(labels.get(i),amounts.get(i),BigDecimal::add);
        return totals;
    }

    String categoryValues() {
        if(op!=TOTALS)throw new IllegalArgumentException("Run category totals first.");
        List<String> values=new ArrayList<>();
        for(BigDecimal total:categoryTotals().values())values.add(total.toPlainString());
        return String.join(" ",values);
    }

    String scope() {
        switch(op) {
            case FIND:return "Show lines containing "+needle()+" (ignore case).";
            case DUPES:return "Show repeated nonblank lines once, ignoring outer spaces.";
            case DATES:return "List valid YYYY-MM-DD dates in order.";
            case DAYS:return "Calendar days from start up to the deadline, excluding it.";
            case WORK:return "Monday to Friday, excluding deadline. Holidays count.";
            case WEEKLY:return "Every 7 days from start through deadline. No events will be created.";
            case DUE:return "Weekday of "+dates.get(1)+". No event will be created.";
            case TOTALS:return "Sum "+size+" entries by category. Negatives are refunds.";
            default:return "Flag equal positive amounts in the same category in consecutive months.";
        }
    }

    private String needle() {return request.trim().substring(5).trim();}

    String approve(int current,String input,String question) {
        if(current!=domain || !input.equals(data) || !question.equals(request) ||
           Engine.predict(current,question)!=op || !Learned.validExtra(domain,op,size))
            throw new IllegalStateException("Selection changed. Review again.");
        if(domain==4) return textResult();
        if(domain==5) {
            LocalDate start=dates.get(0),end=dates.get(1);
            if(op==DUE) return end.getDayOfWeek().getDisplayName(java.time.format.TextStyle.FULL,Locale.ENGLISH);
            long days=ChronoUnit.DAYS.between(start,end);
            if(op==WEEKLY) {
                List<String> weekly=new ArrayList<>();
                for(int i=0;i<=days;i+=7) weekly.add(start.plusDays(i).toString());
                return String.join("\n",weekly);
            }
            if(op==DAYS) return Long.toString(days);
            long weekdays=days/7*5;
            for(int i=0;i<days%7;i++) if(start.plusDays(i).getDayOfWeek().getValue()<=5) weekdays++;
            return Long.toString(weekdays);
        }
        List<String> out=new ArrayList<>();
        if(op==TOTALS) {
            categoryTotals().forEach((k,v)->out.add(k+" "+v));
            return String.join("\n",out);
        }
        Map<String,Set<YearMonth>> months=new LinkedHashMap<>();
        for(int i=0;i<size;i++) {
            String label=labels.get(i);
            BigDecimal amount=amounts.get(i);
            if(amount.signum()>0) months.computeIfAbsent(label+" "+amount,k->new HashSet<>()).add(YearMonth.from(dates.get(i)));
        }
        months.forEach((k,set)->{
            for(YearMonth m:set) if(set.contains(m.plusMonths(1))) {out.add(k);break;}
        });
        return out.isEmpty()?"No consecutive matches":String.join("\n",out);
    }

    private String textResult() {
        List<String> out=new ArrayList<>();
        if(op==DATES) {
            Matcher m=DATE.matcher(data);
            while(m.find()) {
                try {out.add(date(m.group()).toString());} catch(IllegalArgumentException invalid) {continue;}
                if(out.size()>20) break;
            }
        } else {
            Set<String> seen=new HashSet<>(),reported=new HashSet<>();
            String term=op==FIND ? needle().toLowerCase(Locale.ROOT) : "";
            for(String line:BREAK.split(data)) {
                String key=line.trim();
                if(op==FIND ? line.toLowerCase(Locale.ROOT).contains(term) :
                    !key.isEmpty() && !seen.add(key) && reported.add(key)) out.add(op==FIND?line:key);
                if(out.size()>20) break;
            }
        }
        if(out.isEmpty()) return "No matches";
        if(out.size()>20 || String.join("\n",out).length()>1200)
            return "Too many results. Narrow the input.";
        return String.join("\n",out);
    }
}
