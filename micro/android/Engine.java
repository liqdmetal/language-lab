package lab.pocket;

import java.util.Arrays;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

final class Engine {
    static final String[] NAMES = {"", "Total", "Average", "Links", "Buttons", "Enabled", "Disabled", "Words", "Nonblank lines", "Minimum", "Maximum", "Median", "Range (max - min)", "Budget left", "Budget used",
        "Matching lines", "Duplicate lines", "Dates", "Days between", "Weekdays", "Due day",
        "Category totals", "Possible repeats", "Weekly dates", "Spend report", "Budget report", "Deadline brief", "Text brief"};
    static final String[][] EXAMPLES = {{}, {"Sum", "Average", "Minimum", "Maximum", "Median", "Range", "Budget left", "Budget used"}, {"Count links", "Count buttons"},
        {"Count enabled controls", "Count disabled controls"}, {"Count words", "Count nonblank lines", "Duplicate lines", "Extract dates", "Text brief"},
        {"Days between", "Weekdays", "Due day", "Weekly dates", "Deadline brief"}, {"Category totals", "Recurring", "Spend report", "Budget report"}};
    static final int MIN=9, MAX=10, MEDIAN=11, RANGE=12, LEFT=13, USED=14;
    // Complete selection only. Never strip an unknown qualifier to make a phrase match.
    private static final String ITEMS="(?:amounts|values|figures|numbers|entries|transactions)";
    private static final Pattern WHOLE=Pattern.compile(
        "(?:(?:can|could) you )?(?:give me |show me |find |calculate |compute |what is |what's )?"
        +"(?:the )?(sum|grand total|total|(?:arithmetic )?(?:average|mean)|highest|greatest|largest|lowest|smallest|least)"
        +"(?: (?:value|number|figure|amount))?(?: (?:of|in|for) (?:the |this |these |my |all )?(?:column|selection|"+ITEMS+"))?"
        +"(?: please)?");
    private static final Pattern TOGETHER=Pattern.compile(
        "what do (?:all )?(?:these|the|my) "+ITEMS+" (?:come to|add up to)(?: altogether)?");
    private static final Pattern EACH=Pattern.compile(
        "how much per (?:item|entry|transaction|row) on average");
    private static final Pattern COMPARE=Pattern.compile(
        "which (?:value|number|figure|amount) is (?:the )?(highest|largest|greatest|lowest|smallest|least)");

    private static int wholeOperation(String phrase) {
        java.util.regex.Matcher match=WHOLE.matcher(phrase);
        if(!match.matches()) {
            match=COMPARE.matcher(phrase);
            if(!match.matches()) {
                if(TOGETHER.matcher(phrase).matches()) return 1;
                if(EACH.matcher(phrase).matches()) return 2;
                return 0;
            }
        }
        switch(match.group(1)) {
            case "sum": case "grand total": case "total": return 1;
            case "average": case "mean": case "arithmetic mean": case "arithmetic average": return 2;
            case "highest": case "largest": case "greatest": return MAX;
            case "lowest": case "smallest": case "least": return MIN;
            default: return 0;
        }
    }

    private static final Pattern STAT = Pattern.compile(
        "(?:(?:find|show|calculate|give me|what is|what's) )?(?:the )?"
        +"(minimum|min|lowest|smallest|maximum|max|highest|largest|median|range)"
        +"(?: value| number)?(?: (?:of|in) (?:these|the|my) (?:numbers|values))?");
    private static final Pattern SPACE = Pattern.compile("\\s+");
    static final Pattern NUMBER = Pattern.compile("-?[0-9]{1,9}(?:[.][0-9]{1,2})?");
    private static final Pattern ALLOWED = Pattern.compile("[a-z ']+[?.]?");
    private static final Set<String> COMMON = words("a all an are can could do for get give how i i'd is me my of on please tell that the these this there to what what's would you need like selected shown visible count many number tally see");
    private static final Set<String> SHEET = words("sheet spreadsheet csv rows figures numbers values sum average mean add up combined value total arithmetic calculate compute find");
    private static final Set<String> WEB = words("browser page webpage links hyperlinks buttons");
    private static final Set<String> PHONE = words("phone android controls enabled disabled active inactive");

    private static Set<String> words(String s) { return new HashSet<>(Arrays.asList(SPACE.split(s))); }

    static String key(String text) {
        String normalized=text.trim().toLowerCase(Locale.ROOT);
        if (normalized.indexOf("  ")<0 && normalized.indexOf('\t')<0 && normalized.indexOf('\n')<0)
            return normalized;
        return SPACE.matcher(normalized).replaceAll(" ");
    }

