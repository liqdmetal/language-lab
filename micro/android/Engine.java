package lab.pocket;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

final class Engine {
    static final String[] NAMES = {"", "Total", "Average", "Links", "Buttons", "Enabled", "Disabled", "Words", "Nonblank lines", "Minimum", "Maximum", "Median", "Range (max - min)"};
    static final String[][] EXAMPLES = {{}, {"Sum", "Average", "Minimum", "Maximum", "Median", "Range"}, {"Count links", "Count buttons"},
        {"Count enabled controls", "Count disabled controls"}, {"Count words", "Count nonblank lines"}};
    static final int MIN=9, MAX=10, MEDIAN=11, RANGE=12;
    private static final Pattern STAT = Pattern.compile(
        "(?:(?:find|show|calculate|give me|what is|what's) )?(?:the )?"
        +"(minimum|min|lowest|smallest|maximum|max|highest|largest|median|range)"
        +"(?: value| number)?(?: (?:of|in) (?:these|the|my) (?:numbers|values))?");
    private static final Pattern SPACE = Pattern.compile("\\s+");
    private static final Pattern NUMBER = Pattern.compile("-?[0-9]{1,9}");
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
            !Pattern.compile("\\b(click|tap|send|save|not|never|pay|enable|disable|delete|open|write|clear|and|or|then|except|sum|mean|average|total|links?|buttons?|enabled|disabled|active|inactive|words?|lines?|share|forward|post|email|copy|upload|download|publish|min|max|minimum|maximum|lowest|highest|smallest|largest|median|range)\\b").matcher(s).find();
    }

    static int predict(int domain, String text) {
        if (domain < 1 || domain > 4 || text.length() > 256) return 0;
        if(domain==Document.DOMAIN) return Document.predict(text);
        String s = key(text);
        if (s.endsWith(".") || s.endsWith("?")) s = s.substring(0, s.length()-1);
        if(s.startsWith("please ")) s=s.substring(7);
        if(domain==1) {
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

    static int[] parse(int domain, String data) {
        if (data.length() > 512 || data.trim().isEmpty()) throw new IllegalArgumentException("Enter 1 to 12 items.");
        String[] items = SPACE.split(data.trim().toLowerCase(Locale.ROOT));
        if (items.length > 12) throw new IllegalArgumentException("Use at most 12 items.");
        int[] values = new int[items.length];
        for (int i=0; i<items.length; i++) {
            String t = items[i];
            if (domain == 1 && NUMBER.matcher(t).matches()) {
                values[i] = Integer.parseInt(t);
                if (Math.abs(values[i]) > Integer.MAX_VALUE/12) throw new IllegalArgumentException("Use smaller whole numbers.");
            } else if (domain == 2 && (t.equals("link") || t.equals("button") || t.equals("other"))) {
                values[i] = t.equals("link") ? 1 : t.equals("button") ? 2 : 0;
            } else if (domain == 3 && (t.equals("on") || t.equals("off"))) {
                values[i] = t.equals("on") ? 1 : 2;
            } else throw new IllegalArgumentException("Check the input format above.");
        }
        return values;
    }

    static final class Preview {
        final int domain, op;
        private final int[] values;
        private final String document;
        Preview(int domain, String data, String question) {
            this.domain = domain;
            op = predict(domain, question);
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
            if (!Learned.valid(domain, op, values.length))
                throw new IllegalArgumentException("Try a shortcut or teach a new phrase.");
        }
        int size() { return document==null ? values.length : document.length(); }
        String approve(int current, String data, String question) {
            if(document!=null) {
                if(current!=domain || predict(current,question)!=op || !document.equals(data))
                    throw new IllegalStateException("Document changed. Review it again.");
                return Integer.toString(Document.count(document,op));
            }
            if (current != domain || predict(current, question) != op ||
                !Arrays.equals(values, parse(current, data)) || !Learned.valid(domain, op, size()))
                throw new IllegalStateException("The input changed. Review it again.");
            if(op>=MIN && op<=RANGE) {
                int[] sorted=values.clone();
                Arrays.sort(sorted);
                int last=sorted.length-1;
                if(op==MIN) return Integer.toString(sorted[0]);
                if(op==MAX) return Integer.toString(sorted[last]);
                if(op==RANGE) return Integer.toString(sorted[last]-sorted[0]);
                int pair=sorted[last/2]+sorted[sorted.length/2];
                return pair%2==0 ? Integer.toString(pair/2) : pair+"/2";
            }
            int total = 0;
            for (int v : values) total += domain == 1 ? v : (v == (op % 2 == 1 ? 1 : 2) ? 1 : 0);
            if (op != 2 || total % size() == 0) return Integer.toString(op == 2 ? total / size() : total);
            int a = Math.abs(total), b = size();
            while (b != 0) { int r = a % b; a = b; b = r; }
            return (total/a) + "/" + (size()/a);
        }
    }
}
