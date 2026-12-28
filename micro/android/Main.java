package lab.pocket;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.*;
import android.net.Uri;
import java.io.InputStream;
import java.util.Map;
import android.os.Bundle;
import android.os.SystemClock;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.*;
import android.view.*;
import android.view.inputmethod.*;
import android.widget.*;

public final class Main extends Activity {
    private static final int INK=0xff143a33, PAPER=0xfff5f6ee, WHITE=0xffffffff,
        MUTE=0xff47655b, LIME=0xffcefa8c, LINE=0xffd5dfd6;
    private static final String[] TABS={"","Numbers","Web","Phone","Text","Time","Spend"};
    private static final String[] HELP={"","Up to 12 numbers, like 50 12.25 -3.50. For budgets, enter the limit first.",
        "Use link, button or other for each web element","Use on or off for each control","Paste or import TXT. Type Find: note to show matching lines.",
        "Enter start and deadline as YYYY-MM-DD, separated by a space.",
        "One expense per line. Enter date, amount and category. Refunds are negative."};
    private final String[] data={"","100.00  12.25  20.10  -2.35","link button other link button","on off on on off","First note 2026-12-12\nSecond note\nSecond note",
        "2028-02-28 2028-03-13","2026-11-04 12.50 Music\n2026-12-04 12.50 Music\n2026-12-05 23.40 Food"};
    private final String[] questions=new String[TABS.length];
    private final TextView[] tabs=new TextView[TABS.length];
    private LinearLayout actions;
    private TextView suggestion, open, helper, status, answer, detail, approve, source;
    private EditText values, query;
    private int domain=1;
    private Plan pending;
    private TextView routine;
    private int voiceRevision=-1;
    private Wake dictation;
    private boolean pendingVoice;
    private long touchStart;
    private int dp(int n) { return Math.round(n*getResources().getDisplayMetrics().density); }
    private GradientDrawable box(int color,int radius,int border) {
        GradientDrawable d=new GradientDrawable();
        d.setColor(color); d.setCornerRadius(dp(radius));
        if (border!=0) d.setStroke(dp(1),border);
        return d;
    }
    private LinearLayout column() {
        LinearLayout l=new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); return l;
    }
    private void add(LinearLayout parent,View v,int margin) {
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);
        p.topMargin=dp(margin); parent.addView(v,p);
    }
    private void cell(LinearLayout row,View v,int gap) {
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-2,1);
        p.leftMargin=dp(gap); row.addView(v,p);
    }
    private TextView label(String s,int size,int color,boolean bold) {
        TextView v=new TextView(this); v.setText(s); v.setTextColor(color); v.setTextSize(size);
        v.setTypeface(Typeface.create("sans-serif",bold ? Typeface.BOLD : Typeface.NORMAL));
        return v;
    }
    private TextView button(String s) {
        TextView b=new Button(this, null, android.R.attr.borderlessButtonStyle);
        b.setText(s); b.setAllCaps(false); b.setTextColor(INK); b.setTextSize(15);
        b.setGravity(Gravity.CENTER); b.setMinHeight(dp(48)); b.setMinimumWidth(0);
        b.setPadding(dp(5),dp(6),dp(5),dp(6)); b.setBackground(box(WHITE,14,LINE));
        return b;
    }
    private EditText editor(String description,String hint) {
        EditText e=new EditText(this);
        e.setHint(hint); e.setContentDescription(description); e.setTextSize(17);
        e.setTextColor(INK); e.setHintTextColor(MUTE); e.setBackground(box(WHITE,14,LINE));
        e.setPadding(dp(15),dp(13),dp(15),dp(13)); e.setMinHeight(dp(54));
        e.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        e.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        e.setImeOptions(EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING|EditorInfo.IME_ACTION_DONE);
        return e;
    }
    private void dismissKeyboard() {
        getSystemService(InputMethodManager.class).hideSoftInputFromWindow(query.getWindowToken(),0);
        query.clearFocus(); values.clearFocus();
    }
    private void choose(int d) {
        String question=questions[d];
        domain=d;
        for (int i=1;i<TABS.length;i++) {
            tabs[i].setTextColor(i==d ? WHITE : INK);
            tabs[i].setBackground(box(i==d ? INK : PAPER,14,0)); tabs[i].setSelected(i==d);
        }
        open.setVisibility(d==5 ? View.GONE : View.VISIBLE);
        open.setText(d==6?"TXT / CSV":d==4?"Import TXT":"Import numbers");
        values.setHint(d>=4?"Enter data":"Enter up to 12 items");
        helper.setText(HELP[d]); values.setText(data[d]); query.setText(question);
        query.setHint(new String[]{"","Sum, average and median","Count links and count buttons",
            "Count enabled controls then count disabled controls","Count words and extract dates",
            "Days between and due day","Category totals and recurring"}[d]);
        actions.removeAllViews();
        String[] examples=Engine.EXAMPLES[d];
        int columns=d==1 ? 3 : 2;
        for(int start=0;start<examples.length;start+=columns) {
            LinearLayout row=new LinearLayout(this);
            for(int i=start;i<Math.min(start+columns,examples.length);i++) {
                String example=examples[i];
                TextView chip=button(example);
                chip.setOnClickListener(v->selectExample(example));
                cell(row,chip,i==start?0:6);
            }
            add(actions,row,start==0?0:6);
        }
        dismissKeyboard(); refresh();
    }
    private void selectExample(String example) {
        dismissKeyboard();
        if(!example.equals("Budget report")) {query.setText(example);return;}
        EditText amount=editor("Monthly budget","Enter a positive amount");
        amount.setInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL);
        new AlertDialog.Builder(this).setTitle("Budget for the latest month")
            .setView(amount).setNegativeButton("Cancel",null)
            .setPositiveButton("Review",(dialog,index)->{
                String value=amount.getText().toString().trim();
                query.setText("Budget report "+value);
            }).show();
    }
    private String resultText;
    private TextView share;
    private boolean importing;
    private int revision;
    private String shortcutKey() { return domain + "/" + Engine.key(query.getText().toString()); }

    private String request() {
        String q=query.getText().toString();
        int index=getPreferences(MODE_PRIVATE).getInt(shortcutKey(),-1);
        if(index<0 || index>=Engine.EXAMPLES[domain].length || !Engine.teachable(q)
                || Engine.predict(domain,q)!=0) return q;
        return Engine.EXAMPLES[domain][index];
    }

    private void teach() {
        dismissKeyboard();
        String key=shortcutKey(), phrase=Engine.key(query.getText().toString());
        if(phrase.length()>40) {toast("Use a shorter phrase.");return;}
        // The last Spend action takes a fresh budget and cannot be saved as an alias.
        int count=Engine.EXAMPLES[domain].length-(domain==6?1:0);
        String[] options=java.util.Arrays.copyOf(Engine.EXAMPLES[domain],count+2);
        options[count]="Forget this phrase";
        options[count+1]="Forget all phrases";
        new AlertDialog.Builder(this).setTitle(phrase.isEmpty()?"Enter a custom phrase first":"Teach “"+phrase+"”")
            .setItems(options,(dialog,index)->{
                if(index<count && (!Engine.teachable(phrase) || Engine.predict(domain,phrase)!=0)) {
                    toast("Use a new nickname of 2-40 letters and spaces. Built-in requests cannot change.");
                    return;
                }
                if(index<count && !getPreferences(MODE_PRIVATE).contains(key) && getPreferences(MODE_PRIVATE).getAll().size()>=50) {
                    toast("Forget a phrase first. Limit 50."); return;
                }
                String message=index==count+1?"Erase all saved phrases on this device?":
                    index==count?"Forget this exact phrase?":"Remember “"+phrase+"” as “"+options[index]+"” for "+TABS[domain]+" on this device? Each use still needs approval.";
                new AlertDialog.Builder(this).setMessage(message).setNegativeButton("Cancel",null)
                    .setPositiveButton(index>=count?"Forget":"Remember",(d,i)->{
                        SharedPreferences.Editor edit=getPreferences(MODE_PRIVATE).edit();
                        if(index==count+1) edit.clear();
                        else if(index==count) edit.remove(key);
                        else edit.putInt(key,index);
                        SharedPreferences.Editor routes=getSharedPreferences(Router.STORE,MODE_PRIVATE).edit();
                        if(index==count+1) {
                            for(String k:getSharedPreferences(Router.STORE,MODE_PRIVATE).getAll().keySet())
                                if(!k.equals(Router.ENABLED))routes.remove(k);
                        } else routes.remove(key);
                        routes.apply();
                        edit.apply(); refresh();
                    }).show();
            }).setNegativeButton("Cancel",null).show();
    }
    private void toast(String s) { Toast.makeText(this,s,Toast.LENGTH_LONG).show(); }
    private SharedPreferences routines() {return getSharedPreferences("routines",MODE_PRIVATE);}
    private void manageRoutine() {
        dismissKeyboard();
        String key=Integer.toString(domain);
        String old=routines().getString(key,null);
        String next=pending!=null && pending.multiple()?pending.routine():null;
        AlertDialog.Builder dialog=new AlertDialog.Builder(this).setTitle(TABS[domain]+" routine");
        String message=old==null?"No routine saved.":old;
        if(next!=null && !next.equals(old)) {
            message+="\n\n"+(old==null?"Save":"Replace with")+" \""+next+"\"? Only the steps are stored.";
            dialog.setPositiveButton(old==null?"Save":"Replace",(d,i)->{
                routines().edit().putString(key,next).apply();refresh();
            });
        } else if(old!=null) {
            dialog.setPositiveButton("Review",(d,i)->{query.setText(old);refresh();});
        } else message+="\n\nJoin two to four actions with \"and\" or \"then\".\n\n"+query.getHint();
        if(old!=null) dialog.setNeutralButton("Forget",(d,i)->{
            routines().edit().remove(key).apply();refresh();
        });
        dialog.setMessage(message).setNegativeButton("Cancel",null).show();
    }
    private void voice() {
        dismissKeyboard();
        if(dictation!=null) {stopDictation();return;}
        if(!LocalVoice.input(this)) {toast("DarkPocket Voice unavailable. Type instead.");return;}
        if(!LocalVoice.microphone(this)) {toast("Allow microphone access for DarkPocket Voice in its app settings or type instead.");return;}
        new AlertDialog.Builder(this).setTitle("Dictate a request?")
            .setMessage("DarkPocket Voice processes one request on this phone. Review the text before approving.")
            .setNegativeButton("Cancel",null).setPositiveButton("Dictate",(dialog,index)->{
                if(checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)!=0)
                    requestPermissions(new String[]{android.Manifest.permission.RECORD_AUDIO},16);
                else queueVoice();
            }).show();
    }
    private void queueVoice() {
        pendingVoice=true;
        voiceRevision=revision;
        query.post(this::startDictation);
    }
    private void startDictation() {
        if(!pendingVoice || !hasWindowFocus())return;
        pendingVoice=false;
        if(revision!=voiceRevision || isDestroyed() || isFinishing())return;
        dictation=new Wake(this,true,null,armed->toast("Listening for one request."),(message,text)->{
            dictation=null;
            if(message!=null)toast(message);
            else if(hasWindowFocus() && revision==voiceRevision)query.setText(text);
        });
        dictation.start();
    }
    private void stopDictation() {
        pendingVoice=false;
        if(dictation!=null) {dictation.stop();dictation=null;}
    }
    @Override public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        if(focused)startDictation();else if(dictation!=null)stopDictation();
    }
    @Override protected void onPause() {stopDictation();super.onPause();}
    @Override public void onRequestPermissionsResult(int code,String[] permissions,int[] results) {
        super.onRequestPermissionsResult(code,permissions,results);
        if(code==16) {
            if(results.length>0 && results[0]==0)queueVoice();
            else toast("Microphone access declined. Type instead.");
        }
    }
    private void pick() {
        if(importing) return;
        Intent intent=new Intent(Intent.ACTION_GET_CONTENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE)
            .putExtra(Intent.EXTRA_LOCAL_ONLY,true)
            .putExtra(Intent.EXTRA_MIME_TYPES,new String[]{"text/*","application/csv","application/vnd.ms-excel",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"});
        if(domain==6) {
            intent.putExtra(Intent.EXTRA_MIME_TYPES,new String[]{"text/*","application/csv","application/vnd.ms-excel"});
        } else if(domain==Document.DOMAIN) {
            intent.removeExtra(Intent.EXTRA_MIME_TYPES);
            intent.setType("text/plain");
        }
        try {startActivityForResult(intent,domain==6?9:domain==Document.DOMAIN?8:7);} catch(ActivityNotFoundException e) {toast("No file picker available.");}
    }
    @Override protected void onActivityResult(int code,int outcome,Intent reply) {
        super.onActivityResult(code,outcome,reply);
        if((code!=7 && code!=8 && code!=9) || outcome!=RESULT_OK || reply==null || reply.getData()==null) return;
        Uri uri=reply.getData();
        if(!"content".equals(uri.getScheme())) {toast("Choose a local document.");return;}
        importing=true;
        final int before=revision;
        new Thread(()->{
            try(InputStream stream=getContentResolver().openInputStream(uri)) {
                if(code==8 || code==9) {
                    int target=code==9?6:4;
                    String raw=Document.read(stream);
                    String text=target==6?ImportData.expenses(raw):raw;
                    runOnUiThread(()->{
                        importing=false;
                        if(isFinishing() || isDestroyed()) return;
                        if(before!=revision) {toast("Input changed. Choose your file again."); return;}
                        new AlertDialog.Builder(this).setTitle("Replace "+TABS[target]+"?")
                            .setMessage("Load a local copy of this file? Review it before calculating.")
                            .setNegativeButton("Cancel",null).setPositiveButton("Load",(dialog,index)->{
                                data[target]=text; questions[target]=""; choose(target);
                            }).show();
                    });
                    return;
                }
                String mime=getContentResolver().getType(uri);
                boolean csv=(mime!=null && (mime.contains("csv") || mime.contains("ms-excel"))) ||
                    uri.toString().toLowerCase(java.util.Locale.ROOT).endsWith(".csv");
                Map<String,String> table=ImportData.parse(stream,csv);
                runOnUiThread(()->{
                    importing=false;
                    if(isFinishing() || isDestroyed()) return;
                    if(before!=revision) {toast("Input changed. Choose your file again."); return;}
                    String[] keys=table.keySet().toArray(new String[0]);
                    String[] labels=new String[keys.length];
                    for(int i=0;i<keys.length;i++) labels[i]=keys[i]+"\n"+table.get(keys[i]);
                    new AlertDialog.Builder(this).setTitle("Replace Numbers with...")
                        .setItems(labels,(dialog,index)->{
                            data[1]=table.get(keys[index]); questions[1]=""; choose(1);
                            toast("Imported a copy. Reopen the file for updates.");
                        }).setNegativeButton("Cancel",null).show();
                });
            } catch(Exception bad) {
                runOnUiThread(()->{
                    importing=false;
                    if(!isFinishing() && !isDestroyed()) toast(code==9?"Choose TXT or CSV with up to 12 rows of date, amount and category.":code==8?"Choose nonempty UTF-8 TXT up to 32,768 text units.":"Could not read this file. Use plain TXT, CSV or XLSX with 1-12 numbers per column, up to two decimal places.");
                });
            }
        },"read-selection").start();
    }
    private void shareResult() {
        if(resultText==null) return;
        String payload=resultText;
        new AlertDialog.Builder(this).setTitle("Share this result?").setMessage(payload)
            .setNegativeButton("Cancel",null).setPositiveButton("Choose app",(dialog,index)->{
                if(!payload.equals(resultText)) return;
                Intent intent=new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,payload);
                try {startActivity(Intent.createChooser(intent,"Share result"));}
                catch(ActivityNotFoundException e) {toast("No sharing app available.");}
            }).show();
    }
    private void refresh() {
        revision++;
        resultText=null; share.setEnabled(false); share.setAlpha(.45f);
        pending=null;
        suggestion.setVisibility(View.GONE);
        answer.setTextSize(30);
        String input=values.getText().toString(), question=query.getText().toString();
        data[domain]=input; questions[domain]=question;
        source.setText(input.trim().isEmpty() ? "Empty" : "Local input");
        routine.setText(routines().contains(Integer.toString(domain))?"My routine":"Routine");
        try {
            pending=new Plan(domain,input,request());
            if(pending.multiple()) routine.setText(pending.routine().equals(
                routines().getString(Integer.toString(domain),null))?"My routine":"Save steps");
            status.setText("REVIEW   /   "+TABS[domain].toUpperCase(java.util.Locale.ROOT));
            answer.setText(pending.title());
            String kind=!question.equals(request())?"Saved phrase. ":"";
            detail.setText(kind+pending.scope());
        } catch (IllegalArgumentException ex) {
            if(!question.trim().isEmpty() && Engine.predict(domain,question)==0 && question.equals(request())) {
                int index=Suggest.index(domain,question,getPreferences(MODE_PRIVATE).getAll());
                if(index>=0) {
                    String candidate=Engine.EXAMPLES[domain][index];
                    suggestion.setText("Try "+candidate+"?");
                    suggestion.setOnClickListener(v->selectExample(candidate));
                    suggestion.setVisibility(View.VISIBLE);
                }
            }
            status.setText("READY   /   "+TABS[domain].toUpperCase(java.util.Locale.ROOT));
            answer.setText(question.trim().isEmpty() ? "Ask a question" : "Check input");
            detail.setText(domain==6 && Engine.key(question).equals("budget report") ?
                "Enter a limit, for example Budget report 100." :
                question.trim().isEmpty() ? "Choose a shortcut or type a request." : ex.getMessage());
        }
        approve.setEnabled(pending!=null); approve.setAlpha(pending==null ? 0.55f : 1f);
        approve.setText(pending==null ? "Waiting for a request" : pending.multiple() ? "Approve all "+pending.title() : pending.first()>=Report.SPEND ? "Approve report" : "Approve & calculate");
    }
    private void calculate() {
        Plan p=pending;
        if(p==null) return;
        long began=touchStart==0 ? SystemClock.uptimeMillis() : touchStart;
        touchStart=0;
        String result=p.approve(domain,values.getText().toString(),request());
        pending=null;
        status.setText("RESULT   /   "+p.title().toUpperCase(java.util.Locale.ROOT));
        resultText=p.title()+(p.multiple() || p.first()>=Report.SPEND?"\n":" = ")+result;
        share.setEnabled(true); share.setAlpha(1f);
        if(result.length()>18 || result.contains("\n")) answer.setTextSize(17);
        answer.setText(result);
        detail.setText(p.multiple() || p.first()>=Extra.FIND ? "Local result. Check before sharing." :
            domain==Document.DOMAIN?"Entire document counted on this device":"Calculated on this device from "+p.size()+" items");
        approve.setEnabled(false); approve.setText("Done"); approve.setAlpha(0.65f);
        answer.getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener(){
            public boolean onPreDraw(){
                answer.getViewTreeObserver().removeOnPreDrawListener(this);
                android.util.Log.i("PocketTiming","release_to_predraw_ms="+(SystemClock.uptimeMillis()-began));
                return true;
            }
        });
    }
    @Override public void onCreate(Bundle saved) {
        super.onCreate(saved);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        ScrollView scroll=new ScrollView(this); scroll.setBackgroundColor(PAPER);
        scroll.setOnApplyWindowInsetsListener((v,i)->{
            v.setPadding(i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),
                         i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom()); return i;
        });
        LinearLayout main=column(); main.setPadding(dp(20),dp(18),dp(20),dp(28));
        main.setFocusableInTouchMode(true); scroll.addView(main);
        LinearLayout head=new LinearLayout(this); head.setGravity(Gravity.CENTER_VERTICAL);
        cell(head,label("DarkPocket",28,INK,true),0);
        TextView badge=label("●  Offline",13,INK,true); badge.setBackground(box(LIME,24,0));
        badge.setPadding(dp(13),dp(7),dp(13),dp(7)); head.addView(badge); add(main,head,0);
        add(main,label("Private, read-only calculations",15,MUTE,false),3);
        LinearLayout modes=new LinearLayout(this);
        for(int i=1;i<TABS.length;i++) {
            if(i==4) {add(main,modes,12);modes=new LinearLayout(this);}
            final int d=i; tabs[i]=button(TABS[i]); tabs[i].setOnClickListener(v->choose(d));
            cell(modes,tabs[i],i==1 || i==4?0:4);
        }
        add(main,modes,5);
        LinearLayout header=new LinearLayout(this); cell(header,label("Your data",17,INK,true),0);
        source=label("",13,MUTE,false); header.addView(source); add(main,header,19);
        helper=label("",14,MUTE,false); add(main,helper,4);
        values=editor("Data","Enter up to 12 items");
        values.setInputType(values.getInputType()|InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        values.setMaxLines(4); add(main,values,10);
        LinearLayout ask=new LinearLayout(this);
        cell(ask,label("Request",17,INK,true),0);
        routine=button("Routine"); routine.setOnClickListener(v->manageRoutine()); cell(ask,routine,5);
        TextView dictate=button("Voice"); dictate.setOnClickListener(v->voice()); cell(ask,dictate,5);
        add(main,ask,14);
        query=editor("Request","Type a request"); query.setSingleLine(true); add(main,query,10);
        suggestion=button(""); add(main,suggestion,6);
        actions=column();
        add(main,actions,10);
        LinearLayout card=column(); card.setPadding(dp(19),dp(18),dp(19),dp(18)); card.setBackground(box(INK,22,0));
        status=label("",12,LIME,true); status.setLetterSpacing(.08f); add(card,status,0);
        answer=label("",30,WHITE,true); answer.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE); add(card,answer,6);
        detail=label("",14,0xffd9eae0,false); add(card,detail,5);
        approve=button(""); approve.setBackground(box(LIME,14,0)); approve.setOnClickListener(v->calculate());
        approve.setOnTouchListener((v,event)->{if(event.getActionMasked()==MotionEvent.ACTION_UP) touchStart=event.getEventTime(); return false;});
        add(card,approve,18); add(main,card,20);
        LinearLayout tools=new LinearLayout(this);
        open=button("Import"); TextView learn=button("Teach");
        share=button("Share");
        open.setOnClickListener(v->pick()); learn.setOnClickListener(v->teach()); share.setOnClickListener(v->shareResult());
        cell(tools,open,0); cell(tools,learn,7); cell(tools,share,7); add(main,tools,12);
        add(main,label("Use Text for notes, Numbers for tables. Only taught phrases and routine steps are saved. Search results can include original text.",13,MUTE,false),12);
        TextWatcher watcher=new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int start,int count,int after){}
            public void onTextChanged(CharSequence s,int start,int before,int count){}
            public void afterTextChanged(Editable e){ refresh(); }
        };
        values.addTextChangedListener(watcher); query.addTextChangedListener(watcher);
        query.setOnEditorActionListener((v,id,event)->{dismissKeyboard(); return true;});
        setContentView(scroll); main.requestFocus(); choose(1);
    }
}
