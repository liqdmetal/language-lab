package lab.pocket;

import java.io.*;
import java.util.*;
import java.util.regex.Pattern;

/** Two independently fitted voters per mode. Their only output is a shortcut suggestion. */
final class Ensemble {
    private static final Set<String> STOP=new HashSet<>(Arrays.asList(ExpertData.STOP.split(" ")));
    private static final Pattern BLOCK=Pattern.compile("\\b(no|not|never|only|except|with|without|exclude|excluding|and|or|then|first|last|hidden|send|email|delete|share|pay|post|save|cancel|transfer|upload|remove|change|disable|enable|open|copy|export|click|tap|turn|forward|ignore|instead|after|before|just|unique)\\b");
    private static final Pattern UNSUPPORTED_UNITS=Pattern.compile("\\b(seconds?|minutes?|hours?|fortnights?|weekends?|holidays?|characters?|letters?)\\b");
    private static final Pattern REPEATS=Pattern.compile("\\b(duplicates?|repeated|repeating|repeats?)\\b");
    private static final Pattern WORDS=Pattern.compile("\\bwords?\\b");
    private static final Ensemble[] modes=new Ensemble[7];
    private final String[] names;
    private final Map<String,byte[]> tokens,grams;

    private Ensemble(String payload) throws IOException {
        try(DataInputStream in=new DataInputStream(new java.util.zip.InflaterInputStream(
                new ByteArrayInputStream(Base64.getDecoder().decode(payload))))) {
            names=new String[in.readUnsignedByte()];
            for(int i=0;i<names.length;i++) names[i]=read(in);
            tokens=table(in); grams=table(in);
            if(in.read()!=-1)throw new IOException("trailing model bytes");
        }
    }
    private static String read(DataInputStream in) throws IOException {
        byte[] b=new byte[in.readUnsignedByte()]; in.readFully(b);
        return new String(b,java.nio.charset.StandardCharsets.US_ASCII);
    }
    private Map<String,byte[]> table(DataInputStream in) throws IOException {
        Map<String,byte[]> result=new HashMap<>();
        for(int n=in.readUnsignedShort();n>0;n--) {
            String key=read(in);
            byte[] row=new byte[names.length]; in.readFully(row); result.put(key,row);
        }
        return result;
    }
    private int vote(Set<String> keys,Map<String,byte[]> table,int cutoff) {
        int[] scores=new int[names.length];
        for(String k:keys) {
            byte[] row=table.get(k);
            if(row==null) return 0;
            for(int i=0;i<row.length;i++) scores[i]+=row[i];
        }
        int top=0;
        for(int i=1;i<scores.length;i++) if(scores[i]>scores[top]) top=i;
        for(int i=0;i<scores.length;i++)
            if(i!=top && scores[top]-scores[i]<cutoff*Math.max(3,keys.size())) return 0;
        return top;
    }
    private String predict(String s,int cutoff) {
        Set<String> words=new HashSet<>(Arrays.asList(s.split(" ")));
        words.removeAll(STOP);
        int label=vote(words,tokens,cutoff);
        if(label==0) return null;
        Set<String> chars=new HashSet<>();
        for(String word:words) {
            String p="^"+word+"$";
            for(int i=0;i+3<=p.length();i++) chars.add(p.substring(i,i+3));
        }
        return vote(chars,grams,cutoff)==label ? names[label] : null;
    }
    static boolean blocked(String q) {
        return BLOCK.matcher(q).find() || (WORDS.matcher(q).find() && REPEATS.matcher(q).find());
    }
    // A margin alone is insufficient for domains with sparse grouped validation.
    static boolean strong(int d,String query,int candidate) {
        if(candidate<0 || index(d,query,ExpertData.STRONG[d])!=candidate)return false;
        return ExpertData.SUPPORT[d]>=5 || ("+"+Engine.EXAMPLES[d][candidate]).equals(Concepts.vote(query));
    }
    static boolean informative(String query) {
        Set<String> words=new HashSet<>(Arrays.asList(query.split(" ")));
        words.removeAll(STOP);
        return words.size()>=2;
    }
    static int index(int d,String query) {return index(d,query,1);}
    static synchronized int index(int d,String query,int cutoff) {
        if(d<1 || d>6 || query.length()>96) return -1;
        String s=Engine.key(query).replaceFirst("[?.]$","");
        if(!s.matches("[a-z ]{3,96}") || blocked(s) || UNSUPPORTED_UNITS.matcher(s).find()) return -1;
        if(modes[d]==null) try {modes[d]=new Ensemble(ExpertData.MODELS[d-1]);}
        catch(IOException e) {throw new IllegalStateException(e);}
        String name=modes[d].predict(s,cutoff);
        if(name==null) return -1;
        return Arrays.asList(Engine.EXAMPLES[d]).indexOf(name);
    }
}
