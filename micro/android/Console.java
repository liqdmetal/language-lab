package lab.pocket;

import android.app.*;
import android.content.*;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.speech.RecognizerIntent;
import android.speech.tts.TextToSpeech;
import android.text.*;
import android.view.*;
import android.view.inputmethod.*;
import android.widget.*;
import java.util.*;

public final class Console extends Activity {
    private static final int BG=0xff101919, INK=0xffecf5ef, DIM=0xffa5bab2, GREEN=0xffadf3bd, PANEL=0xff1d2c2a;
    private final Shell shell=new Shell();
    private LinearLayout history;
    private ScrollView scroll;
    private EditText entry;
    private TextView send,replyToggle,context;
    private TextToSpeech speech;
    private boolean spoken,ready,voiceConsent;
    private int generation,voiceGeneration=-1;
    private String lastReply="",export="";
    private SharedPreferences shortcuts,memories;
    private AlertDialog pendingMemory;
    private Memory exportSource;
    private void memory(String raw) {
        shell.clear();
        lastReply="";
        controls();
        if(speech!=null)speech.stop();
        line("> memory",GREEN);
        try {
            Memory m=Memory.parse(raw,memories.getAll());
            AlertDialog.Builder review=new AlertDialog.Builder(this).setTitle("Personal memory")
                .setMessage(m.preview);
            if(m.kind==Memory.Kind.VIEW)review.setPositiveButton("Close",null);
            else review.setNegativeButton("Cancel",null)
                .setPositiveButton(m.kind==Memory.Kind.RUN?"Run":m.kind==Memory.Kind.DELETE?"Forget":"Save",
                    (d,i)->approveMemory(m));
            AlertDialog dialog=review.create();
            dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
            pendingMemory=dialog;
            dialog.show();
        } catch(IllegalArgumentException e) {line(e.getMessage(),DIM);}
    }
    private void approveMemory(Memory m) {
        try {
            if(m.kind==Memory.Kind.RUN) {
                String answer=m.compute(memories.getAll());
                Owner next=m.next();
                line(answer,INK);
                if(next==null) {lastReply=answer;say(answer);}
                else ownerReview(next,m);
                return;
            }
            m.check(memories.getAll());
            SharedPreferences.Editor edit=memories.edit();
            if(m.kind==Memory.Kind.DELETE) {
                edit.remove(m.name);
                history.removeAllViews();
            } else edit.putString(m.name,m.value);
            edit.apply();
            reply(m.kind==Memory.Kind.DELETE?"Memory forgotten.":"Memory saved on this device.");
        } catch(IllegalArgumentException e) {line(e.getMessage(),DIM);}
    }
    private void handoff(Owner action) {
        Intent i;
        switch(action.kind) {
            case TEACH:shortcuts.edit().putInt(action.key,action.value).apply();reply("Shortcut saved.");return;
            case FORGET:shortcuts.edit().remove(action.key).apply();reply("Shortcut forgotten.");return;
            case TIMER:
                i=new Intent(android.provider.AlarmClock.ACTION_SET_TIMER)
                    .putExtra(android.provider.AlarmClock.EXTRA_LENGTH,action.value*60)
                    .putExtra(android.provider.AlarmClock.EXTRA_SKIP_UI,false);break;
            case EVENT:
                i=new Intent(Intent.ACTION_INSERT).setType("vnd.android.cursor.dir/event")
                    .putExtra(android.provider.CalendarContract.Events.TITLE,action.title)
                    .putExtra(android.provider.CalendarContract.EXTRA_EVENT_BEGIN_TIME,action.start)
                    .putExtra(android.provider.CalendarContract.EXTRA_EVENT_END_TIME,action.start+1800000L);break;
            default:
                export=action.title;
                i=new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                    .setType("text/plain").putExtra(Intent.EXTRA_TITLE,"Pocket-result.txt");
        }
        try {
            if(action.kind==Owner.Kind.FILE)startActivityForResult(i,2);
            else {startActivity(i);line("Handed off to Android. Check the other app.",DIM);}
        } catch(ActivityNotFoundException | SecurityException e) {export="";reply("Android couldn't open that action.");}
    }
    private void reply(String message) {
        lastReply=message;line(message,INK);controls();say(message);
    }
    private void ownerReview(Owner action) {ownerReview(action,null);}
    private void ownerReview(Owner action,Memory source) {
        String message=action.preview();
        reply(message);
        AlertDialog dialog=new AlertDialog.Builder(this).setMessage(message)
            .setNegativeButton("Cancel",null).setPositiveButton("Continue",(d,i)->{
                if(source!=null)try {source.transfer(memories.getAll());}
                catch(IllegalArgumentException e) {line(e.getMessage(),DIM);return;}
                exportSource=action.kind==Owner.Kind.FILE?source:null;
                handoff(action);
            }).create();
        if(source!=null)pendingMemory=dialog;
        dialog.show();
    }