    static boolean teachable(String text) {
        String s=key(text);
        return s.matches("[a-z ]{2,40}") &&
            !Pattern.compile("\\b(click|tap|send|save|not|never|pay|enable|disable|delete|open|write|clear|and|or|then|except|sum|mean|average|total|links?|buttons?|enabled|disabled|active|inactive|words?|lines?|share|forward|post|email|copy|upload|download|publish|min|max|minimum|maximum|lowest|highest|smallest|largest|median|range|budget|spending|expenses|cancel|schedule|transfer|remind|find|extract|recurring|dates|deadline)\\b").matcher(s).find();
    }

    static int predict(int domain, String text) {
        if (domain < 1 || domain > 6 || text.length() > 256) return 0;
        int selected=primary(domain,text);
        if(selected!=0 || domain!=1) return selected;
        String phrase=key(text);
        if(phrase.endsWith("?") || phrase.endsWith(".")) phrase=phrase.substring(0,phrase.length()-1);
        if(phrase.startsWith("please ")) phrase=phrase.substring(7);
        return wholeOperation(phrase);
    }

    private static int primary(int domain,String text) {
        if(domain>=4) {
            int report=Report.predict(domain,text);
            if(report!=0) return report;
            int extra=Extra.predict(domain,text);
            return domain==4 && extra==0 ? Document.predict(text) : extra;
        }
        String s = key(text);
        if (s.endsWith(".") || s.endsWith("?")) s = s.substring(0, s.length()-1);
        if(s.startsWith("please ")) s=s.substring(7);
        if(domain==1) {
            switch(s) {
                case "budget left": case "budget remaining": case "how much is left in my budget":
                case "what's left in my budget": return LEFT;
                case "budget used": case "percent of budget used": case "what percent of my budget have i used":
                case "percentage of budget spent": return USED;
            }
            java.util.regex.Matcher match=STAT.matcher(s);
            if(match.matches()) {
                switch(match.group(1)) {
                    case "min": case "minimum": case "lowest": case "smallest": return MIN;
                    case "max": case "maximum": case "highest": case "largest": return MAX;
                    case "median": return MEDIAN;
                    case "range": return RANGE;
                }
            }
        }
        switch(s) {
            case "add these up": case "add them up": case "grand total":
            case "how much altogether": case "what do these add up to": case "add everything":
                if(domain==1) s="sum";
                break;
            case "find the average": case "mean value": case "average these": case "what is the average":
                if(domain==1) s="average";
                break;
            case "button count": if(domain==2) s="count buttons"; break;
            case "link count": if(domain==2) s="count links"; break;
            case "how many controls are on": case "how many are on":
                if(domain==3) s="count enabled controls";
                break;
            case "how many controls are off": case "how many are off":
                if(domain==3) s="count disabled controls";
                break;
        }
        if (!ALLOWED.matcher(s).matches()) return 0;
        Set<String> terms = words(s);
        Set<String> vocabulary = domain == 1 ? SHEET : domain == 2 ? WEB : PHONE;
        for (String t : terms) if (!COMMON.contains(t) && !vocabulary.contains(t)) return 0;
        if (domain != 1 && !(terms.contains("count") || terms.contains("tally") ||
                s.contains("how many") || s.contains("number of"))) return 0;
        if (domain == 1 && (terms.contains("count") || terms.contains("tally") ||
                terms.contains("many") || terms.contains("number"))) return 0;
        boolean left, right;
        if (domain == 1) {
            left = terms.contains("total") || terms.contains("sum") || s.contains("add up") || terms.contains("combined");
            right = terms.contains("mean") || terms.contains("average");
        } else if (domain == 2) {
            left = terms.contains("links") || terms.contains("hyperlinks");
            right = terms.contains("buttons");
        } else {
            left = terms.contains("enabled") || terms.contains("active");
            right = terms.contains("disabled") || terms.contains("inactive");
        }
        if (left == right) return 0;
        int label = Learned.predict(domain, terms);
        return label == 2 * domain - (left ? 1 : 0) ? label : 0;
    }

    static long[] parse(int domain, String data) {
        if (data.length() > 512 || data.trim().isEmpty()) throw new IllegalArgumentException("Enter 1 to 12 items.");
        String[] items = SPACE.split(data.trim().toLowerCase(Locale.ROOT));
        if (items.length > 12) throw new IllegalArgumentException("Use at most 12 items.");
        long[] values = new long[items.length];
        for (int i=0; i<items.length; i++) {
            String t = items[i];
            if (domain == 1 && NUMBER.matcher(t).matches()) {
                // Store all Numbers as hundredths. Never convert amounts through binary floats.
                values[i] = t.indexOf('.')<0 ? Long.parseLong(t)*100 : new BigDecimal(t).movePointRight(2).longValueExact();
                if (Math.abs(values[i]) > 17895697000L) throw new IllegalArgumentException("Use values within +/-178956970.");
            } else if (domain == 2 && (t.equals("link") || t.equals("button") || t.equals("other"))) {
                values[i] = t.equals("link") ? 1 : t.equals("button") ? 2 : 0;
            } else if (domain == 3 && (t.equals("on") || t.equals("off"))) {
                values[i] = t.equals("on") ? 1 : 2;
            } else throw new IllegalArgumentException("Check the input format above.");
        }
        return values;
    }

