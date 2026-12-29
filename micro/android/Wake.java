package lab.pocket;

import android.content.Intent;
import android.content.ComponentName;
import android.content.Context;
import android.content.ServiceConnection;
import android.app.Activity;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import android.os.*;
import android.speech.*;
import java.util.*;
import java.util.regex.*;

/** Short, user-armed, foreground-only recognition. Only the local recognition component is allowed. */
final class Wake implements RecognitionListener {
    private final Activity host;
    private final BiConsumer<String,String> done;
    private final Consumer<Boolean> prompt;
    private final boolean single;
    private final VoiceReview review;
    private final Handler main=new Handler(Looper.getMainLooper());
    private SpeechRecognizer recognizer;
    // The framework brokers SpeechRecognizer through system_server. A direct
    // foreground binding lets DarkPocket Voice see this caller for its permission
    // check. Only SpeechRecognizer starts audio capture.
    private boolean bound;
    private final ServiceConnection connection=new ServiceConnection() {
        @Override public void onServiceConnected(ComponentName name,IBinder service) {
            if(bound && recognizer==null)connect();
        }
        @Override public void onServiceDisconnected(ComponentName name) {
            if(bound)end("Voice service disconnected.");
        }
        @Override public void onNullBinding(ComponentName name) {onServiceDisconnected(name);}
        @Override public void onBindingDied(ComponentName name) {onServiceDisconnected(name);}
    };
    private boolean armed;
    private int attempts;
    private static final Pattern PREFIX=Pattern.compile("(?i)^hey (?:dark *)?pocket[,.!?]*(?:\\s+(.+))?$");
    static String command(String text) {
        if(text==null || text.length()>280)return null;
        Matcher m=PREFIX.matcher(text.trim());
        return !m.matches()?null:m.group(1)==null?"":m.group(1).trim();
    }
    Wake(Activity host,boolean single,VoiceReview review,Consumer<Boolean> prompt,BiConsumer<String,String> done) {
        this.host=host;this.single=single;this.review=review;this.prompt=prompt;this.done=done;
        armed=single;
    }
    void start() {
        try {
            if(!LocalVoice.input(host)) {end("DarkPocket Voice unavailable. Type instead.");return;}
            if(!LocalVoice.microphone(host)) {end("DarkPocket Voice needs microphone access. Enable it in its app settings or type instead.");return;}
            Intent local=new Intent(RecognitionService.SERVICE_INTERFACE).setComponent(LocalVoice.MIC);
            // While this activity is visible the approved service also needs
            // foreground eligibility for its own while-in-use mic permission.
            int flags=Context.BIND_AUTO_CREATE;
            if(Build.VERSION.SDK_INT>=30)flags|=Context.BIND_INCLUDE_CAPABILITIES;
            bound=host.bindService(local,connection,flags);
            if(!bound) {end("DarkPocket Voice is unavailable. Type instead.");return;}
            main.postDelayed(()->end("Listening ended."),single?30000:120000);
        } catch(RuntimeException error) {end("Speech service unavailable. Type instead.");}
    }
    private void connect() {
        try {
            recognizer=SpeechRecognizer.createSpeechRecognizer(host,LocalVoice.MIC);
            recognizer.setRecognitionListener(this);
            begin();
        } catch(RuntimeException error) {end("Speech service unavailable. Type instead.");}
    }
    private void begin() {
        if(recognizer==null)return;
        if(!LocalVoice.input(host) || !LocalVoice.microphone(host) || ++attempts>8 || !host.hasWindowFocus()) {end("Hands-free session ended.");return;}
        try {
            Intent request=new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE,"en-US").putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE,true);
            // DarkPocket Voice beta28 can decline exact refusals without Whisper.
            // Older providers ignore review and keep their English second pass.
            if(review!=null)request.putExtra("org.darkdroid.voice.review",true)
                .putExtra("org.darkdroid.voice.refine",true)
                .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS,true);
            recognizer.startListening(request);
        } catch(RuntimeException error) {end("Speech service unavailable. Type instead.");}
    }
    void stop() {
        main.removeCallbacksAndMessages(null);
        SpeechRecognizer r=recognizer;recognizer=null;
        if(r!=null) {r.cancel();r.destroy();}
        if(bound) {bound=false;host.unbindService(connection);}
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
        if(text!=null && text.isEmpty()) {armed=true;}
        main.postDelayed(this::begin,350);
    }
    @Override public void onError(int code) {
        if(recognizer==null)return;
        if(code==SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
            end("Check microphone access for DarkPocket and DarkPocket Voice.");return;
        }
        if(!armed && (code==SpeechRecognizer.ERROR_NO_MATCH || code==SpeechRecognizer.ERROR_SPEECH_TIMEOUT))
            main.postDelayed(this::begin,500);
        else end("I couldn't hear a command. Tap Talk to try again.");
    }
    @Override public void onReadyForSpeech(Bundle b) {
        if(recognizer!=null)prompt.accept(armed);
    }
    @Override public void onBeginningOfSpeech() {}
    @Override public void onRmsChanged(float rms) {}
    @Override public void onBufferReceived(byte[] data) {}
    @Override public void onEndOfSpeech() {}
    @Override public void onPartialResults(Bundle b) {
        if(recognizer==null || review==null || b==null)return;
        ArrayList<String> words=b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
        if(words!=null && !words.isEmpty())review.partial(words.get(0));
    }
    @Override public void onEvent(int code,Bundle b) {}
}