    private int dp(int n) {return Math.round(n*getResources().getDisplayMetrics().density);}
    private TextView text(String s,int color,int size) {
        TextView t=new TextView(this); t.setText(s); t.setTextColor(color);
        t.setTypeface(Typeface.MONOSPACE); t.setTextSize(size); t.setLineSpacing(dp(2),1);
        return t;
    }
    private GradientDrawable box(int color) {
        GradientDrawable g=new GradientDrawable();g.setColor(color);g.setCornerRadius(dp(10));return g;
    }
    private TextView button(String title,boolean primary,View.OnClickListener listener) {
        Button b=new Button(this,null,android.R.attr.borderlessButtonStyle);
        b.setText(title);b.setTextSize(15);b.setAllCaps(false);b.setTextColor(primary?BG:INK);
        b.setMinWidth(0);b.setMinimumWidth(0);b.setMinHeight(dp(48));b.setPadding(dp(10),0,dp(10),0);
        b.setBackground(box(primary?GREEN:PANEL));b.setOnClickListener(listener);return b;
    }
    private void cell(LinearLayout row,View v,float weight) {
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(weight==0?-2:0,-2,weight);
        if(row.getChildCount()>0)p.leftMargin=dp(8);
        row.addView(v,p);
    }
    private void line(String value,int color) {
        TextView t=text(value,color,16);
        t.setPadding(0,dp(7),0,dp(7));t.setTextIsSelectable(true);
        history.addView(t);
        if(history.getChildCount()>20)history.removeViewAt(0);
        scroll.post(()->scroll.fullScroll(View.FOCUS_DOWN));
    }
    private void controls() {
        boolean empty=entry.length()==0;
        send.setText(empty?(shell.reviewing()?"Run":shell.suggesting()?"Use":"Help"):"Enter");
        context.setText(shell.context());
    }
    private void submit(String raw) {
        if(raw.length()>32768){line("Input is too long. Use Tools for files.",DIM);return;}
        if(!raw.isEmpty() && raw.trim().isEmpty()) return;
        if(raw.isEmpty()) raw=shell.reviewing()?"run":shell.suggesting()?"yes":"help";
        generation++;
        entry.setText("");
        getSystemService(InputMethodManager.class).hideSoftInputFromWindow(entry.getWindowToken(),0);
        entry.clearFocus();
        if(!shell.waitingForData() && Memory.handles(Engine.key(raw).replaceFirst("[?.]$",""))) {
            memory(raw);return;
        }
        if(raw.trim().matches("(?i)/?clear[?.]?")) history.removeAllViews();
        else line("> "+(raw.length()>200?raw.substring(0,200)+"…":raw),GREEN);
        Map<String,?> prefs=shortcuts.getAll();
        shell.nicknames(prefs);
        if(!shell.waitingForData()) {
            try {
                Owner action=Owner.parse(raw.trim(),prefs,shell.result());
                if(action!=null) {shell.submit("cancel");ownerReview(action);return;}
            } catch(IllegalArgumentException e) {shell.submit("cancel");reply(e.getMessage());return;}
        }
        reply(shell.submit(raw));
    }
    private void say(String s) {
        if(!spoken || !ready || s.isEmpty() || isFinishing() || isDestroyed())return;
        String output=s.length()>420?"The result is long. Review it on screen.":s;
        if(speech.speak(output,TextToSpeech.QUEUE_FLUSH,null,"reply")==TextToSpeech.ERROR)
            speechFailed();
    }
    private void speechFailed() {
        ready=spoken=false;
        replyToggle.setText("Speak off");
        if(speech!=null) {speech.shutdown();speech=null;}
        line("No offline English voice available. Check Android text-to-speech settings.",DIM);
    }
    private void enableSpeech() {
        spoken=true;replyToggle.setText("Speak on");
        if(ready) {say(lastReply.isEmpty()?"Spoken replies on.":lastReply);return;}
        if(speech!=null)return;
        speech=new TextToSpeech(this,status->runOnUiThread(()->{
            if(isDestroyed() || speech==null)return;
            if(status!=TextToSpeech.SUCCESS || speech.getVoices()==null) {speechFailed();return;}
            for(android.speech.tts.Voice v:speech.getVoices()) {
                if(v.getLocale().getLanguage().equals("en") && !v.isNetworkConnectionRequired()
                        && (v.getFeatures()==null || !v.getFeatures().contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED))
                        && speech.setVoice(v)==TextToSpeech.SUCCESS) {
                    ready=true;say(lastReply.isEmpty()?"Spoken replies on.":lastReply);return;
                }
            }
            speechFailed();
        }));
    }
    private void toggleSpeech() {
        if(spoken) {
            if(speech!=null)speech.stop();
            spoken=false;replyToggle.setText("Speak off");return;
        }
        new AlertDialog.Builder(this).setTitle("Read replies aloud?")
            .setMessage("Replies may contain private information. Your Android speech engine receives the text. Pocket Lab selects an offline English voice for this session.")
            .setPositiveButton("Enable",(d,i)->enableSpeech()).setNegativeButton("Cancel",null).show();
    }
    private void listen() {
        if(speech!=null)speech.stop();
        if(entry.length()>0) {line("Send or clear your typed command first.",DIM);return;}
        if(!voiceConsent) {
            new AlertDialog.Builder(this).setTitle("Use voice commands?")
                .setMessage("Your speech app may use the network. Speak a request, then tap Voice again and say confirm to run it. To hear replies, turn on Speak.")
                .setPositiveButton("Continue",(d,i)->{voiceConsent=true;listen();})
                .setNegativeButton("Cancel",null).show();
            return;
        }
        voiceGeneration=generation;
        Intent i=new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE,"en-US")
            .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE,true)
            .putExtra(RecognizerIntent.EXTRA_PROMPT,shell.reviewing()?"Confirm or cancel":"Speak your command");
        try {startActivityForResult(i,1);}
        catch(ActivityNotFoundException e) {line("No speech recognizer installed. Type a command below.",DIM);}
    }
    @Override protected void onActivityResult(int code,int result,Intent data) {
        super.onActivityResult(code,result,data);
        if(code==2) {
            String value=export;export="";
            Memory source=exportSource;exportSource=null;
            if(source!=null)try {source.fresh(memories.getAll());}
            catch(IllegalArgumentException e) {line(e.getMessage(),DIM);return;}
            if(result!=RESULT_OK || data==null || data.getData()==null || value.isEmpty()
                    || !"content".equals(data.getData().getScheme())) {reply("Export cancelled.");return;}
            android.net.Uri uri=data.getData();
            new Thread(()->{
                try(java.io.OutputStream dst=getContentResolver().openOutputStream(uri,"wt")) {
                    if(dst==null)throw new java.io.IOException();
                    dst.write(value.getBytes(java.nio.charset.StandardCharsets.UTF_8));
                } catch(java.io.IOException | RuntimeException e) {
                    runOnUiThread(()->{if(!isDestroyed())line("Couldn't write the file.",DIM);});return;
                }
                runOnUiThread(()->{if(!isDestroyed())line("Result saved.",DIM);});
            }).start();return;
        }
        if(code!=1 || result!=RESULT_OK || data==null || voiceGeneration!=generation)return;
        voiceGeneration=-1;
        ArrayList<String> words=data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
        if(words==null||words.isEmpty()||words.get(0)==null||words.get(0).trim().isEmpty()||words.get(0).length()>256) {
            line("I didn't catch that. Try a shorter command.",DIM);return;
        }
        submit(words.get(0));
    }
    @Override protected void onStop() {
        if(pendingMemory!=null) {pendingMemory.dismiss();pendingMemory=null;}
        if(speech!=null)speech.stop();
        super.onStop();
    }
    @Override protected void onDestroy() {
        if(speech!=null) {speech.shutdown();speech=null;}
        super.onDestroy();
    }
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        memories=getSharedPreferences("personal",MODE_PRIVATE);
        shortcuts=getSharedPreferences("Main",MODE_PRIVATE);
        getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);
        LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setBackgroundColor(BG);
        root.setPadding(dp(16),dp(10),dp(16),dp(12));
        root.setOnApplyWindowInsetsListener((v,i)->{
            v.setPadding(dp(16)+i.getSystemWindowInsetLeft(),dp(10)+i.getSystemWindowInsetTop(),
                dp(16)+i.getSystemWindowInsetRight(),dp(12)+i.getSystemWindowInsetBottom());return i;
        });
        LinearLayout bar=new LinearLayout(this);bar.setGravity(Gravity.CENTER_VERTICAL);
        cell(bar,text("Pocket Lab",INK,17),1);
        replyToggle=button("Speak off",false,v->toggleSpeech());cell(bar,replyToggle,0);
        cell(bar,button("Tools",false,v->startActivity(new Intent(this,Main.class))),0);
        root.addView(bar);
        scroll=new ScrollView(this);history=new LinearLayout(this);history.setOrientation(LinearLayout.VERTICAL);
        history.setPadding(0,dp(15),0,dp(16));scroll.addView(history);
        root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        context=text("",DIM,12);context.setPadding(0,dp(6),0,dp(8));root.addView(context);
        LinearLayout prompt=new LinearLayout(this);prompt.setGravity(Gravity.CENTER_VERTICAL);
        cell(prompt,text(">",GREEN,22),0);
        entry=new EditText(this);entry.setTextColor(INK);entry.setTextSize(16);entry.setTypeface(Typeface.MONOSPACE);
        entry.setHint("Type a command");entry.setHintTextColor(DIM);entry.setBackground(null);
        entry.setMinHeight(dp(48));entry.setSingleLine(true);entry.setSaveEnabled(false);
        entry.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        entry.setImeOptions(EditorInfo.IME_ACTION_SEND|EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
        cell(prompt,entry,1);root.addView(prompt);
        LinearLayout buttons=new LinearLayout(this);
        cell(buttons,button("Voice",false,v->listen()),1);
        send=button("Help",true,v->submit(entry.getText().toString()));cell(buttons,send,1);
        root.addView(buttons);
        entry.setOnEditorActionListener((v,id,e)->{
            if(entry.length()>0 && (e==null || e.getAction()==KeyEvent.ACTION_DOWN))submit(entry.getText().toString());
            return true;
        });
        entry.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int start,int count,int after){}
            public void onTextChanged(CharSequence s,int start,int before,int count){}
            public void afterTextChanged(Editable e){generation++;controls();}
        });
        root.setFocusableInTouchMode(true);setContentView(root);root.requestFocus();
        line("What can I help with?",INK);
        line("> add twelve and eight\n> count words in a short note\n> help",DIM);
        controls();
    }
}
