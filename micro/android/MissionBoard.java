package lab.pocket;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.regex.*;

/** Rank live missions without running steps or guessing how long they take. */
final class MissionBoard {
    static final String ENABLED="missionSuggestions";
    private static final Pattern EDIT=Pattern.compile("(?:set mission ([a-z ]+) due (.+)|estimate mission ([a-z]{2,16}(?: [a-z]{2,16})?) (.+))");
    static boolean handles(String q) {
        return q.matches("mission briefing|stalled missions|missions for .+|(?:enable|disable) mission suggestions|(?:estimate|set) mission(?: .*)?");
    }
    static boolean automatic(Map<String,?> settings,LocalDate today) {
        return Boolean.TRUE.equals(settings.get(ENABLED)) && !today.toString().equals(settings.get(Suggestion.QUIET));
    }
    private final List<Mission> ranked=new ArrayList<>(),finished=new ArrayList<>();
    private final List<String> invalid=new ArrayList<>();
    final LocalDate today;
    final int budget;
    private int active,stalled,overdue,unknown;
    MissionBoard(Map<String,?> records,LocalDate today,int budget) {
        this.today=today;this.budget=budget;
        for(String key:new TreeSet<>(records.keySet())) {
            Mission m;
            try {m=Mission.read(key,records.get(key));}
            catch(IllegalArgumentException bad) {invalid.add(key);continue;}
            if(m.finished()) {finished.add(m);continue;}
            active++;
            if(m.minutes==0)unknown++;
            if(stalled(m))stalled++;
            if(m.due!=null && m.due.isBefore(today))overdue++;
            if(budget<0 && !stalled(m))continue;
            if(budget>0 && (m.minutes==0 || m.minutes>budget))continue;
            ranked.add(m);
        }
        ranked.sort(Comparator.comparingInt(this::rank)
            .thenComparing(m->m.due,Comparator.nullsLast(Comparator.naturalOrder()))
            .thenComparing(m->m.day).thenComparing(m->m.name));
    }
    boolean stalled(Mission m) {return ChronoUnit.DAYS.between(m.day,today)>=3;}
    private int rank(Mission m) {
        if(m.due!=null && !m.due.isAfter(today.plusDays(1)))return 0;
        return stalled(m)?1:2;
    }
    List<Mission> activeMissions() {return Collections.unmodifiableList(ranked);}
    Mission first() {return ranked.isEmpty()?null:ranked.get(0);}
    boolean proactive() {return first()!=null && rank(first())<2;}
    boolean current(Map<String,?> live,LocalDate date,long age) {
        if(first()==null || !today.equals(date) || age<0 || age>=120000)return false;
        Mission m=new MissionBoard(live,date,budget).first();
        return m!=null && first().name.equals(m.name) && first().encode().equals(m.encode());
    }
    String reason(Mission m) {
        List<String> why=new ArrayList<>();
        if(m.due!=null)why.add(m.due.isBefore(today)?"overdue since "+m.due:m.due.equals(today)?"due today":
            m.due.equals(today.plusDays(1))?"due tomorrow":"due "+m.due);
        if(stalled(m))why.add(ChronoUnit.DAYS.between(m.day,today)+" days without progress");
        if(m.minutes>0)why.add(m.minutes+" min session");
        return String.join(", ",why);
    }
    String counts() {return active+(active==1?" active mission, ":" active missions, ")+overdue+" overdue, "+stalled+" stalled.";}
    String top() {
        if(first()==null)return "";
        String why=reason(first());
        return first().summary()+(why.isEmpty()?"":"\n"+why);
    }
    String spoken() {
        if(budget==0)return counts();
        if(budget<0)return stalled==1?"One stalled mission.":stalled+" stalled missions.";
        return ranked.isEmpty()?"No estimated session fits.":ranked.size()==1?"One mission fits.":
            ranked.size()+" missions fit individually.";
    }
    String brief() {
        if(active==0)return "";
        return counts()+"\n"+top()+"\nSay mission briefing for the full list.";
    }
    String list() {
        List<String> rows=new ArrayList<>();
        if(budget==0 && active>0)rows.add(counts()+"\nTry resume mission "+first().name);
        if(budget>0) {
            String header=ranked.isEmpty()?"No estimated session fits.":ranked.size()==1?"One mission fits.":
                ranked.size()+" missions fit individually. Choose one.";
            if(unknown>0)header+="\n"+unknown+" without estimates. Try estimate mission atlas 10 minutes.";
            rows.add(header);
        }
        for(Mission m:ranked) {
            String why=reason(m);
            rows.add(m.summary()+(why.isEmpty()?"":"\n"+why));
        }
        if(budget==0) {
            for(Mission m:finished)rows.add(m.summary());
            for(String key:invalid)rows.add(key+" (invalid)");
        }
        return rows.isEmpty()?(budget<0?"No missions stalled for three days.":"No missions. Try mission help."):String.join("\n\n",rows);
    }
    static final class Edit {
        final Mission before,after;
        final String preview;
        private final LocalDate day;
        private final long opened;
        private boolean used;
        Edit(String query,Map<String,?> records,LocalDate today,long now) {
            Matcher matcher=EDIT.matcher(query);
            if(!matcher.matches())throw new IllegalArgumentException("Try set mission atlas due Friday or estimate mission atlas 10 minutes.");
            boolean deadline=matcher.group(1)!=null;
            String key=matcher.group(deadline?1:3);
            String value=matcher.group(deadline?2:4);
            if(!deadline && !records.containsKey(key) && key.contains(" ")) {
                int cut=key.indexOf(' ');
                value=key.substring(cut+1)+" "+value;key=key.substring(0,cut);
            }
            before=Mission.read(key,records.get(key));
            if(before.finished())throw new IllegalArgumentException("Mission already complete.");
            LocalDate due=deadline?(value.equals("none")?null:Staff.date(value,today)):before.due;
            int minutes=deadline?before.minutes:value.equals("none")?0:TimePlan.minutes(value);
            after=new Mission(key,before.ids,before.done,before.day,due,minutes);
            day=today;opened=now;
            preview=key+"\n"+(due==null?"No deadline":"Due "+due)+"\n"
                +(minutes==0?"No session estimate":minutes+" minutes per session")+"\nNo alarm or calendar event.";
        }
        boolean valid(Map<String,?> records,LocalDate today,long now) {
            if(used || !today.equals(day) || now<opened || now-opened>=120000 ||
                    !before.encode().equals(records.get(before.name)))return false;
            used=true;return true;
        }
    }
}
