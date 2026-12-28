package lab.pocket;

import android.content.Intent;
import android.app.Activity;
import java.util.function.BiConsumer;
import android.os.*;
import android.speech.*;
import java.util.*;
import java.util.regex.*;

/** Short, user-armed, foreground-only recognition. Only the local recognition component is allowed. */
final class Wake implements RecognitionListener {
    private final Activity host;
    private final BiConsumer<String,String> done;
    private final Runnable prompt;
    private final boolean single;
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
    Wake(Activity host,boolean single,Runnable prompt,BiConsumer<String,String> done) {
        this.host=host;this.single=single;this.prompt=prompt;this.done=done;
        armed=single;
    }
    void start() {
        try {
            if(!LocalVoice.input(host)) {end("Offline DarkDroid voice unavailable. Type instead.");return;}
            if(!LocalVoice.microphone(host)) {end("DarkDroid needs microphone access. Enable it in its app settings or type instead.");return;}
            recognizer=SpeechRecognizer.createSpeechRecognizer(host,LocalVoice.MIC);
            recognizer.setRecognitionListener(this);
            main.postDelayed(()->end("Listening ended."),single?30000:120000);
            begin();
        } catch(RuntimeException error) {end("Speech service unavailable. Type instead.");}
    }
    private void begin() {
        if(recognizer==null)return;
        if(!LocalVoice.input(host) || !LocalVoice.microphone(host) || ++attempts>8 || !host.hasWindowFocus()) {end("Hands-free session ended.");return;}
        try {
            recognizer.startListening(new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE,"en-US").putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE,true));
        } catch(RuntimeException error) {end("Speech service unavailable. Type instead.");}
    }
    void stop() {
        main.removeCallbacksAndMessages(null);
        SpeechRecognizer r=recognizer;recognizer=null;
        if(r!=null) {r.cancel();r.destroy();}
    }
    private void end(String message) {stop();done.accept(message,null);}
    @Override public void onResults(Bundle result) {
        if(recognizer==null)return;
        ArrayList<String> words=result==null?null:result.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
        String first=words==null || words.isEmpty()?null:words.get(0);
        String text=armed?first:command(first);
        if(text!=null && !text.trim().isEmpty() && text.length()<=256) {
            stop();done.accept(null,text);return;
        }
        if(single) {end("No short command heard. Try again or type.");return;}
        if(text!=null && text.isEmpty()) {armed=true;prompt.run();}
        main.postDelayed(this::begin,350);
    }
    @Override public void onError(int code) {
        if(recognizer==null)return;
        if(code==SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
            end("Check microphone access for Pocket Lab and DarkDroid.");return;
        }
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