    static String percent(BigDecimal net,BigDecimal limit) {
        return net.movePointRight(2).divide(limit,2,RoundingMode.HALF_UP).toPlainString()+"%";
    }

    static final class Preview {
        final int domain, op;
        private final long[] values;
        private final boolean decimal;
        private final String document;
        private final Extra extra;
        String categoryValues() {return op==Extra.TOTALS?extra.categoryValues():null;}
        private final Report report;
        Preview(int domain, String data, String question) {
            this.domain = domain;
            decimal=domain==1 && data.indexOf('.')>=0;
            op = predict(domain, question);
            report=op>=Report.SPEND ? new Report(domain,op,data,question) : null;
            if(report!=null) {extra=null;document=null;values=null;return;}
            extra=op>=Extra.FIND ? new Extra(domain,op,data,question) : null;
            if(extra!=null) {document=null; values=null; return;}
            if(domain>4) throw new IllegalArgumentException("Choose a shortcut or teach a phrase.");
            document=domain==Document.DOMAIN ? data : null;
            if(document!=null) {
                values=null;
                if(data.isEmpty() || data.length()>Learned.MAX_TEXT)
                    throw new IllegalArgumentException("Use 1 to 32,768 text units.");
                if(!Learned.validText(domain,op,data.length()))
                    throw new IllegalArgumentException("Ask for words or nonblank lines.");
                return;
            }
            values = parse(domain, data);
            if ((op==LEFT || op==USED) && (values.length<2 || values[0]<=0))
                throw new IllegalArgumentException("Enter a positive budget first, then one or more expenses.");
            if (!Learned.valid(domain, op, values.length))
                throw new IllegalArgumentException("Try a shortcut or teach a new phrase.");
        }
        int size() { return report!=null ? report.size : extra!=null ? extra.size : document==null ? values.length : document.length(); }
        String scope() {
            if(report!=null) return report.scope();
            if(extra!=null) return extra.scope();
            if(document!=null) return op==Document.WORDS?"All text, split on whitespace":"All lines containing non-space text";
            if(op==LEFT || op==USED)
                return "Budget "+money(values[0])+" with "+(size()-1)+" expense entries. Negatives are refunds. "
                    +(op==USED?"Show percent spent.":"Subtract net spending.");
            return "Read all "+size()+" items in this selection";
        }
        private static String money(long cents) {
            return BigDecimal.valueOf(cents,2).toPlainString();
        }
        private String result(long cents,int divisor) {
            if(decimal && cents%divisor==0) return money(cents/divisor);
            long denominator=100L*divisor;
            if(cents%denominator==0) return Long.toString(cents/denominator);
            long a=Math.abs(cents), b=denominator;
            while(b!=0) { long remainder=a%b; a=b; b=remainder; }
            return (cents/a)+"/"+(denominator/a);
        }
        String approve(int current, String data, String question) {
            if(report!=null) return report.approve(current,data,question);
            if(extra!=null) return extra.approve(current,data,question);
            if(document!=null) {
                if(current!=domain || predict(current,question)!=op || !document.equals(data))
                    throw new IllegalStateException("Document changed. Review it again.");
                return Integer.toString(Document.count(document,op));
            }
            if (current != domain || predict(current, question) != op ||
                decimal!=(current==1 && data.indexOf('.')>=0) || !Arrays.equals(values, parse(current, data)) || !Learned.valid(domain, op, size()))
                throw new IllegalStateException("The input changed. Review it again.");
            if(op==LEFT || op==USED) {
                long spent=0;
                for(int i=1;i<size();i++) spent+=values[i];
                if(op==LEFT) return money(values[0]-spent);
                return percent(BigDecimal.valueOf(spent),BigDecimal.valueOf(values[0]));
            }
            if(op>=MIN && op<=RANGE) {
                long[] sorted=values.clone();
                Arrays.sort(sorted);
                int last=sorted.length-1;
                if(op==MIN) return result(sorted[0],1);
                if(op==MAX) return result(sorted[last],1);
                if(op==RANGE) return result(sorted[last]-sorted[0],1);
                return result(sorted[last/2]+sorted[sorted.length/2],2);
            }
            long total=0;
            for(long v:values) total+=domain==1 ? v : (v==(op%2==1 ? 1 : 2) ? 1 : 0);
            return domain==1 ? result(total,op==2?size():1) : Long.toString(total);
        }
    }
}
