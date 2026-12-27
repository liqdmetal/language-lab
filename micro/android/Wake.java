package lab.pocket;

import android.content.Intent;
import android.content.ComponentName;
import android.os.*;
import android.speech.*;
import java.util.*;
import java.util.regex.*;

/** Short, user-armed, foreground-only recognition. A provider is used only after an explicit selection. */
final class Wake implements RecognitionListener {
    private final Console host;
    private final Handler main=new Handler(Looper.getMainLooper());
    private SpeechRecognizer recognizer;
    private boolean armed;
    private int attempts;
    private static final Pattern PREFIX=Pattern.compile("(?i)^hey pocket[,.!?]*(?:\\s+(.+))?$");
    static String command(String text) {
        if(text==null || text.length()>280)return null;
        Matcher m=PREFIX.matcher(text.trim());
        return !m.matches()?null:m.group(1)==null?"":m.group(1).trim();
    }
    Wake(Console host) {this.host=host;}
    void start(ComponentName provider) {
        try {
            recognizer=provider==null?SpeechRecognizer.createOnDeviceSpeechRecognizer(host)
                :SpeechRecognizer.createSpeechRecognizer(host,provider);
            recognizer.setRecognitionListener(this);
            main.postDelayed(()->end("Hands-free session ended."),120000);
            begin();
        } catch(RuntimeException error) {end("Speech service unavailable. Tap Talk instead.");}
    }
    private void begin() {
        if(recognizer==null)return;
        if(++attempts>8 || !host.hasWindowFocus()) {end("Hands-free session ended.");return;}
        try {
            recognizer.startListening(new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE,"en-US").putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE,true));
        } catch(RuntimeException error) {end("Speech service unavailable. Tap Talk instead.");}
    }
    void stop() {
        main.removeCallbacksAndMessages(null);
        SpeechRecognizer r=recognizer;recognizer=null;
        if(r!=null) {r.cancel();r.destroy();}
    }
    private void end(String message) {stop();host.wakeEnded(message,null);}
    @Override public void onResults(Bundle result) {
        if(recognizer==null)return;
        ArrayList<String> words=result==null?null:result.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
        String first=words==null || words.isEmpty()?null:words.get(0);
        String text=armed?first:command(first);
        if(text!=null && !text.trim().isEmpty() && text.length()<=256) {
            stop();host.wakeEnded(null,text);return;
        }
        if(text!=null && text.isEmpty()) {armed=true;host.wakePrompt();}
        main.postDelayed(this::begin,350);
    }
    @Override public void onError(int code) {
        if(recognizer==null)return;
        if(!armed && (code==SpeechRecognizer.ERROR_NO_MATCH || code==SpeechRecognizer.ERROR_SPEECH_TIMEOUT))
            main.postDelayed(this::begin,500);
        else end("I couldn't hear a command. Tap Talk to try again.");
    }
    @Override public void onReadyForSpeech(Bundle b) {}
    @Override public void onBeginningOfSpeech() {}
    @Override public void onRmsChanged(float rms) {}
    @Override public void onBufferReceived(byte[] data) {}
    @Override public void onEndOfSpeech() {}
    @Override public void onPartialResults(Bundle b) {}
    @Override public void onEvent(int code,Bundle b) {}
}
