package lab.pocket;

import java.io.IOException;
import java.io.InputStream;
import java.util.regex.Pattern;

/** Counts are whole-document reads only. Text is never treated as a request. */
final class Document {
    static final int DOMAIN=4, WORDS=7, LINES=8;
    private static final Pattern QUESTION=Pattern.compile(
        "(?:please )?(?:count (?:the )?|how many |what is the number of )"
        +"(words|(?:nonblank|non-blank|nonempty|non-empty) lines)"
        +"(?: are there)?(?: in (?:this|the) (?:document|text))?[?.]?");

    static int predict(String request) {
        String phrase=Engine.key(request);
        if (phrase.equals("word count")) return WORDS;
        if (phrase.equals("nonblank line count")) return LINES;
        java.util.regex.Matcher match=QUESTION.matcher(phrase);
        return !match.matches()?0:match.group(1).equals("words")?WORDS:LINES;
    }

    static String read(InputStream stream) throws IOException {
        String text=ImportData.utf8(ImportData.read(stream,4*Learned.MAX_TEXT+3));
        if(text.isEmpty() || text.length()>Learned.MAX_TEXT)
            throw new IllegalArgumentException("Choose a shorter nonempty text file.");
        return text;
    }

    static int count(String text,int op) {
        if(!Learned.validText(DOMAIN,op,text.length())) throw new IllegalArgumentException();
        boolean inside=false;
        int result=0;
        for(int i=0;i<text.length();i++) {
            char c=text.charAt(i);
            if(c=='\r'||c=='\n'||c=='\u2028'||c=='\u2029'||c=='\u0085') {
                inside=false;
            } else if (Character.isWhitespace(c)||Character.isSpaceChar(c)) {
                if(op==WORDS) inside=false;
            } else if(!inside) {
                result++;
                inside=true;
            }
        }
        return result;
    }
}
