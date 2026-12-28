package lab.pocket;

import java.util.Locale;

/** Interprets a single pending yes/no review. No partial may approve an action. */
final class VoiceReview {
    private boolean veto;

    private static String words(String text) {
        if(text==null || text.length()>280)return "";
        return text.trim().toLowerCase(Locale.ROOT).replace('\u2019','\'')
            .replaceAll("\\s+"," ").replaceFirst("[.!]+$","").trim();
    }

    void partial(String text) {
        // Keep a veto bit only. A later edit cannot erase an earlier negation.
        String q=words(text);
        if(q.matches(".*\\b(no|not|never|stop|cancel|don't|dont|wait|neither|nope|hold|cannot|can't)\\b.*"))
            veto=true;
    }

    String decide(String text) {
        String q=words(text);
        if(q.matches("no|no thanks|no thank you|nope|stop|never mind|nevermind|cancel( that| it| please)?|please cancel|do not (confirm|run|do it)|don't (confirm|run|do it)"))
            return "cancel";
        if(!veto && q.matches("confirm|yes|run"))return q;
        return null;
    }
}
