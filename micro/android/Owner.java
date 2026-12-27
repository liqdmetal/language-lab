package lab.pocket;

import java.time.*;
import java.util.*;
import java.util.regex.*;

/** Only explicit owner commands can create a handoff or edit preferences. */
final class Owner {
    enum Kind { TEACH, FORGET, TIMER, EVENT, FILE }
    final Kind kind;
    final String key,title;
    final int value;
    final long start;
    private Owner(Kind k,String key,String title,int value,long start) {
        this.kind=k;this.key=key;this.title=title;this.value=value;this.start=start;
    }
    static Owner reminder(Owner draft,String title) {
        if(draft.kind!=Kind.EVENT)throw new IllegalArgumentException("Review the reminder time.");
        return new Owner(Kind.EVENT,"",title,0,draft.start);
    }
    String preview() {
        switch(kind) {
            case TIMER:return "Open Clock for a "+value+" minute timer? Clock may start it immediately.";
            case EVENT:return "Open a 30 minute calendar draft for "+title+" at "+Instant.ofEpochMilli(start).atZone(ZoneId.systemDefault())+"? Set alerts and save in Calendar.";
            case FILE:return "Open the file picker to save this result?\n"+title;
            case FORGET:return "Forget "+key.substring(2)+" on this device?";
            default:return "Remember "+key.substring(2)+" as "+title+" on this device?";
        }
    }
    private static String lookup(Map<String,?> prefs,String phrase) {
        String found=null;
        for(int d=1;d<=6;d++) {
            String k=d+"/"+phrase;
            if(!prefs.containsKey(k)) continue;
            if(found!=null) throw new IllegalArgumentException("Several tools know that nickname. Choose one in Tools.");
            found=k;
        }
        return found;
    }
    static String known(Map<String,?> prefs,String phrase) {
        if(!Engine.teachable(phrase))return null;
        String k=lookup(prefs,phrase);
        if(k==null || !(prefs.get(k) instanceof Integer))return null;
        int d=k.charAt(0)-'0', i=(Integer)prefs.get(k);
        if(i<0 || i>=Engine.EXAMPLES[d].length-(d==6?1:0))return null;
        return Engine.EXAMPLES[d][i];
    }
    static Owner correct(String previous,String q,Map<String,?> prefs) {
        if(previous.isEmpty() || !Engine.teachable(previous) || !q.startsWith("i meant "))
            throw new IllegalArgumentException("Correct a short unmatched phrase immediately, or use teach.");
        return parse("teach "+previous+" means "+q.substring(8),prefs,"");
    }
    static Owner parse(String raw,Map<String,?> prefs,String result) {
        String q=Engine.key(raw).replaceFirst("[?.]$","");
        if(q.equals("save result")) {
            if(result.isEmpty())throw new IllegalArgumentException("Run a calculation first.");
            return new Owner(Kind.FILE,"",result,0,0);
        }
        Matcher reminder=Pattern.compile("(?i)remind me (today|tomorrow) at (1[0-2]|[1-9])(?::([0-5][0-9]))? ?(am|pm) to (.{1,100})").matcher(raw);
        if(reminder.matches()) {
            int hour=Integer.parseInt(reminder.group(2))%12+(reminder.group(4).equalsIgnoreCase("pm")?12:0);
            int minute=reminder.group(3)==null?0:Integer.parseInt(reminder.group(3));
            LocalDate day=LocalDate.now().plusDays(reminder.group(1).equalsIgnoreCase("tomorrow")?1:0);
            return parse(String.format(Locale.ROOT,"event %s %02d:%02d %s",day,hour,minute,reminder.group(5)),prefs,result);
        }
        if(q.startsWith("remind me "))throw new IllegalArgumentException("Try remind me tomorrow at 3 pm to call the shop");
        Matcher m=Pattern.compile("(?:set (?:a )?)?timer (?:for )?([1-9][0-9]{0,2}|[a-z]+) minutes?").matcher(q);
        if(m.matches()) {
            String value=Shell.numbers(m.group(1));
            if(value==null || value.equals("0"))throw new IllegalArgumentException("Use a timer from 1 to 999 minutes.");
            return new Owner(Kind.TIMER,"","",Integer.parseInt(value),0);
        }
        m=Pattern.compile("(?i)event (\\d{4}-\\d\\d-\\d\\d) (\\d\\d:\\d\\d) (.{1,100})").matcher(raw);
        if(m.matches()) {
            try {
                LocalDateTime local=LocalDateTime.parse(m.group(1)+"T"+m.group(2));
                List<ZoneOffset> offsets=ZoneId.systemDefault().getRules().getValidOffsets(local);
                if(offsets.size()!=1)throw new IllegalArgumentException("Choose a time outside the clock change.");
                return new Owner(Kind.EVENT,"",m.group(3),0,local.toInstant(offsets.get(0)).toEpochMilli());
            } catch(DateTimeException ex) {throw new IllegalArgumentException("Check the event date and time.");}
        }
        if(q.startsWith("event "))throw new IllegalArgumentException("Try event 2028-05-12 14:30 Team meeting");
        if(q.startsWith("forget ")) {
            String key=lookup(prefs,q.substring(7));
            if(key==null)throw new IllegalArgumentException("Unknown nickname.");
            return new Owner(Kind.FORGET,key,"",0,0);
        }
        if(!q.startsWith("teach "))return null;
        m=Pattern.compile("teach ([a-z ]+?) (?:means|=) ([a-z ]+)").matcher(q);
        if(!m.matches())throw new IllegalArgumentException("Try teach morning check means average");
        String phrase=m.group(1);
        if(!Engine.teachable(phrase) || phrase.matches("(help|run|yes|no|confirm|use suggestion|add|add up|clear|cancel|timer|event|teach|forget|save|remember|recall|memories|schedule|schedules|unschedule|due|prefer|i meant)( .*)?"))
            throw new IllegalArgumentException("Choose a new nickname of 2 to 40 letters and spaces.");
        for(int d=1;d<=6;d++)if(Engine.predict(d,phrase)!=0)throw new IllegalArgumentException("That command already exists.");
        String old=lookup(prefs,phrase);
        if(old==null && prefs.size()>=50)throw new IllegalArgumentException("Forget a nickname first.");
        for(int d=1;d<=6;d++)for(int i=0;i<Engine.EXAMPLES[d].length-(d==6?1:0);i++) {
            String name=Engine.EXAMPLES[d][i];
            if(name.equalsIgnoreCase(m.group(2))) {
                if(old!=null && !old.equals(d+"/"+phrase))throw new IllegalArgumentException("Forget the old nickname first.");
                return new Owner(Kind.TEACH,d+"/"+phrase,name,i,0);
            }
        }
        throw new IllegalArgumentException("Use an action name from Tools.");
    }
}
