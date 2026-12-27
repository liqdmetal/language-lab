package lab.pocket;

import android.app.*;
import android.content.*;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.speech.RecognizerIntent;
import android.os.SystemClock;
import java.util.regex.Matcher;
import android.speech.tts.TextToSpeech;
import android.text.*;
import android.view.*;
import android.view.inputmethod.*;
import android.widget.*;
import java.util.*;

public final class Console extends Activity {
    private static final int BG=0xff101919, INK=0xffecf5ef, DIM=0xffa5bab2, GREEN=0xffadf3bd, PANEL=0xff1d2c2a;
    private final Shell shell=new Shell();
    private Exchange exchange=new Exchange();
    private LinearLayout history;
    private ScrollView scroll;
    private EditText entry;
    private TextView send,replyToggle,context,talk,wakeToggle,quiet;
    private boolean home,automaticCard;
    private Runnable shortcut;
    private String shortcutTitle;
    private Wake wake;
    private boolean wakePending,resumed;
    private ComponentName provider;
    private void stopWake() {
        wakePending=false;
        if(wake!=null) {
            wake.stop();wake=null;
            wakeToggle.setText("Hey Pocket");
            controls();
        }
    }
    void wakePrompt() {line("Listening for your command...",GREEN);}
    void wakeEnded(String message,String command) {
        stopWake();
        if(message!=null)line(message,DIM);
        else if(hasWindowFocus() && entry.length()==0)submit(command);
    }
    private void startWake() {
        if(!hasWindowFocus() || !wakePending || entry.length()!=0)return;
        wakePending=false;
        if(speech!=null)speech.stop();
        wake=new Wake(this);wakeToggle.setText("Stop");
        line("Listening. Say Hey Pocket, then your command.",GREEN);
        wake.start(provider);
    }
    @Override public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        if(focused && wakePending)startWake();
        else if(!focused && wake!=null)wakeEnded("Listening stopped.",null);
    }
    private void handsFree() {
        stopExpert();
        if(wake!=null) {wakeEnded("Listening stopped.",null);return;}
        if(entry.length()!=0) {line("Send or clear your typed command first.",DIM);return;}
        if(speech!=null)speech.stop();
        if(android.os.Build.VERSION.SDK_INT>=31 && android.speech.SpeechRecognizer.isOnDeviceRecognitionAvailable(this)) {
            consent(null);return;
        }
        List<android.content.pm.ResolveInfo> apps=getPackageManager().queryIntentServices(
            new Intent(android.speech.RecognitionService.SERVICE_INTERFACE),0);
        List<ComponentName> services=new ArrayList<>();
        for(android.content.pm.ResolveInfo info:apps)if(info.serviceInfo.exported && info.serviceInfo.enabled)
            services.add(new ComponentName(info.serviceInfo.packageName,info.serviceInfo.name));
        if(services.isEmpty()) {line("No recognition provider available. Tap Talk or type instead.",DIM);return;}
        String[] choices=new String[services.size()];
        for(int i=0;i<choices.length;i++)choices[i]=services.get(i).getPackageName();
        new AlertDialog.Builder(this).setTitle("Choose a speech provider")
            .setItems(choices,(d,i)->consent(services.get(i))).setNegativeButton("Cancel",null).show();
    }
    private void consent(ComponentName service) {
        provider=service;
        String privacy=service==null?"On-device recognition. ":service.getPackageName()+
            " receives nearby audio even before the phrase and may use the network. ";
        new AlertDialog.Builder(this).setTitle("Listen for Hey Pocket?")
            .setMessage(privacy+"Anyone nearby can speak. One foreground command only. Stops after eight attempts, two minutes or leaving. Say Hey Pocket, brief me.")
            .setNegativeButton("Cancel",null).setPositiveButton("Listen",(d,i)->{
                if(checkSelfPermission("android.permission.RECORD_AUDIO")!=0)
                    requestPermissions(new String[]{"android.permission.RECORD_AUDIO"},16);
                else {wakePending=true;entry.post(this::startWake);}
            }).show();
    }
    private TextToSpeech speech;
    private boolean spoken,ready,voiceConsent;
    private int generation,voiceGeneration=-1;
    private String lastReply="",export="";
    private SharedPreferences shortcuts,memories;
    private AlertDialog pendingMemory;
    private Memory exportSource;
    private int dueCount;
    private String correction="";
    private Schedule justSaved;
    private final Runnable tick=new Runnable() {
        public void run() {
            refreshDue();
            if(home && entry.length()==0 && voiceGeneration<0 && wake==null && !wakePending
                    && (pendingMemory==null || !pendingMemory.isShowing()))homeScreen();
            context.postDelayed(this,60000);
        }
    };
    private void refreshDue() {
        dueCount=Prompts.refresh(this);
        controls();
    }
    private void reviewPrompt(AlertDialog.Builder builder) {
        pendingMemory=builder.create();
        pendingMemory.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        pendingMemory.show();
    }
    private long deadline;
    private String planGroup="";
    private void resetWindow() {planGroup="";deadline=0;previousPlan.clear();}
    private FollowUp suggestion;
    private void quicker(FollowUp last,Staff view,SharedPreferences tasks,String prefix) {
        Pace p=pace(view,tasks);
        try {
            Staff.Task t=last.quicker(p);
            String text=prefix+t.display(view.today)+(p.remainingWork(t)==t.minutes?"":"\n"+p.remainingWork(t)+" min of work left");
            String start="start task "+t.id;
            answer("Shorter task",text,text,"Start #"+t.id,()->staff(start,start));
            suggestion=new FollowUp(t,view.today,p.now,last.deadline,last.group);
        } catch(IllegalArgumentException e) {reply(prefix+e.getMessage());}
    }
    private final Set<Integer> previousPlan=new LinkedHashSet<>();
    private boolean focusScreen;
    private final Runnable liveClock=new Runnable() {
        public void run() {
            if(!focusScreen || history.getChildCount()!=2)return;
            SharedPreferences tasks=getSharedPreferences("tasks",MODE_PRIVATE);
            Pace p=pace(new Staff(tasks.getAll(),java.time.LocalDate.now(),SystemClock.elapsedRealtime()),tasks);
            ((TextView)history.getChildAt(1)).setText(p.status());
            if(p.running && !p.expired)history.postDelayed(this,1000);
        }
    };
    private int boot() {
        return android.provider.Settings.Global.getInt(getContentResolver(),"boot_count",-1);
    }
    private Pace pace(Staff view,SharedPreferences tasks) {
        return new Pace(view,tasks.getAll(),SystemClock.elapsedRealtime(),boot());
    }
    private void plan(Staff view,Pace p,int budget,String prefix) {
        Project.scope(view,planGroup);
        p.adapt();
        TimePlan plan=new TimePlan(view,budget);
        suggestion=null;
        if(!plan.chosen.isEmpty()) {
            int first=plan.chosen.get(0).id;
            suggestion=new FollowUp(view.original(first),view.today,p.now,deadline,planGroup);
        }
        List<String> deferred=new ArrayList<>();
        for(Staff.Task t:plan.skipped)if(previousPlan.contains(t.id))deferred.add("#"+t.id+" "+t.title);
        previousPlan.clear();
        boolean adjusted=false;
        for(Staff.Task t:plan.chosen) {
            previousPlan.add(t.id);
            if(t.original!=t.minutes)adjusted=true;
        }
        String note=adjusted?"\n\nAdjusted for pace or time worked.":"";
        if(!deferred.isEmpty())note+="\n\nNo longer fits\n"+String.join("\n",deferred);
        String text=prefix+plan.report()+note;
        if(planGroup.isEmpty() && (p.active==null || p.expired) && missionAdvice(view.today)) {
            MissionBoard board=missionBoard(view.today,budget);
            if(board.first()!=null)text+="\n\nAlternative mission, instead of this task plan\n"+board.top();
        }
        String action=null;
        if(p.active!=null && !p.expired)
            action=p.running?"pause":previousPlan.contains(p.active.id)?"resume":"timer status";
        else if(!plan.chosen.isEmpty())action="start task "+plan.chosen.get(0).id;
        String cmd=action;
        answer((planGroup.isEmpty()?"Plan":planGroup)+" for "+budget+" min",text,prefix+plan.summary(),cmd==null?null:
            cmd.startsWith("start")?"Start #"+plan.chosen.get(0).id:
            (p.running?"Pause":cmd.equals("resume")?"Resume":"Status")+" #"+p.active.id,
            cmd==null?null:()->staff(cmd,cmd));
    }
    private void focus(String q,Staff view,SharedPreferences tasks,Offered card) {
        Pace p=pace(view,tasks);
        if(q.equals("focus help")) {
            line("start task 1\npause\nresume\nfinish\nstop timing\ntimer status\nfinished task 1 in 12 minutes\nmy pace\nreset pace\nreplan",INK);
            return;
        }
        if(q.equals("replan")) {
            int left=Pace.remaining(deadline,p.now);
            if(left==0)throw new IllegalArgumentException("Give me a new window. Try I have 20 minutes.");
            plan(view,p,left,"");return;
        }
        if(q.endsWith("pace") && !q.equals("reset pace")) {
            answer("Your pace",p.pace(),p.pace(),null,null);return;
        }
        if(q.equals("timer status")) {
            String action=p.active==null || p.expired?null:p.running?"pause":"resume";
            answer("Focus",p.status(),p.status(),action==null?null:p.running?"Pause":"Resume",
                action==null?null:()->staff(action,action));return;
        }
        Matcher start=Pace.START.matcher(q),manual=Pace.FINISHED.matcher(q);
        String preview;
        Runnable apply;
        if(q.equals("reset pace")) {
            preview="Erase all recorded durations? Tasks and original estimates stay saved.";
            apply=()->{
                SharedPreferences.Editor edit=tasks.edit();
                for(String key:tasks.getAll().keySet())if(key.startsWith(Pace.SAMPLE))edit.remove(key);
                edit.apply();
            };
        } else if(q.equals("stop timing")) {
            preview="Discard timing without marking anything done?";
            apply=()->tasks.edit().remove(Pace.TIMER).apply();
        } else if(start.matches() || q.equals("pause") || q.equals("resume")) {
            boolean begin=start.matches(),run=!q.equals("pause");
            if(begin && p.active!=null && !p.expired)throw new IllegalArgumentException("Finish or stop timing the current task first.");
            if(!begin && (p.active==null || p.expired || p.running==run))throw new IllegalArgumentException(p.status());
            Staff.Task t=begin?p.task(start.group(1)):p.active;
            preview=(begin?"Start timing":run?"Resume timing":"Pause timing")+"?\n"+t.display(view.today)
                +(run?"\nTime continues while you use other apps.":"\nThe plan deadline stays fixed.");
            if(run && deadline!=0 && p.remainingWork(t)>Pace.remaining(deadline,p.now))
                preview+="\nThis may run past your time window.";
            apply=()->{
                Pace fresh=pace(view,tasks);
                boolean accepted=begin && card!=null && card.choice.task.id==t.id && card.valid();
                tasks.edit().putString(Pace.TIMER,fresh.timer(fresh.task(Integer.toString(t.id)),run)).apply();
                if(accepted)
                    card.record(Habits.Response.START);
            };
        } else {
            boolean timed=!manual.matches();
            int actual=timed?p.measured():TimePlan.minutes(manual.group(2));
            Staff.Task t=timed?p.active:p.task(manual.group(1));
            view.draft("done "+t.id);
            preview="Complete and record "+actual+" min?\n"+t.display(view.today)
                +"\nThree measured tasks with the same title or group adjust future plans.";
            apply=()->{
                SharedPreferences.Editor edit=tasks.edit().putString(view.key,view.value).putInt(Pace.SAMPLE+t.id,actual);
                if(t==p.active)edit.remove(Pace.TIMER);
                edit.apply();
            };
        }
        Map<String,?> snapshot=tasks.getAll();
        reviewPrompt(new AlertDialog.Builder(this).setTitle("Focus review").setMessage(preview)
            .setNegativeButton("Cancel",null).setPositiveButton("Confirm",(d,i)->{
                if(!snapshot.equals(tasks.getAll()) || SystemClock.elapsedRealtime()-p.now>=120000
                        || !java.time.LocalDate.now().equals(view.today)) {reply("Review expired. Try again.");return;}
                try {
                    apply.run();
                    Staff updated=new Staff(tasks.getAll(),view.today,SystemClock.elapsedRealtime());
                    Pace now=pace(updated,tasks);
                    int left=Pace.remaining(deadline,now.now);
                    if(q.equals("pause") || q.equals("finish") || manual.matches()) {
                        String message=q.equals("pause")?"Paused. ":"Task completed. ";
                        if(left>0)plan(updated,now,left,message);
                        else reply(message+(deadline==0?"":"Time window ended."));
                    } else if(q.equals("reset pace"))reply("Recorded durations erased.");
                    else if(q.equals("stop timing"))reply("Timing discarded.");
                    else answer("Focus",now.status(),now.status(),"Pause",()->staff("pause","pause"));
                } catch(IllegalArgumentException bad) {line(bad.getMessage(),DIM);}
            }));
    }
    private void staff(String raw,String query) {staff(raw,query,null,null,null);}
    private void staff(String raw,String query,FollowUp last,FollowUp.Request request,Offered card) {
        suggestion=null;
        if(speech!=null)speech.stop();
        shell.clear();lastReply="";correction="";justSaved=null;refreshDue();
        line("Ready.",DIM);
        SharedPreferences tasks=getSharedPreferences("tasks",MODE_PRIVATE);
        Staff view=new Staff(tasks.getAll(),java.time.LocalDate.now(),android.os.SystemClock.elapsedRealtime());
        try {
            if(request!=null) {
                raw=query=FollowUp.resolve(request,last,view,SystemClock.elapsedRealtime());
                if(query.isEmpty()) {quicker(last,view,tasks,"");return;}
            }
            if(Pace.handles(query)) {focus(query,view,tasks,card);return;}
            if(TimePlan.handles(query)) {
                java.time.ZonedDateTime now=java.time.ZonedDateTime.now();
                int budget=TimePlan.budget(query,now);
                resetWindow();
                deadline=SystemClock.elapsedRealtime()+budget*60000L;
                if(query.startsWith("plan until "))deadline+=(60000-now.getSecond()*1000L-now.getNano()/1000000L)%60000;
                plan(view,pace(view,tasks),budget,"");return;
            }
            if(query.equals("task help")) {line(Staff.HELP,INK);return;}
            if(query.equals("tasks") || query.equals("completed tasks")) {
                boolean completed=query.equals("completed tasks");
                String rows=view.list(completed);
                answer(completed?"Completed tasks":"Open tasks",rows,rows,null,null);
                return;
            }
            if(query.matches("brief me|morning briefing|briefing|what's next|what is next|what should i do next")) {
                boolean next=query.endsWith("next");
                List<String> prompts=new ArrayList<>();
                for(Schedule s:Prompts.all(this))if(s.due!=0 && !s.briefing())prompts.add(s.name);
                String first=view.open.isEmpty()?null:Integer.toString(view.open.get(0).id);
                if(first!=null && (next || view.open.size()==1 && prompts.isEmpty()))
                    suggestion=new FollowUp(view.open.get(0),view.today,SystemClock.elapsedRealtime(),0);
                MissionBoard board=!next && missionAdvice(view.today)?missionBoard(view.today,0):null;
                boolean missions=board!=null && board.first()!=null;
                String report=view.brief(prompts,next)+(missions?"\n\n"+board.brief():"");
                String spoken=view.brief(Collections.emptyList(),true)+(missions?" "+board.counts():"");
                answer(next?"Suggested next task":"Daily briefing",report,spoken,
                    first!=null?"Done #"+first:missions?"Resume":null,
                    first!=null?()->staff("done "+first,"done "+first):missions?missionResume(board,true):null);
                if(!next) {
                    for(Schedule s:Prompts.all(this))if(s.briefing() && s.due!=0)Prompts.reviewed(this,s.name);
                    refreshDue();
                }
                return;
            }
            view.draft(raw);
            if(request!=null && request.quicker)view.preview+="\nThen suggest a shorter task.";
            Pace current=pace(view,tasks);
            if(current.active!=null && view.key.equals("t/"+current.active.id)
                    && (view.value==null || Staff.Task.read(current.active.id,view.value).done!=null))
                view.preview+="\nTiming will be discarded. Use finish to record it.";
            Runnable cancelled=()->{
                if(last==null) {reply("No changes made.");return;}
                suggestion=last;
                reply("No changes made.\n"+view.original(last.id).display(view.today));
            };
            reviewPrompt(new AlertDialog.Builder(this).setTitle("Task review").setMessage(view.preview)
                .setOnCancelListener(d->cancelled.run())
                .setNegativeButton("Cancel",(d,i)->cancelled.run()).setPositiveButton(view.value==null?"Delete":"Confirm",(d,i)->{
                    try {
                        view.approve(tasks.getAll(),java.time.LocalDate.now(),android.os.SystemClock.elapsedRealtime());
                        SharedPreferences.Editor edit=tasks.edit().putInt("next",view.next);
                        if(view.value==null)edit.remove(view.key);else edit.putString(view.key,view.value);
                        int id=Integer.parseInt(view.key.substring(2));
                        Pace running=pace(view,tasks);
                        if(running.active!=null && running.active.id==id && (view.value==null || Staff.Task.read(id,view.value).done!=null))
                            edit.remove(Pace.TIMER);
                        edit.remove(Pace.SAMPLE+id);
                        edit.apply();
                        if(view.value==null) {reply("Task deleted.");return;}
                        Staff.Task saved=Staff.Task.read(id,view.value);
                        String message="Task #"+id+" saved.";
                        if(saved.done==null) {
                            long now=SystemClock.elapsedRealtime();
                            long until=last==null?0:last.deadline;
                            FollowUp updated=new FollowUp(saved,view.today,now,until,last==null?"":last.group);
                            if(request!=null && request.quicker) {
                                quicker(updated,new Staff(tasks.getAll(),view.today,now),tasks,message+"\n\n");return;
                            }
                            suggestion=updated;
                        }
                        reply(message+"\n"+saved.display(view.today));
                    } catch(IllegalArgumentException stale) {line(stale.getMessage(),DIM);}
                }));
        } catch(IllegalArgumentException bad) {line(bad.getMessage(),DIM);}
    }
    private void due() {
        workflow.clear();entry.removeCallbacks(expireWorkflow);
        stopExpert();
        exchange.clear();suggestion=null;
        refreshDue();
        List<String> names=new ArrayList<>();
        for(Schedule s:Prompts.all(this))if(s.due!=0)names.add(s.name);
        if(names.isEmpty()) {line("Nothing due right now.",DIM);return;}
        reviewPrompt(new AlertDialog.Builder(this).setTitle("Ready for review")
            .setItems(names.toArray(new String[0]),(d,i)->{
                String name=names.get(i);
                correction="";justSaved=null;
                refreshDue();
                for(Schedule s:Prompts.all(this))if(s.name.equals(name) && s.due!=0) {
                    if(s.briefing()) {
                        if(entry.length()>0 || shell.reviewing() || shell.awaitingInput()) {
                            line("Finish or cancel your current request first.",DIM);return;
                        }
                        staff("brief me","brief me");
                    } else if(s.personal()) {
                        askChange("Mark this reminder done?\n"+name,()->Prompts.reviewed(this,name));
                    } else {
                        if(entry.length()>0 || shell.reviewing() || shell.awaitingInput()) {
                            line("Finish or cancel your current request first.",DIM);return;
                        }
                        memory("run routine "+name);
                    }
                    return;
                }
                line("This prompt is no longer due.",DIM);
            }).setNegativeButton("Close",null));
    }
    private void askChange(String message,Runnable change) {
        reviewPrompt(new AlertDialog.Builder(this).setTitle("Routine prompts").setMessage(message)
            .setNegativeButton("Cancel",null).setPositiveButton("Confirm",(d,i)->{
                change.run();refreshDue();
            }));
    }
    private void alerts(boolean enable) {
        Prompts.prefs(this).edit().putBoolean("alerts",enable).apply();
        if(enable && android.os.Build.VERSION.SDK_INT>=33
                && checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=0) {
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},13);return;
        }
        alertStatus();
    }
    private void alertStatus() {
        refreshDue();
        line(Prompts.enabled(this)?"Phone alerts on. Android may delay delivery.":"In-app prompts only. Type due to check.",DIM);
    }
    @Override public void onRequestPermissionsResult(int code,String[] permissions,int[] results) {
        super.onRequestPermissionsResult(code,permissions,results);
        if(code==17) {
            if(results.length>0 && results[0]==0)line("Calendar access granted. Ask again to check availability.",DIM);
            else line("Calendar access off. Try agenda before 3 pm.",DIM);
            return;
        }
        if(code==16) {
            if(results.length>0 && results[0]==0) {wakePending=true;entry.post(this::startWake);}
            else line("Microphone access declined. Tap Talk or type instead.",DIM);
        }
        if(code==13) {
            if(results.length==0 || results[0]!=0)Prompts.prefs(this).edit().remove("alerts").apply();
            alertStatus();
        }
    }
    private boolean schedule(String q) {
        Schedule prior=justSaved;justSaved=null;
        if(!q.matches("(?:schedule|schedules|unschedule|due|prefer reminders at|enable alerts|disable alerts|remind me every|remind me daily|no,? make that)(?: .*)?"))return false;
        shell.clear();lastReply="";refreshDue();
        if(speech!=null)speech.stop();
        line("Routine prompts",DIM);
        try {
            if(q.equals("due"))due();
            else if(q.equals("schedules")) {
                StringBuilder list=new StringBuilder("Default time "+Prompts.preferred(this)
                    +(Prompts.enabled(this)?"\nPhone alerts enabled":"\nIn-app only. Try enable alerts."));
                for(Schedule s:Prompts.all(this))list.append("\n\n").append(s.describe()).append(s.due!=0?" (due)":"");
                reviewPrompt(new AlertDialog.Builder(this).setTitle("Schedules").setMessage(list).setPositiveButton("Close",null));
            } else if(q.equals("enable alerts") || q.equals("disable alerts")) {
                boolean enable=q.startsWith("enable");
                askChange(enable?"Allow generic phone notifications for routine reviews? Android may delay delivery. No routine will run automatically.":"Keep prompts inside Pocket Lab only?",()->alerts(enable));
            } else if(q.startsWith("prefer reminders at ")) {
                String time=Schedule.clock(q.substring("prefer reminders at ".length())).toString();
                askChange("Use "+time+" for new schedules without a time? Existing times stay unchanged.",()->{
                    Prompts.prefs(this).edit().putString(Schedule.DEFAULT,time).apply();reply("Default time saved.");
                });
            } else if(q.startsWith("unschedule ")) {
                String name=q.substring(11);
                if(!Prompts.prefs(this).contains(Schedule.PREFIX+name))throw new IllegalArgumentException("No such schedule.");
                askChange("Stop prompts for "+name+"?",()->{
                    Prompts.remove(this,name);reply("Schedule removed.");
                });
            } else if(q.equals("schedule help") || q.equals("schedule")) {
                line("remind me every day at 7 am to stretch\nremind me every monday to water plants\nno, make that Friday instead\n\nFor a saved routine named weekly\nschedule weekly daily at 9 am\nschedule weekly on monday at 14:30\nschedule weekly on change\nprefer reminders at 8 am\nschedules\ndue\nunschedule weekly\nenable alerts\ndisable alerts",INK);
            } else {
                Schedule s;
                if(q.startsWith("no")) {
                    if(prior==null)throw new IllegalArgumentException("Correct a schedule immediately after saving it.");
                    s=prior.correct(q,System.currentTimeMillis());
                } else s=Schedule.parse(q,memories.getAll(),Prompts.preferred(this),System.currentTimeMillis());
                boolean replace=Prompts.prefs(this).contains(Schedule.PREFIX+s.name);
                if(!replace && Prompts.all(this).size()>=32)throw new IllegalArgumentException("Remove a schedule first. Limit 32.");
                for(Schedule existing:Prompts.all(this))if(existing.name.equals(s.name) && (existing.personal()!=s.personal() || existing.briefing()!=s.briefing()))
                    throw new IllegalArgumentException("Unschedule the existing prompt with that name first.");
                askChange((replace?"Replace the existing schedule?":"Add a prompt?")+"\n"+s.describe()
                    +"\n"+(Prompts.enabled(this)?"Phone alerts may be delayed.":"In-app only. Type enable alerts for notifications.")
                    +"\nEvery run needs review.",()->{
                        s.last=System.currentTimeMillis();Prompts.save(this,s);justSaved=s;reply("Schedule saved. Type due to check.");
                    });
            }
        } catch(IllegalArgumentException e) {line(e.getMessage(),DIM);}
        return true;
    }
    private final Map<Integer,Long> deferred=new HashMap<>();
    private Offered offered;
    private SharedPreferences learning() {return getSharedPreferences("learning",MODE_PRIVATE);}
    private Habits habits() {
        long now=SystemClock.elapsedRealtime();
        deferred.values().removeIf(until->until<=now);
        return new Habits(learning().getAll(),deferred,java.time.LocalTime.now().getHour());
    }
    private final class Offered {
        final Pace shown;
        final Suggestion choice;
        final boolean automatic;
        final String key;
        Offered(Pace p,Suggestion s,boolean automatic,Habits model) {
            shown=p;choice=s;this.automatic=automatic;
            key=model.key(p.remainingWork(s.task));
        }
        boolean valid() {
            if(automatic && !workStyle().allowsSuggestions(java.time.LocalTime.now()))return false;
            return choice.validForReview(shown,currentPace(),deadline,planGroup,lastProject(),automatic,habits());
        }
        void record(Habits.Response response) {
            Habits current=habits();
            if(key!=null && current.enabled)
                learning().edit().putInt(key,current.updated(key,response)).apply();
        }
    }
    private void feedback(String q,Offered card) {
        shell.clear();exchange.clear();justSaved=null;
        if(q.equals("learning help")) {line(Habits.HELP,INK);return;}
        if(q.equals("my habits")) {line(habits().summary(),INK);return;}
        if(q.endsWith(" learning")) {
            boolean enable=q.equals("enable learning"),reset=q.equals("reset learning");
            line("Suggestion learning",DIM);
            reviewPrompt(new AlertDialog.Builder(this)
                .setTitle(enable?"Learn from suggestions?":reset?"Erase learned counts?":"Turn off learning and erase counts?")
                .setMessage(enable?"Store local counts of confirmed starts, later and skip by time of day and estimated length. No task names or history. Only equally urgent tasks with the same deadline can change order.":
                    "Also clears temporary skips. Tasks, measured pace and home suggestion settings stay unchanged.")
                .setNegativeButton("Cancel",null).setPositiveButton(enable?"Enable":"Erase",(d,i)->{
                    boolean on=enable || reset && habits().enabled;
                    SharedPreferences.Editor edit=learning().edit();
                    if(!enable) {edit.clear();deferred.clear();}
                    if(on)edit.putBoolean(Habits.ENABLED,true);
                    edit.apply();
                    reply(enable?"Learning on. Try suggest something.":on?"Counts and patterns erased. Learning on.":"Counts and patterns erased. Learning off.");
                }));
            return;
        }
        if(card==null || !card.valid()) {reply("Ask for a fresh task suggestion first.");return;}
        boolean later=!q.startsWith("skip");
        int minutes=later?15:5;
        deferred.put(card.choice.task.id,SystemClock.elapsedRealtime()+minutes*60000L);
        card.record(later?Habits.Response.LATER:Habits.Response.SKIP);
        String text="Set aside #"+card.choice.task.id+" for "+minutes+" min. Deadline unchanged.";
        answer("Suggestion paused",text,text,"Next",()->submit("suggest something"));
    }
    private SharedPreferences assistance() {return getSharedPreferences("suggestions",MODE_PRIVATE);}
    private SharedPreferences missionStore() {return getSharedPreferences("missions",MODE_PRIVATE);}
    private boolean missionAdvice(java.time.LocalDate day) {
        return MissionBoard.automatic(assistance().getAll(),day);
    }
    private MissionBoard missionBoard(java.time.LocalDate today,int budget) {
        return new MissionBoard(missionStore().getAll(),today,budget);
    }
    private Runnable missionResume(MissionBoard board,boolean automatic) {
        long shown=SystemClock.elapsedRealtime();
        return ()->{
            java.time.LocalDate today=java.time.LocalDate.now();
            if((automatic && (!missionAdvice(today) || !workStyle().allowsSuggestions(java.time.LocalTime.now()))) || !board.current(missionStore().getAll(),today,SystemClock.elapsedRealtime()-shown)) {
                reply("Suggestion changed or expired. Try mission briefing.");return;
            }
            submit("resume mission "+board.first().name);
        };
    }
    private SharedPreferences workSettings() {return getSharedPreferences("workStyle",MODE_PRIVATE);}
    private WorkStyle workStyle() {return new WorkStyle(workSettings().getAll());}
    private void preferences(String query) {
        shell.clear();exchange.clear();suggestion=null;offered=null;justSaved=null;
        SharedPreferences store=workSettings();
        try {
            if(query.equals("work preferences help")) {line(WorkStyle.HELP,INK);return;}
            if(query.equals("my work preferences") || query.equals("work preferences")) {
                line(workStyle().summary()+"\n\nTry work preferences help.",INK);return;
            }
            WorkStyle.Edit edit=new WorkStyle.Edit(query,store.getAll(),SystemClock.elapsedRealtime());
            line("Work preferences",DIM);
            reviewPrompt(new AlertDialog.Builder(this).setTitle("Save work preferences?")
                .setMessage(edit.preview).setNegativeButton("Cancel",null).setPositiveButton("Save",(d,i)->{
                    if(!edit.valid(store.getAll(),SystemClock.elapsedRealtime())) {reply("Review expired. Try again.");return;}
                    SharedPreferences.Editor out=store.edit().clear();
                    for(Map.Entry<String,String> e:edit.values.entrySet())out.putString(e.getKey(),e.getValue());
                    out.apply();
                    reply("Work preferences updated. Try plan my day.");
                }));
        } catch(IllegalArgumentException bad) {line(bad.getMessage(),DIM);}
    }
    private android.os.CancellationSignal calendarJob;
    private Availability.Request calendarRequest;
    private void stopCalendar() {
        if(calendarJob!=null) {calendarJob.cancel();calendarJob=null;}
    }
    private Availability.Request protection;
    private final Runnable protectTick=new Runnable() {
        public void run() {
            if(protection==null || !resumed)return;
            if(entry.length()!=0 || !hasWindowFocus() || wake!=null || wakePending) {
                context.postDelayed(this,5000);return;
            }
            checkAvailability(protection,true,true);
        }
    };
    private void stopProtection() {
        if(protection!=null)context.removeCallbacks(protectTick);
        protection=null;
    }
    private void calendarAgenda(String q) {
        shell.clear();exchange.clear();suggestion=null;offered=null;justSaved=null;
        if(q.equals("calendar help")) {line(Availability.HELP,INK);return;}
        java.time.ZonedDateTime now=java.time.ZonedDateTime.now();
        try {
            boolean protect=Protection.handles(q);
            Availability.Request request=protect?Protection.request(q,now):
                q.equals("refresh agenda")?calendarRequest:new Availability.Request(q,now);
            checkAvailability(request,protect,false);
        } catch(IllegalArgumentException bad) {reply(bad.getMessage());}
    }
    private void checkAvailability(Availability.Request request,boolean protect,boolean automatic) {
        java.time.ZonedDateTime now=java.time.ZonedDateTime.now();
        try {
            if(request.cutoff!=null) {
                showAvailability(request,now,Collections.emptyList(),protect,automatic);return;
            }
            if(checkSelfPermission(CalendarReader.PERMISSION)!=0) {
                if(automatic) {line("Calendar access off. Protection stopped.",DIM);return;}
                line("Calendar access off. Try agenda before 3 pm.",DIM);
                reviewPrompt(new AlertDialog.Builder(this).setTitle("Check calendar availability?")
                    .setMessage("Android grants broad calendar read access. Pocket checks availability on request and every 30 seconds while the protection view is open. No titles, locations, saved events or calendar edits. You can revoke access in Android settings.")
                    .setNegativeButton("Cancel",null).setPositiveButton("Continue",(d,i)->
                        requestPermissions(new String[]{CalendarReader.PERMISSION},17)));
                return;
            }
            int token=generation;
            android.os.CancellationSignal job=new android.os.CancellationSignal();
            if(!automatic)line("Checking busy times...",DIM);
            calendarJob=job;
            new Thread(()->{
                List<Availability.Block> result;
                try {result=CalendarReader.query(getContentResolver(),now,request.buffer,job);}
                catch(RuntimeException failed) {result=null;}
                List<Availability.Block> blocks=result;
                runOnUiThread(()->{
                    if(calendarJob!=job)return;
                    calendarJob=null;
                    if(!resumed || isDestroyed() || generation!=token)return;
                    java.time.ZonedDateTime fresh=java.time.ZonedDateTime.now();
                    if(blocks==null || !fresh.getZone().equals(now.getZone()) || !fresh.toLocalDate().equals(now.toLocalDate())
                            || checkSelfPermission(CalendarReader.PERMISSION)!=0) {
                        if(automatic) {line("Calendar unavailable. Protection stopped.",DIM);return;}
                        reply("Could not check availability. Try again or use agenda before 3 pm.");return;
                    }
                    try {showAvailability(request,fresh,blocks,protect,automatic);}
                    catch(IllegalArgumentException bad) {line("Could not build this agenda.",DIM);}
                });
            },"Pocket calendar").start();
        } catch(IllegalArgumentException bad) {
            if(automatic)line("Protection ended. "+bad.getMessage(),DIM);
            else reply(bad.getMessage());
        }
    }
    private void showAvailability(Availability.Request request,java.time.ZonedDateTime now,List<Availability.Block> blocks,
                                  boolean protect,boolean automatic) {
        WorkStyle style=workStyle();
        Availability free=new Availability(now,request,blocks,style);
        if(protect) {
            Pace p=currentPace();
            Protection plan=new Protection(free,now.getZone(),Agenda.ranked(p,missionBoard(p.list.today,0),habits(),style.active(now.toLocalTime())));
            if(automatic) {
                TextView body=(TextView)history.getChildAt(1);
                if(!plan.report.contentEquals(body.getText()))body.setText(plan.report);
                lastReply=plan.spoken;
            } else {
                answer("Schedule protection",plan.report,plan.spoken,"Stop",()->submit("stop schedule protection"));
                protection=request;
            }
            context.postDelayed(protectTick,30000);
            return;
        }
        calendarRequest=request;agendaWindow=null;
        String body=free.note,spoken=free.minutes==0?"No time available right now.":free.minutes+" minutes available.";
        if(free.minutes>0) {
            Pace p=currentPace();
            Agenda a=new Agenda(Agenda.ranked(p,missionBoard(p.list.today,0),habits(),style.active(now.toLocalTime())),free.minutes,style.pause);
            body+="\n\n"+a.report;spoken+=" "+a.spoken;
        }
        answer("Available time",body,spoken,"Refresh",()->submit("refresh agenda"));
    }
    private Agenda.Window agendaWindow;
    private void agenda(String q) {
        shell.clear();exchange.clear();suggestion=null;offered=null;justSaved=null;
        try {
            Pace p=currentPace();
            if(!q.equals("refresh agenda") && !q.equals("replan my day")) {
                agendaWindow=new Agenda.Window(q,java.time.ZonedDateTime.now(),p.now);
                calendarRequest=null;
            }
            if(agendaWindow==null) {reply("Try agenda for 30 minutes.");return;}
            int budget=agendaWindow.left(p.list.today,p.now);
            WorkStyle style=workStyle();
            java.time.ZonedDateTime now=java.time.ZonedDateTime.now();
            List<Agenda.Item> items=Agenda.ranked(p,missionBoard(p.list.today,0),habits(),style.active(now.toLocalTime()));
            if(style.bounded()) {
                Availability free=new Availability(now,style,budget);
                Protection plan=new Protection(free,now.getZone(),items,false);
                answer("Daily agenda",plan.report,plan.spoken,"Refresh",()->submit("refresh agenda"));
            } else {
                Agenda a=new Agenda(items,budget,style.pause);
                String hint=style.hint(now.toLocalTime());
                answer("Daily agenda",(hint.isEmpty()?"":hint+"\n\n")+a.report,a.spoken,"Refresh",()->submit("refresh agenda"));
            }
        } catch(IllegalArgumentException bad) {reply(bad.getMessage());}
    }
    private void coordinate(String q) {
        shell.clear();exchange.clear();suggestion=null;offered=null;justSaved=null;
        java.time.LocalDate today=java.time.LocalDate.now();
        SharedPreferences store=missionStore();
        if(q.equals("disable mission suggestions")) {
            assistance().edit().remove(MissionBoard.ENABLED).apply();
            reply("Mission suggestions off. Your missions are unchanged.");return;
        }
        if(q.equals("enable mission suggestions")) {
            line("Mission suggestions",DIM);
            reviewPrompt(new AlertDialog.Builder(this).setTitle("Include missions?")
                .setMessage("Show mission names and next steps on open, in daily briefings and as alternatives in time plans. Automatic cards stay silent. Quiet today pauses these suggestions. No new alerts.")
                .setNegativeButton("Cancel",null).setPositiveButton("Enable",(d,i)->{
                    assistance().edit().putBoolean(MissionBoard.ENABLED,true).apply();
                    homeScreen();
                }));
            return;
        }
        try {
            if(q.startsWith("set ") || q.startsWith("estimate ")) {
                MissionBoard.Edit edit=new MissionBoard.Edit(q,store.getAll(),today,SystemClock.elapsedRealtime());
                line("Mission details",DIM);
                reviewPrompt(new AlertDialog.Builder(this).setTitle("Update mission?").setMessage(edit.preview)
                    .setNegativeButton("Cancel",null).setPositiveButton("Save",(d,i)->{
                        if(!edit.valid(store.getAll(),java.time.LocalDate.now(),SystemClock.elapsedRealtime())) {
                            reply("Mission changed or review expired.");return;
                        }
                        store.edit().putString(edit.after.name,edit.after.encode()).apply();
                        reply("Updated. "+edit.preview);
                    }));
                return;
            }
            int minutes=q.startsWith("missions for ")?TimePlan.minutes(q.substring(13)):q.equals("stalled missions")?-1:0;
            MissionBoard board=missionBoard(today,minutes);
            answer(minutes>0?"Options for "+minutes+" min":minutes<0?"Stalled missions":"Mission briefing",
                board.list(),board.spoken(),board.first()==null?null:"Resume",
                board.first()==null?null:missionResume(board,false));
        } catch(IllegalArgumentException bad) {reply(bad.getMessage());}
    }
    private void homeScreen() {
        if(!workStyle().allowsSuggestions(java.time.LocalTime.now())) {
            suggestion=null;offered=null;lastReply="";
            show("Pocket Lab","What can I help with?",INK);
            home=true;return;
        }
        if(Suggestion.enabled(assistance().getAll(),java.time.LocalDate.now()) && offer(true,0))return;
        suggestion=null;lastReply="";
        java.time.LocalDate today=java.time.LocalDate.now();
        if(missionAdvice(today)) {
            MissionBoard board=missionBoard(today,0);
            if(board.proactive()) {
                Pace pace=currentPace();
                if(pace.active==null || pace.expired) {
                    show("Mission to review",board.top(),INK);
                    home=automaticCard=true;
                    shortcutTitle="Resume";shortcut=missionResume(board,true);
                    controls();return;
                }
            }
        }
        show("Try saying I have 20 minutes","What can I help with?",INK);
        home=true;
    }
    private Pace currentPace() {
        SharedPreferences tasks=getSharedPreferences("tasks",MODE_PRIVATE);
        long now=SystemClock.elapsedRealtime();
        Map<String,?> data=tasks.getAll();
        return new Pace(new Staff(data,java.time.LocalDate.now(),now),data,now,boot());
    }
    private String lastProject() {
        return getSharedPreferences("projects",MODE_PRIVATE).getString(Project.LAST,"");
    }
    private boolean offer(boolean automatic,int minutes) {
        Pace p=currentPace();
        if(minutes>0) {resetWindow();deadline=p.now+minutes*60000L;}
        Habits model=habits();
        Suggestion choice=Suggestion.pick(p,deadline,planGroup,lastProject(),automatic,model);
        if(choice==null) {
            if(!automatic)reply(deadline==0?"No other task to suggest right now.":Pace.remaining(deadline,p.now)==0?
                "Time window ended. Try suggest something for 15 minutes.":"No estimated task fits this window.");
            return false;
        }
        show(choice.heading,choice.body,INK);
        Offered card=new Offered(p,choice,automatic,model);
        if(choice.command.startsWith("start task "))offered=card;
        home=automaticCard=automatic;
        suggestion=new FollowUp(choice.task,p.list.today,p.now,deadline,planGroup);
        shortcutTitle=choice.label;
        shortcut=()->{
            if(!card.valid()) {
                suggestion=null;reply("Suggestion changed or expired. Ask for a new one.");return;
            }
            submit(choice.command);
        };
        lastReply=automatic?"":choice.heading+". "+choice.body;
        controls();
        if(!automatic)say(lastReply);
        return true;
    }
    private void assist(String q) {
        shell.clear();exchange.clear();suggestion=null;justSaved=null;
        SharedPreferences settings=assistance();
        if(q.endsWith(" help")) {line(Suggestion.HELP,INK);return;}
        if(q.equals("enable suggestions")) {
            line("Home suggestions",DIM);
            reviewPrompt(new AlertDialog.Builder(this).setTitle("Show a suggestion on open?")
                .setMessage("Pocket may show a private task title on the home screen using deadlines, timers, pace and your last saved project. No spoken alerts or notifications. Say disable suggestions to stop.")
                .setNegativeButton("Cancel",null).setPositiveButton("Enable",(d,i)->{
                    settings.edit().putBoolean(Suggestion.ENABLED,true).remove(Suggestion.QUIET).apply();
                    homeScreen();
                }));
        } else if(q.equals("disable suggestions")) {
            settings.edit().remove(Suggestion.ENABLED).apply();reply("Task suggestions off.");
        } else if(q.equals("quiet today")) {
            settings.edit().putString(Suggestion.QUIET,java.time.LocalDate.now().toString()).apply();
            reply("Home suggestions paused for today. Reminders are unchanged.");
        } else {
            try {offer(false,q.equals("suggest something")?0:TimePlan.minutes(q.substring("suggest something for ".length())));}
            catch(IllegalArgumentException e) {reply(e.getMessage());}
        }
    }
    private void project(String raw,String query,String result) {
        shell.clear();exchange.clear();suggestion=null;justSaved=null;correction="";
        lastReply="";
        if(speech!=null)speech.stop();
        line("Projects",DIM);
        SharedPreferences store=getSharedPreferences("projects",MODE_PRIVATE);
        try {
            if(query.equals("project help")) {line(Project.HELP,INK);return;}
            if(query.equals("projects")) {line(Project.list(store.getAll()),INK);return;}
            long now=SystemClock.elapsedRealtime();
            Project.Request request=new Project.Request(raw,store.getAll(),java.time.LocalDate.now(),now,result);
            Project item=request.project;
            if(!request.preview.isEmpty()) {
                boolean forget=request.action.equals("forget");
                reviewPrompt(new AlertDialog.Builder(this).setTitle("Project review").setMessage(request.preview)
                    .setOnCancelListener(d->reply("No changes made."))
                    .setNegativeButton("Cancel",(d,i)->reply("No changes made."))
                    .setPositiveButton(forget?"Forget":"Save",(d,i)->{
                        try {
                            Map<String,String> changes=request.approve(store.getAll(),java.time.LocalDate.now(),SystemClock.elapsedRealtime());
                            SharedPreferences.Editor edit=store.edit();
                            for(Map.Entry<String,String> change:changes.entrySet()) {
                                if(change.getValue()==null)edit.remove(change.getKey());
                                else edit.putString(change.getKey(),change.getValue());
                            }
                            edit.apply();
                            if(forget) {
                                if(planGroup.equals(item.name))resetWindow();
                                reply("Project forgotten. Tasks and times kept.");
                            } else {
                                String resume="resume project "+item.name;
                                answer("Project saved",item.name+"\nTry "+resume,"Project saved.","Resume",()->submit(resume));
                            }
                        } catch(IllegalArgumentException e) {reply(e.getMessage());}
                    }));
                return;
            }
            SharedPreferences tasks=getSharedPreferences("tasks",MODE_PRIVATE);
            Staff view=new Staff(tasks.getAll(),java.time.LocalDate.now(),now);
            resetWindow();
            if(request.action.equals("plan")) {
                if(item.minutes==0)throw new IllegalArgumentException("Try set project "+item.name+" to 20 minutes first.");
                planGroup=item.name;deadline=now+item.minutes*60000L;
                plan(view,pace(view,tasks),item.minutes,"");return;
            }
            String body=item.summary(view);
            Staff.Task first=view.open.isEmpty()?null:view.open.get(0);
            if(first!=null)suggestion=new FollowUp(first,view.today,now,0,item.name);
            String plan="plan project "+item.name;
            answer(item.name,body,first==null?"No open tasks.":"Start with "+first.display(view.today),
                first==null?null:item.minutes>0?"Plan":"Start #"+first.id,
                first==null?null:()->submit(item.minutes>0?plan:"start it"));
        } catch(IllegalArgumentException e) {reply(e.getMessage());}
    }
    private void memory(String raw) {
        shell.clear();
        lastReply="";
        controls();
        if(speech!=null)speech.stop();
        line("Personal memory",DIM);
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
                if(!m.routineName.isEmpty())Prompts.reviewed(this,m.routineName);
                refreshDue();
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
            boolean changed=!Objects.equals(memories.getString(m.name,null),m.value);
            edit.apply();
            if(changed)Prompts.edited(this,m.name,m.kind==Memory.Kind.DELETE);
            refreshDue();
            reply(m.kind==Memory.Kind.DELETE?"Memory forgotten.":"Memory saved on this device.");
        } catch(IllegalArgumentException e) {line(e.getMessage(),DIM);}
    }
    private SharedPreferences routes() {return getSharedPreferences(Router.STORE,MODE_PRIVATE);}
    private void expandPattern(Lesson.Family family) {
        Lesson.Expansion grant=family.evidence(shortcuts.getAll(),routes().getAll());
        if(routes().contains(family.key)) {reply("Expansion already saved. Check my routes.");return;}
        if(grant==null) {
            reply("Teach two different Dory phrases for "+family.action+" first. Check my routes for conflicts.");return;
        }
        long shown=SystemClock.elapsedRealtime();
        reviewPrompt(new AlertDialog.Builder(this).setTitle("Expand "+family.action+"?")
            .setMessage("You taught: "+grant.sources+". Also suggest "+family.action+" for: "+grant.extra+
                ". Only whole selections qualify. Each suggestion and calculation still needs your approval. "+
                "Remove with: forget expansion "+family.slug)
            .setNegativeButton("Cancel",null).setPositiveButton("Expand",(d,i)->{
                long age=SystemClock.elapsedRealtime()-shown;
                if(age<0 || age>=120000 || !grant.current(shortcuts.getAll(),routes().getAll(),false)) {
                    reply("Examples changed or expired. Check my routes.");return;
                }
                routes().edit().putString(family.key,grant.sources).apply();
                reply("Expanded "+family.action+" to "+grant.extra+".");
            }));
    }
    private void routing(String q) {
        shell.clear();exchange.clear();justSaved=null;
        if(q.equals("routing help")) {line(Router.HELP,INK);return;}
        if(q.equals("my routes")) {line(Router.summary(shortcuts.getAll(),routes().getAll()),INK);return;}
        Lesson.Family family=Lesson.Family.command(q);
        if(family!=null) {
            if(q.startsWith("expand ")) {expandPattern(family);return;}
            if(!routes().contains(family.key)) {reply("No such expansion.");return;}
            reviewPrompt(new AlertDialog.Builder(this).setTitle("Forget the "+family.action+" expansion?")
                .setMessage("Keep the individually taught words.")
                .setNegativeButton("Cancel",null).setPositiveButton("Forget",(d,i)->{
                    routes().edit().remove(family.key).apply();reply("Expansion forgotten.");
                }));
            return;
        }
        String forget=Lesson.forgetKey(q);
        if(forget!=null) {
            if(!routes().contains(forget)) {reply("No such Dory pattern.");return;}
            Lesson.Family affected=Lesson.Family.of(q.substring(15));
            reviewPrompt(new AlertDialog.Builder(this).setTitle("Forget the "+q.substring(15)+" pattern?")
                .setMessage("This also removes the related expansion. Other words and saved shortcuts stay on this device.")
                .setNegativeButton("Cancel",null).setPositiveButton("Forget",(d,i)->{
                    SharedPreferences.Editor edit=routes().edit().remove(forget);
                    if(affected!=null)edit.remove(affected.key);
                    edit.apply();
                    reply("Dory pattern forgotten.");
                }));
            return;
        }
        boolean enable=q.equals("enable routing"),reset=q.equals("reset routing");
        line("Personal routing",DIM);
        reviewPrompt(new AlertDialog.Builder(this)
            .setTitle(enable?"Learn your shortcuts?":reset?"Reset personal routing?":"Disable personal routing?")
            .setMessage(enable?"Count completed runs of taught shortcuts on this device. After two, exact requests go straight to input or review. Similar phrasing still asks first. No selections or answers are saved.":
                "Erase route counts and learned patterns and keep your taught shortcuts. Task preferences stay unchanged.")
            .setNegativeButton("Cancel",null).setPositiveButton(enable?"Enable":"Erase",(d,i)->{
                boolean on=enable || reset && Router.enabled(routes().getAll());
                SharedPreferences.Editor edit=routes().edit();
                if(!enable)edit.clear();
                if(on)edit.putBoolean(Router.ENABLED,true);
                edit.apply();
                reply(enable?"Personal routing on. Try routing help.":on?"Counts and patterns erased. Routing on.":"Counts and patterns erased. Routing off.");
            }));
    }
    private void learnPattern(Router route,long shown) {
        reviewPrompt(new AlertDialog.Builder(this).setTitle("Learn from "+route.phrase+"?")
            .setMessage("After two different matching examples, suggest "+route.command+
                " for similar wording. You still review each request. No selection or result is saved.")
            .setNegativeButton("Cancel",null).setPositiveButton("Learn",(d,i)->{
                if(SystemClock.elapsedRealtime()-shown>=120000) {reply("Example expired. Run it again.");return;}
                try {
                    int record=route.markExample(shortcuts.getAll(),routes().getAll());
                    routes().edit().putInt(route.key,record).apply();
                    reply("Example saved. Try my routes.");
                } catch(IllegalArgumentException e) {reply(e.getMessage());}
            }));
    }
    private void teachExpert(Lesson lesson,Router phrase,long shown) {
        AlertDialog.Builder dialog=new AlertDialog.Builder(this).setTitle("Teach the local expert?")
            .setMessage("Remember "+lesson.cue+" as "+lesson.action+" for similar whole-selection requests, "
                +"using fresh input. Pocket will ask before using it, without calling Dory. "
                +"Only the operation wording and action are saved on this device. Remove with: forget pattern "+lesson.cue)
            .setNegativeButton("Cancel",null)
            .setPositiveButton("Teach",(d,i)->{
                long elapsed=SystemClock.elapsedRealtime()-shown;
                if(elapsed<0 || elapsed>=120000 || !lesson.current(shortcuts.getAll(),routes().getAll(),false)) {
                    reply("Example changed or expired. Run it again.");return;
                }
                routes().edit().putString(lesson.key,lesson.action).apply();
                String message="Learned "+lesson.cue+" as "+lesson.action+".";
                Lesson.Family family=Lesson.Family.of(lesson.cue);
                if(family!=null && !routes().contains(family.key) && family.evidence(shortcuts.getAll(),routes().getAll())!=null)
                    answer("Pattern available",message+" Review more wording?",message,"Review",()->expandPattern(family));
                else reply(message+" Try my routes.");
            });
        if(phrase!=null && phrase.candidate!=null)
            dialog.setNeutralButton("Save phrase...",(d,i)->savePhrase(phrase,shown));
        reviewPrompt(dialog);
    }
    private void savePhrase(Router route,long shown) {
        long now=SystemClock.elapsedRealtime();
        if(now-shown>=120000 || !route.current(shortcuts.getAll(),routes().getAll())) {
            reply("Suggestion changed or expired. Ask again.");return;
        }
        AlertDialog.Builder dialog=new AlertDialog.Builder(this).setTitle("Save this phrase?")
            .setMessage(route.candidate.preview()+" Count this run toward direct review?"
                +(route.example?"\n\nSave + learn also suggests "+route.command+" for similar requests using "
                    +Distill.cue(route.phrase)+". Each still needs approval.":""))
            .setNegativeButton("Cancel",null)
            .setPositiveButton("Save",(d,i)->storePhrase(route,shown,false));
        if(route.example)dialog.setNeutralButton("Save + learn",(d,i)->storePhrase(route,shown,true));
        reviewPrompt(dialog);
    }
    private void storePhrase(Router route,long shown,boolean learn) {
        if(SystemClock.elapsedRealtime()-shown>=120000 || !route.current(shortcuts.getAll(),routes().getAll())) {
            reply("Suggestion changed or expired. Ask again.");return;
        }
        shortcuts.edit().putInt(route.key,route.index).apply();
        routes().edit().putInt(route.key,route.credit(learn)).apply();
        reply(learn?"Phrase and pattern saved. Try my routes.":"Phrase saved. One more approved run enables direct review.");
    }
    private void handoff(Owner action) {
        if(action.kind==Owner.Kind.TEACH || action.kind==Owner.Kind.FORGET)
            routes().edit().remove(action.key).apply();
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
        t.setTypeface(Typeface.DEFAULT); t.setTextSize(size); t.setLineSpacing(dp(2),1);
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
    private void answer(String heading,String body,String aloud,String label,Runnable action) {
        show(heading,body,INK);
        focusScreen=heading.equals("Focus");
        if(focusScreen)history.post(liveClock);
        shortcut=action;shortcutTitle=label;
        lastReply=aloud;
        controls();say(aloud);
    }
    private void line(String value,int color) {
        show("",value,color);
    }
    private void show(String heading,String body,int color) {
        stopCalendar();stopProtection();
        home=automaticCard=false;
        if(wake==null)offered=null;
        focusScreen=false;
        history.removeCallbacks(liveClock);
        shortcut=null;shortcutTitle=null;
        history.removeAllViews();
        if(!heading.isEmpty()) {
            TextView title=text(heading,GREEN,16);
            title.setTypeface(Typeface.DEFAULT,Typeface.BOLD);
            title.setPadding(0,0,0,dp(16));
            history.addView(title);
        }
        TextView t=text(body,color,body.length()<65?32:body.length()<190?24:19);
        t.setTypeface(Typeface.DEFAULT);t.setLineSpacing(dp(3),1);
        t.setTextIsSelectable(true);
        history.addView(t);
        scroll.scrollTo(0,0);
        controls();
    }
    private void controls() {
        boolean empty=entry.length()==0;
        quiet.setText(automaticCard?"Quiet today":"Later");
        quiet.setVisibility((automaticCard || offered!=null && wake==null) && empty?View.VISIBLE:View.GONE);
        send.setText(empty?(shortcut!=null?shortcutTitle:shell.reviewing()?"Run":shell.suggesting()?"Use":(shell.clarifying() || shell.inferredInput())?"Cancel":"Help"):"Enter");
        context.setVisibility(dueCount>0 || !shell.context().equals("No active data")?View.VISIBLE:View.GONE);
        context.setClickable(dueCount>0);
        context.setTextColor(dueCount>0?GREEN:DIM);
        context.setText(dueCount>0?dueCount+" due - tap to review":shell.context());
    }
    private boolean crossExpert(String raw,String query) {
        long now=SystemClock.elapsedRealtime();
        java.time.ZonedDateTime clock=java.time.ZonedDateTime.now();
        try {
            if(query.matches("/?clear|cancel|no")) {exchange.clear();return false;}
            if(!exchange.next().isEmpty() && !exchange.reviewing() && !exchange.waiting()
                    && query.matches("review|review calendar draft"))query=exchange.next();
            if(exchange.reviewing() && query.matches("run|confirm|yes")) {
                String result=exchange.approve(clock.toLocalDate(),now);
                shell.spending(exchange.selection(),result);
                String next=exchange.next();
                answer("Spending",result+(next.isEmpty()?"":"\n\nReview Calendar draft?"),result,
                    next.isEmpty()?null:"Review",next.isEmpty()?null:()->submit(next));
                return true;
            }
            if(!exchange.waiting() && Project.CAPTURE.matcher(query).matches()) {
                String result=exchange.checkpoint(shell.result(),clock.toLocalDate(),now);
                project(raw,query,result);return true;
            }
            String task=exchange.task(query,clock.toLocalDate(),now);
            if(task!=null) {
                exchange.clear();staff(task,Engine.key(task));return true;
            }
            if(!exchange.waiting() && Exchange.reminder(query)) {
                Owner event=exchange.draft(query,Prompts.preferred(this),clock,now);
                exchange.clear();
                String preview="Calendar draft for "+java.time.Instant.ofEpochMilli(event.start).atZone(clock.getZone())
                    .format(java.time.format.DateTimeFormatter.ofPattern("EEEE, MMM d, uuuu 'at' h:mm a",Locale.ENGLISH))
                    +"?\n"+event.title+"\n\nOpen a 30-minute draft. Set alerts and save in Calendar.";
                reply(preview);
                reviewPrompt(new AlertDialog.Builder(this).setTitle("Calendar review").setMessage(preview)
                    .setOnCancelListener(d->reply("No calendar draft opened."))
                    .setNegativeButton("Cancel",(d,i)->reply("No calendar draft opened."))
                    .setPositiveButton("Continue",(d,i)->{
                        long age=SystemClock.elapsedRealtime()-now;
                        if(age<0 || age>=120000 || event.start<=System.currentTimeMillis()
                            || !clock.getZone().equals(java.time.ZoneId.systemDefault())) {
                            reply("Calendar review expired. Ask again.");return;
                        }
                        handoff(event);
                    }));
                return true;
            }
            String message=exchange.route(raw,query,shell.expenses(),clock.toLocalDate(),now);
            if(message==null)return false;
            shell.clear();justSaved=null;
            if(exchange.reviewing())answer("Spending review",message,message,"Run",()->submit("run"));
            else answer("Expense input",message,message,"Cancel",()->submit("cancel"));
            return true;
        } catch(IllegalArgumentException bad) {
            exchange.clear();shell.submit("cancel");reply(bad.getMessage());return true;
        }
    }
    private LocalExpert activeExpert;
    private LocalExpert localExpert() {
        return new LocalExpert(new java.io.File(getApplicationInfo().nativeLibraryDir),getFilesDir(),getCacheDir());
    }
    private SharedPreferences expertPrefs() {return getSharedPreferences("expert",MODE_PRIVATE);}
    private void stopExpert() {
        if(activeExpert==null)return;
        activeExpert.cancel();activeExpert=null;
        line("Local expert stopped.",DIM);
    }
    private void expertSetting(String q) {
        shell.clear();
        if(q.equals("expert help")) {line(LocalExpert.HELP,INK);return;}
        if(q.equals("disable expert")) {
            expertPrefs().edit().clear().apply();reply("Local 4B expert off.");return;
        }
        if(q.equals("remove expert")) {
            reviewPrompt(new AlertDialog.Builder(this).setTitle("Remove local model?")
                .setMessage("Delete Pocket's private Dory copy and turn off escalation? Original files stay in place.")
                .setNegativeButton("Cancel",null).setPositiveButton("Remove",(d,i)->{
                    expertPrefs().edit().clear().apply();
                    reply(localExpert().remove()?"Local model removed.":"Could not remove model.");
                }));
            return;
        }
        if(android.os.Build.VERSION.SDK_INT<28) {reply("The optional expert needs Android 9 or later.");return;}
        if(q.equals("import expert") && localExpert().available()) {
            line("Choose the Dory 4B Q4_K_M GGUF file. Pocket needs 2.76 GB for a private copy.",DIM);
            try {startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                .putExtra(Intent.EXTRA_LOCAL_ONLY,true).setType("*/*"),23);}
            catch(ActivityNotFoundException e) {reply("File picker unavailable.");}
            return;
        }
        if(!localExpert().installed()) {reply("Optional arm64 runner and Dory model required. Small experts are available.");return;}
        if(q.equals("expert status")) {
            reply("Dory 4B installed. Ask Dory "+(expertPrefs().getBoolean("on",false)?"on.":"off."));return;
        }
        line("Local expert",DIM);
        reviewPrompt(new AlertDialog.Builder(this).setTitle("Enable Dory 4B?")
            .setMessage("When you ask Dory, this phone's CPU gets math phrases or operation words for word counts, weekday counts and category totals. No selections or history. Uses several GB of memory and may take seconds. Suggestions require review.")
            .setNegativeButton("Cancel",null).setPositiveButton("Enable",(d,i)->{
                expertPrefs().edit().putBoolean("on",true).putBoolean("reads",true).apply();reply("Local 4B expert enabled.");
            }));
    }
    private void escalate(String query) {
        LocalExpert job=localExpert();
        android.app.ActivityManager.MemoryInfo info=new android.app.ActivityManager.MemoryInfo();
        getSystemService(android.app.ActivityManager.class).getMemoryInfo(info);
        if(android.os.Build.VERSION.SDK_INT<28 || !job.installed() || info.lowMemory || info.availMem<4L*1024*1024*1024 || isPowerSave()) {
            reply("Local model unavailable or conserving resources. Rephrase or teach a shortcut.");return;
        }
        int token=generation;
        long started=SystemClock.elapsedRealtime();
        activeExpert=job;
        answer("Dory 4B","Checking the request on this phone...","","Cancel",this::stopExpert);
        entry.postDelayed(()->{if(activeExpert==job)stopExpert();},45000);
        new Thread(()->{
            String result;
            try {result=job.run(query);} catch(Exception e) {result="ERROR";}
            String action=result;
            runOnUiThread(()->{
                if(job!=activeExpert || !resumed || isDestroyed() || token!=generation)return;
                activeExpert=null;
                if(action.equals("ERROR"))reply("The local expert could not finish. Rephrase or teach a shortcut.");
                else if(action.equals("STOP"))reply("No supported match. Rephrase or teach a shortcut.");
                else {
                    shell.routing(routes().getAll(),SystemClock.elapsedRealtime());
                    shell.nicknames(shortcuts.getAll());
                    String message=shell.proposeDory(query,action);
                    answer("Dory 4B ("+(SystemClock.elapsedRealtime()-started)+" ms)",message,message,null,null);
                }
            });
        },"pocket-expert").start();
    }
    private boolean isPowerSave() {
        android.os.PowerManager power=getSystemService(android.os.PowerManager.class);
        return power.isPowerSaveMode() || android.os.Build.VERSION.SDK_INT>=29
            && power.getCurrentThermalStatus()>=android.os.PowerManager.THERMAL_STATUS_SEVERE;
    }
    private final Workflow workflow=new Workflow();
    private final Runnable expireWorkflow=()->{
        if(workflow.active()) {
            workflow.clear();
            line("Workflow expired. Start again.",DIM);
        }
    };
    private SharedPreferences planPreferences() {return getSharedPreferences("plan_choices",MODE_PRIVATE);}
    private void planSetting(String q) {
        shell.clear();exchange.clear();suggestion=null;offered=null;
        SharedPreferences prefs=planPreferences();
        if(q.equals("plan preferences")) {reply(PlanChoices.status(prefs.getAll()));return;}
        boolean enable=q.equals("enable plan learning");
        line("Plan preferences",DIM);
        reviewPrompt(new AlertDialog.Builder(this).setTitle(enable?"Learn spending preferences?":"Erase plan preferences?")
            .setMessage(enable?"Count completed spending plans locally to order the choices for Review my spending. No inputs or results saved. You still choose each time.":"Turn off ranking and erase the three counts. Saved workflows stay unchanged.")
            .setNegativeButton("Cancel",null)
            .setPositiveButton(enable?"Enable":"Erase",(d,i)->{
                if(enable)prefs.edit().putBoolean(PlanChoices.ENABLED,true).apply();
                else prefs.edit().clear().apply();
                reply(enable?"Plan learning on. Try plan preferences.":"Plan learning off. Counts erased.");
            }));
    }
    private void workflow(String raw) {
        entry.removeCallbacks(expireWorkflow);
        shell.clear();exchange.clear();justSaved=null;resetWindow();
        SharedPreferences store=getSharedPreferences("workflows",MODE_PRIVATE);
        SharedPreferences choices=planPreferences();
        Map<String,?> ranks=choices.getAll();
        workflow.preferences(ranks);
        SharedPreferences missions=missionStore();
        workflow.missions(missions.getAll());
        String text=workflow.submit(raw,store.getAll(),SystemClock.elapsedRealtime());
        Mission.Change update=workflow.takeMissionChange();
        if(update!=null) {
            if(!update.progress) {
                boolean forget=update.value==null;
                line(text,INK);
                reviewPrompt(new AlertDialog.Builder(this).setTitle(forget?"Forget mission?":"Save mission?")
                    .setMessage(update.description)
                    .setNegativeButton("Cancel",(d,i)->reply("No changes made."))
                    .setPositiveButton(forget?"Forget":"Save",(d,i)->{
                        if(!update.valid(missions.getAll(),java.time.LocalDate.now(),SystemClock.elapsedRealtime())) {
                            reply("Mission changed or expired. Ask again.");return;
                        }
                        if(forget) {
                            missions.edit().remove(update.name).apply();reply("Mission forgotten.");
                        } else {
                            missions.edit().putString(update.name,update.value).apply();
                            String resume="resume mission "+update.name;
                            answer("Mission saved","Try "+resume,"Mission saved.","Resume",()->submit(resume));
                        }
                    }));
                return;
            }
            if(!update.valid(missions.getAll(),java.time.LocalDate.now(),SystemClock.elapsedRealtime())) {
                workflow.clear();reply("Mission changed. Resume it again.");return;
            }
            missions.edit().putString(update.name,update.value).apply();
        }
        String choice=workflow.takeChoice();
        if(choice!=null && PlanChoices.enabled(ranks))
            choices.edit().putInt(choice,Math.min(99,PlanChoices.count(ranks,choice)+1)).apply();
        if(workflow.active())entry.postDelayed(expireWorkflow,120000);
        Exchange completed=workflow.takeComparison();
        if(completed!=null) {
            exchange=completed;
            if(!exchange.next().isEmpty()) {
                answer("Spending",text+"\n\nReview Calendar draft?",text,"Review",()->submit("review calendar draft"));
                return;
            }
        }
        Workflow.Change change=workflow.takeChange();
        if(change!=null) {
            boolean saving=change.value!=null;
            line(text,INK);
            reviewPrompt(new AlertDialog.Builder(this).setTitle(saving?"Save workflow?":"Forget workflow?")
                .setMessage(change.description+(saving?"\nOnly the name, actions and links are saved. Each step needs approval.":""))
                .setNegativeButton("Cancel",(d,i)->reply("Cancelled."))
                .setPositiveButton(saving?"Save":"Forget",(d,i)->{
                    if(!change.valid(store.getAll(),SystemClock.elapsedRealtime())) {
                        reply("Workflow changed or expired. Start again.");return;
                    }
                    if(saving)store.edit().putString(change.name,change.value).apply();
                    else store.edit().remove(change.name).apply();
                    reply(saving?"Saved. Try run workflow "+change.name+".":"Workflow forgotten.");
                }));
        } else if(workflow.active()) {
            String button=workflow.revised()?"Accept changes":workflow.fallback()?"Use available rows":
                workflow.offering()?"Start plan":workflow.reviewing()?"Run":workflow.canFinish()?"Finish example":"Cancel";
            answer(workflow.planned()?"Planner":"Workflow",text,text,button,()->submit(Engine.key(button)));
        } else reply(text);
    }
    private boolean previousShellTurn;
    private void submit(String raw) {
        stopExpert();
        if(raw.length()>32768){line("Input is too long. Use Tools for files.",DIM);return;}
        if(!raw.isEmpty() && raw.trim().isEmpty()) return;
        if(raw.isEmpty()) raw=shell.reviewing()?"run":shell.suggesting()?"yes":(shell.clarifying() || shell.inferredInput())?"cancel":"help";
        if(!previousShellTurn)shell.forgetReference();
        previousShellTurn=false;
        generation++;
        entry.setText("");
        getSystemService(InputMethodManager.class).hideSoftInputFromWindow(entry.getWindowToken(),0);
        entry.clearFocus();
        stopWake();
        if(speech!=null)speech.stop();
        lastReply="";
        String previous=correction;correction="";
        String query=Engine.key(raw).replaceFirst("[?.]$","");
        stopCalendar();
        stopProtection();
        if(query.equals("stop schedule protection") && !shell.awaitingInput() && !exchange.waiting() && !workflow.active()) {
            reply("Schedule protection off. Tasks and calendar unchanged.");return;
        }
        if(!workflow.active() && !shell.awaitingInput() && !exchange.waiting()) {
            if(WorkStyle.handles(query)) {preferences(query);return;}
            if(Protection.handles(query) || Availability.handles(query)) {calendarAgenda(query);return;}
            if(calendarRequest!=null && (query.equals("refresh agenda") || query.equals("replan my day"))) {
                calendarAgenda("refresh agenda");return;
            }
        }
        if(!workflow.active() && !shell.awaitingInput() && !exchange.waiting() && Agenda.handles(query)) {
            agenda(query);return;
        }
        if(!workflow.active() && !shell.awaitingInput() && !exchange.waiting() && MissionBoard.handles(query)) {
            coordinate(query);return;
        }
        if(!workflow.active() && !shell.awaitingInput() && !exchange.waiting() && PlanChoices.handles(query)) {
            planSetting(query);return;
        }
        if(!shell.awaitingInput() && !exchange.waiting() && workflow.handles(query)) {
            suggestion=null;offered=null;workflow(raw);return;
        }
        if(!shell.awaitingInput() && query.equals("hands free")) {handsFree();return;}
        Offered card=offered;offered=null;
        FollowUp last=suggestion;
        suggestion=null;
        if(!shell.awaitingInput()) {
            if(crossExpert(raw,query))return;
            if(query.matches("enable expert|disable expert|expert help|expert status|import expert|remove expert")) {expertSetting(query);return;}
            if(Router.handles(query)) {routing(query);return;}
            if(Habits.handles(query)) {feedback(query,card);return;}
            if(Suggestion.handles(query)) {assist(query);return;}
            if(Project.handles(query)) {project(raw,query,null);return;}
            FollowUp.Request request=FollowUp.parse(query);
            if(request!=null) {staff(raw,query,last,request,card);return;}
        }
        if(!shell.awaitingInput() && Staff.handles(query)) {staff(raw,query,null,null,card);return;}
        if(!shell.awaitingInput() && schedule(Schedule.normalize(query)))return;
        if((!shell.awaitingInput() || shell.inferredInput()) && query.startsWith("i meant ")) {
            shell.submit("cancel");controls();
            try {ownerReview(Owner.correct(previous,query,shortcuts.getAll()));}
            catch(IllegalArgumentException e) {reply(e.getMessage());}
            return;
        }
        if(!shell.awaitingInput() && Memory.handles(Engine.key(raw).replaceFirst("[?.]$",""))) {
            memory(raw);return;
        }
        if(raw.trim().matches("(?i)/?clear[?.]?")) {history.removeAllViews();resetWindow();}
        else line("> "+(raw.length()>200?raw.substring(0,200)+"…":raw),GREEN);
        Map<String,?> prefs=shortcuts.getAll();
        shell.nicknames(prefs);
        shell.routing(routes().getAll(),SystemClock.elapsedRealtime());
        if(!shell.awaitingInput()) {
            try {
                Owner action=Owner.parse(raw.trim(),prefs,shell.result());
                if(action!=null) {shell.submit("cancel");ownerReview(action);return;}
            } catch(IllegalArgumentException e) {shell.submit("cancel");reply(e.getMessage());return;}
        }
        boolean running=shell.reviewing() && query.matches("run|confirm|yes");
        boolean wasWaiting=shell.awaitingInput();
        previousShellTurn=true;
        if(!wasWaiting && query.equals("ask dory")) {
            if(!expertPrefs().getBoolean("on",false)) {reply("Enable expert first. The local suggestion still works without Dory.");return;}
            String request=shell.doryCandidate();
            if(request==null) {reply("Ask Dory while a local suggestion is on screen.");return;}
            if(ReadIntent.match(request)!=null && !expertPrefs().getBoolean("reads",false)) {
                reply("Math only. Use enable expert to review the new read options.");return;
            }
            shell.beginDory();escalate(request);return;
        }
        String answer=shell.submitLocal(raw);
        if(answer.startsWith("Local suggestion: ") && expertPrefs().getBoolean("on",false)
                && (ReadIntent.match(query)==null || expertPrefs().getBoolean("reads",false)))
            answer+=" Say ask Dory for a second opinion.";
        Router done=shell.takeCredit();
        Lesson lesson=shell.takeLesson();
        if(done!=null && done.candidate==null && done.current(shortcuts.getAll(),routes().getAll()))
            routes().edit().putInt(done.key,done.credit()).apply();
        if(running && !shell.result().isEmpty())
            exchange.completed(shell.mode(),java.time.LocalDate.now(),SystemClock.elapsedRealtime());
        if((shell.missed() || answer.startsWith("Unsure.") || shell.suggesting() || !wasWaiting && shell.inferredInput())
                && Engine.teachable(query))correction=query;
        if(shell.clarifying()) {
            reply(answer);
            Clarification shown=shell.question();
            LinearLayout choices=new LinearLayout(this);
            choices.setPadding(0,dp(16),0,0);
            for(boolean first:new boolean[]{true,false}) {
                String label=shown.label(first);
                cell(choices,button(label,false,v->{
                    if(shell.question()==shown && entry.length()==0)submit(label);
                }),1);
            }
            history.addView(choices);
        } else if(lesson!=null) {
            long shown=SystemClock.elapsedRealtime();
            answer("Result",answer,answer,"Teach expert",()->teachExpert(lesson,done,shown));
        } else if(done!=null && done.candidate!=null) {
            long shown=SystemClock.elapsedRealtime();
            answer("Result",answer,answer,"Save phrase",()->savePhrase(done,shown));
        } else if(done!=null && done.canLearn()) {
            long shown=SystemClock.elapsedRealtime();
            answer("Result",answer,answer,"Learn pattern",()->learnPattern(done,shown));
        } else reply(answer);
    }
    private void say(String s) {
        if(!resumed || wake!=null || !spoken || !ready || s.isEmpty() || isFinishing() || isDestroyed())return;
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
            .setMessage("Spoken replies may include private task names and results. Your Android speech engine receives the text. Pocket Lab selects an offline English voice for this session.")
            .setPositiveButton("Enable",(d,i)->enableSpeech()).setNegativeButton("Cancel",null).show();
    }
    private void listen() {
        stopExpert();
        stopWake();
        if(speech!=null)speech.stop();
        if(entry.length()>0) {line("Send or clear your typed command first.",DIM);return;}
        if(!voiceConsent) {
            new AlertDialog.Builder(this).setTitle("Use voice commands?")
                .setMessage("Your speech app may use the network. Speak a request, then tap Talk again and say confirm to run it. To hear replies, turn on Speak.")
                .setPositiveButton("Continue",(d,i)->{voiceConsent=true;listen();})
                .setNegativeButton("Cancel",null).show();
            return;
        }
        home=false; // Keep the visible reference stable while the speech provider is in front.
        voiceGeneration=generation;
        Intent i=new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE,"en-US")
            .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE,true)
            .putExtra(RecognizerIntent.EXTRA_PROMPT,(shell.reviewing() || exchange.reviewing() || workflow.reviewing())?"Confirm or cancel":"Speak your command");
        try {startActivityForResult(i,1);}
        catch(ActivityNotFoundException | SecurityException e) {voiceGeneration=-1;line("Speech recognition unavailable. Type a command below.",DIM);}
    }
    @Override protected void onActivityResult(int code,int result,Intent data) {
        super.onActivityResult(code,result,data);
        if(code==23) {
            if(result!=RESULT_OK || data==null || data.getData()==null || !"content".equals(data.getScheme())) {
                reply("Import cancelled.");return;
            }
            android.net.Uri uri=data.getData();
            LocalExpert job=localExpert();
            activeExpert=job;
            answer("Model setup","Copying and verifying Dory...","","Cancel",this::stopExpert);
            new Thread(()->{
                String status;
                try(java.io.InputStream src=getContentResolver().openInputStream(uri)) {
                    job.install(src);status="Dory verified. Ask for expert status.";
                } catch(Exception e) {status="Import failed. Check space and the Dory Q4_K_M file.";}
                String text=status;
                runOnUiThread(()->{if(activeExpert==job) {activeExpert=null;reply(text);}});
            },"pocket-import").start();
            return;
        }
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
        if(code!=1)return;
        int requested=voiceGeneration;
        voiceGeneration=-1;
        if(result!=RESULT_OK || data==null || requested!=generation)return;
        ArrayList<String> words=data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
        if(words==null||words.isEmpty()||words.get(0)==null||words.get(0).trim().isEmpty()||words.get(0).length()>256) {
            line("I didn't catch that. Try a shorter command.",DIM);return;
        }
        String recognized=words.get(0);
        entry.post(()->{if(resumed && !isDestroyed() && generation==requested)submit(recognized);});
    }
    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if(Prompts.OPEN.equals(intent.getAction()) && (pendingMemory==null || !pendingMemory.isShowing()) && entry.length()==0
                && !shell.reviewing() && !shell.awaitingInput())due();
    }
    @Override protected void onResume() {super.onResume();resumed=true;tick.run();if(focusScreen)liveClock.run();}
    @Override protected void onPause() {
        resumed=false;
        stopCalendar();
        if(protection!=null)line("Schedule protection stopped. Ask again to restart.",DIM);
        stopExpert();stopWake();context.removeCallbacks(tick);history.removeCallbacks(liveClock);super.onPause();
    }
    @Override protected void onStop() {
        if(voiceGeneration<0) {
            suggestion=null;
            if(workflow.active()) {
                workflow.clear();entry.removeCallbacks(expireWorkflow);
                line("Workflow closed. Start again.",DIM);
            }
            if(shell.forgetReference()) {line("Selection review closed. Start again.",DIM);controls();}
            if(shell.dismissExpert())line("Expert suggestion closed. Ask again.",DIM);
            if(exchange.waiting() || exchange.reviewing() || !exchange.next().isEmpty())
                line("Review closed. Ask again to continue.",DIM);
            exchange.clear();
        }
        if(pendingMemory!=null) {pendingMemory.dismiss();pendingMemory=null;}
        if(speech!=null)speech.stop();
        super.onStop();
    }
    @Override protected void onDestroy() {
        entry.removeCallbacks(expireWorkflow);
        if(speech!=null) {speech.shutdown();speech=null;}
        super.onDestroy();
    }
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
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
        scroll.setFillViewport(true);
        history.setGravity(Gravity.CENTER_VERTICAL);
        history.setPadding(dp(6),dp(14),dp(6),dp(14));scroll.addView(history);
        root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        context=text("",DIM,12);context.setPadding(0,dp(6),0,dp(8));root.addView(context);
        context.setOnClickListener(v->{if(dueCount>0)due();});
        LinearLayout buttons=new LinearLayout(this);
        talk=button("Talk",true,v->listen());talk.setTextSize(23);
        talk.setTypeface(Typeface.DEFAULT,Typeface.BOLD);
        talk.setMinHeight(dp(64));talk.setMinimumHeight(dp(64));
        cell(buttons,talk,1);
        wakeToggle=button("Hey Pocket",false,v->handsFree());
        cell(buttons,wakeToggle,0);buttons.setGravity(Gravity.CENTER_VERTICAL);
        root.addView(buttons);
        LinearLayout prompt=new LinearLayout(this);prompt.setGravity(Gravity.CENTER_VERTICAL);
        prompt.setPadding(0,dp(8),0,0);
        entry=new EditText(this);entry.setTextColor(INK);entry.setTextSize(16);
        entry.setHint("Or type here");entry.setHintTextColor(DIM);entry.setBackground(box(PANEL));
        entry.setPadding(dp(14),0,dp(8),0);
        entry.setMinHeight(dp(48));entry.setSingleLine(true);entry.setSaveEnabled(false);
        entry.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        entry.setImeOptions(EditorInfo.IME_ACTION_SEND|EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
        cell(prompt,entry,1);
        send=button("Help",false,v->{
            stopWake();
            if(entry.length()==0 && shortcut!=null)shortcut.run();
            else submit(entry.getText().toString());
        });
        quiet=button("Quiet today",false,v->submit(automaticCard?"quiet today":"later"));
        quiet.setVisibility(View.GONE);cell(prompt,quiet,0);
        cell(prompt,send,0);root.addView(prompt);
        entry.setOnFocusChangeListener((v,focused)->{if(focused)stopWake();});
        entry.setOnEditorActionListener((v,id,e)->{
            if(entry.length()>0 && (e==null || e.getAction()==KeyEvent.ACTION_DOWN))submit(entry.getText().toString());
            return true;
        });
        entry.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int start,int count,int after){}
            public void onTextChanged(CharSequence s,int start,int before,int count){}
            public void afterTextChanged(Editable e){
                generation++;
                if(protection!=null && calendarJob!=null)context.postDelayed(protectTick,5000);
                stopCalendar();stopExpert();controls();
            }
        });
        root.setFocusableInTouchMode(true);setContentView(root);root.requestFocus();
        show("Try saying I have 20 minutes","What can I help with?",INK);
        controls();
        if(state==null && Prompts.OPEN.equals(getIntent().getAction()))due();
        else home=true;
    }
}
