package lab.pocket;

import android.app.Activity;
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
    private static final String[] TABS={"","Numbers","Web","Phone"};
    private static final String[] HELP={"","Whole numbers separated by spaces or new lines",
        "Use link, button or other for each web element","Use on or off for each control"};
    private final String[] data={"","7  12  -3  20  13  1","link button other link button","on off on on off"};
    private final String[] questions={"","","",""};
    private final TextView[] tabs=new TextView[4], chips=new TextView[2];
    private TextView helper, status, answer, detail, approve, source;
    private EditText values, query;
    private int domain=1;
    private Engine.Preview pending;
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
        for (int i=1;i<=3;i++) {
            tabs[i].setTextColor(i==d ? WHITE : INK);
            tabs[i].setBackground(box(i==d ? INK : PAPER,14,0)); tabs[i].setSelected(i==d);
        }
        helper.setText(HELP[d]); values.setText(data[d]); query.setText(question);
        for(int i=0;i<2;i++) chips[i].setText(Engine.EXAMPLES[d][i]);
        dismissKeyboard(); refresh();
    }
    private void refresh() {
        pending=null;
        String input=values.getText().toString(), question=query.getText().toString();
        data[domain]=input; questions[domain]=question;
        source.setText(input.trim().isEmpty() ? "Empty" : "Local input");
        try {
            pending=new Engine.Preview(domain,input,question);
            status.setText("REVIEW   /   "+TABS[domain].toUpperCase(java.util.Locale.ROOT));
            answer.setText(Engine.NAMES[pending.op]);
            detail.setText("Read all "+pending.size()+" items in this selection");
        } catch (IllegalArgumentException ex) {
            status.setText("READY   /   "+TABS[domain].toUpperCase(java.util.Locale.ROOT));
            answer.setText(question.trim().isEmpty() ? "Ask a question" : "Check input");
            detail.setText(question.trim().isEmpty() ? "Choose a shortcut or type a request." : ex.getMessage());
        }
        approve.setEnabled(pending!=null); approve.setAlpha(pending==null ? 0.55f : 1f);
        approve.setText(pending==null ? "Waiting for a request" : "Approve & calculate");
    }
    private void calculate() {
        Engine.Preview p=pending;
        if(p==null) return;
        long began=touchStart==0 ? SystemClock.uptimeMillis() : touchStart;
        touchStart=0;
        String result=p.approve(domain,values.getText().toString(),query.getText().toString());
        pending=null;
        status.setText("RESULT   /   "+Engine.NAMES[p.op].toUpperCase(java.util.Locale.ROOT));
        answer.setText(result); detail.setText("Calculated on this device from "+p.size()+" items");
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
        cell(head,label("Pocket Lab",28,INK,true),0);
        TextView badge=label("●  Offline",13,INK,true); badge.setBackground(box(LIME,24,0));
        badge.setPadding(dp(13),dp(7),dp(13),dp(7)); head.addView(badge); add(main,head,0);
        add(main,label("Private, read-only calculations",15,MUTE,false),3);
        LinearLayout modes=new LinearLayout(this);
        for(int i=1;i<=3;i++) {
            final int d=i; tabs[i]=button(TABS[i]); tabs[i].setOnClickListener(v->choose(d));
            cell(modes,tabs[i],i==1?0:4);
        }
        add(main,modes,18);
        LinearLayout header=new LinearLayout(this); cell(header,label("Your data",17,INK,true),0);
        source=label("",13,MUTE,false); header.addView(source); add(main,header,19);
        helper=label("",14,MUTE,false); add(main,helper,4);
        values=editor("Data","Enter up to 12 items");
        values.setInputType(values.getInputType()|InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        values.setMaxLines(4); add(main,values,10);
        add(main,label("What do you need?",17,INK,true),20);
        query=editor("Request","Type a request"); query.setSingleLine(true); add(main,query,10);
        LinearLayout actions=new LinearLayout(this);
        for(int i=0;i<2;i++) {
            final int index=i;
            chips[i]=button(""); chips[i].setOnClickListener(v->{
                dismissKeyboard(); query.setText(Engine.EXAMPLES[domain][index]);
            });
            cell(actions,chips[i],i==0?0:8);
        }
        add(main,actions,10);
        LinearLayout card=column(); card.setPadding(dp(19),dp(18),dp(19),dp(18)); card.setBackground(box(INK,22,0));
        status=label("",12,LIME,true); status.setLetterSpacing(.08f); add(card,status,0);
        answer=label("",30,WHITE,true); answer.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE); add(card,answer,6);
        detail=label("",14,0xffd9eae0,false); add(card,detail,5);
        approve=button(""); approve.setBackground(box(LIME,14,0)); approve.setOnClickListener(v->calculate());
        approve.setOnTouchListener((v,event)->{if(event.getActionMasked()==MotionEvent.ACTION_UP) touchStart=event.getEventTime(); return false;});
        add(card,approve,18); add(main,card,20);
        add(main,label("Sample inputs to start. Edits stay in memory. No access to other apps.",13,MUTE,false),15);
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
