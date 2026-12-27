package lab.pocket;

import android.app.*;
import android.content.*;
import java.time.*;
import java.util.*;

/** One inexact alarm for all routines, and one generic notification with no owner data. */
public final class Prompts extends BroadcastReceiver {
    static final String CHANNEL="routine_reviews", OPEN="lab.pocket.REVIEW_DUE";
    private static final int ID=130;
    static SharedPreferences prefs(Context c) {return c.getSharedPreferences("prompts",Context.MODE_PRIVATE);}
    static String preferred(Context c) {return prefs(c).getString(Schedule.DEFAULT,"09:00");}
    static List<Schedule> all(Context c) {
        List<Schedule> rows=new ArrayList<>();
        for(Map.Entry<String,?> entry:prefs(c).getAll().entrySet())
            if(entry.getKey().startsWith(Schedule.PREFIX))
                rows.add(Schedule.load(entry.getKey(),(String)entry.getValue()));
        rows.sort(Comparator.comparing(s->s.name));
        return rows;
    }
    static boolean enabled(Context c) {
        NotificationManager nm=c.getSystemService(NotificationManager.class);
        NotificationChannel channel=nm.getNotificationChannel(CHANNEL);
        return prefs(c).getBoolean("alerts",false) && nm.areNotificationsEnabled()
            && (channel==null || channel.getImportance()!=NotificationManager.IMPORTANCE_NONE);
    }
    static void save(Context c,Schedule s) {
        prefs(c).edit().putString(Schedule.PREFIX+s.name,s.encode()).apply();
        refresh(c);
    }
    static void remove(Context c,String name) {
        prefs(c).edit().remove(Schedule.PREFIX+name).apply();
        refresh(c);
    }
    static void reviewed(Context c,String name) {
        for(Schedule s:all(c))if(s.name.equals(name)) {
            s.due=0;save(c,s);return;
        }
    }
    static void edited(Context c,String key,boolean deleted) {
        SharedPreferences.Editor edit=prefs(c).edit();
        for(Schedule s:all(c)) {
            if(s.personal() || s.briefing())continue;
            if(s.name.equals(key) || (deleted && s.source.equals(key)))edit.remove(Schedule.PREFIX+s.name);
            else if(s.source.equals(key)) {
                s.changed(key,System.currentTimeMillis());
                edit.putString(Schedule.PREFIX+s.name,s.encode());
            }
        }
        edit.apply();
        refresh(c);
    }
    static int refresh(Context c) {
        long now=System.currentTimeMillis(), next=Long.MAX_VALUE, latest=0;
        int count=0;
        Map<String,?> data=c.getSharedPreferences("personal",Context.MODE_PRIVATE).getAll();
        SharedPreferences p=prefs(c);
        SharedPreferences.Editor edit=p.edit();
        for(Schedule s:all(c)) {
            if(!s.valid(data)) {edit.remove(Schedule.PREFIX+s.name);continue;}
            String before=s.encode();
            next=Math.min(next,s.refresh(now,ZoneId.systemDefault()));
            if(!before.equals(s.encode()))edit.putString(Schedule.PREFIX+s.name,s.encode());
            if(s.due!=0) {count++;latest=Math.max(latest,s.due);}
        }
        NotificationManager nm=c.getSystemService(NotificationManager.class);
        boolean notify=enabled(c);
        if(!notify || count==0) {
            nm.cancel(ID);
            edit.remove("posted");
        } else if(latest>p.getLong("posted",0)) {
            NotificationChannel channel=new NotificationChannel(CHANNEL,"Routine reviews",NotificationManager.IMPORTANCE_DEFAULT);
            channel.setLockscreenVisibility(Notification.VISIBILITY_PRIVATE);
            nm.createNotificationChannel(channel);
            PendingIntent open=PendingIntent.getActivity(c,ID,new Intent(c,Console.class).setAction(OPEN)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP),PendingIntent.FLAG_IMMUTABLE);
            Notification n=new Notification.Builder(c,CHANNEL).setSmallIcon(android.R.drawable.ic_popup_reminder)
                .setContentTitle("Pocket Lab").setContentText("A reminder is ready for review.")
                .setVisibility(Notification.VISIBILITY_PRIVATE).setContentIntent(open)
                .setTimeoutAfter(latest+Schedule.LIFE-now).setAutoCancel(true).build();
            try {nm.notify(ID,n);edit.putLong("posted",latest);}
            catch(SecurityException denied) {edit.remove("posted");}
        }
        edit.apply();
        AlarmManager am=c.getSystemService(AlarmManager.class);
        PendingIntent tick=PendingIntent.getBroadcast(c,ID,new Intent(c,Prompts.class),PendingIntent.FLAG_IMMUTABLE);
        if(notify && next!=Long.MAX_VALUE)am.setWindow(AlarmManager.RTC_WAKEUP,next,15*60*1000L,tick);
        else am.cancel(tick);
        return count;
    }
    @Override public void onReceive(Context c,Intent intent) {refresh(c);}
}
