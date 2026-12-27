package lab.pocket;

import java.util.*;
import java.util.regex.*;

/** Two demonstrations, one named sequence. Only fixed operation IDs cross the storage boundary. */
final class Workflow {
    static final String HELP="learn workflow weekly\nsum: 12 18\nrun\ncount words: sample note\nrun\nfinish example\n\n"
        +"Repeat the same actions with different inputs. Confirm Save, then say run workflow weekly.\n"
        +"Each step asks for new data and approval. Say cancel to exit.\n\nworkflows\nforget workflow weekly";
    private static final Pattern COMMAND=Pattern.compile("(learn|run|forget) workflow ([a-z]{2,16}(?: [a-z]{2,16})?)");
    private static final int LIMIT=20;
    private static final class Step {
        final int mode;
        final String title,id;
        Step(int mode,String title) {
            this.mode=mode;this.title=title;id=Engine.key(title).replace(' ','-');
        }
    }
    // This list is the on-disk vocabulary. A renamed or missing action fails
    // closed. Adding an action to Tools never authorizes it for replay.
    private static final Map<String,Step> STEPS=new TreeMap<>();
    private static void allow(int mode,String... titles) {
        for(String title:titles) {
            Step step=new Step(mode,title);
            if(Arrays.asList(Engine.EXAMPLES[mode]).contains(title) && Engine.predict(mode,title)>0)
                STEPS.put(step.id,step);
        }
    }
    static {
        allow(1,"Sum","Average","Minimum","Maximum","Median","Range","Budget left","Budget used");
        allow(2,"Count links","Count buttons");
        allow(3,"Count enabled controls","Count disabled controls");
        allow(4,"Count words","Count nonblank lines","Duplicate lines","Extract dates","Text brief");
        allow(5,"Days between","Weekdays","Due day","Weekly dates","Deadline brief");
        allow(6,"Category totals","Recurring","Spend report");
    }
    private final List<Step> steps=new ArrayList<>();
    private final List<String> samples=new ArrayList<>();
    private String name,original,selection;
    private int index;
    private boolean repeat,playing;
    private Step pending;
    private Plan preview;
    private long started;
    boolean active() {return name!=null;}
    boolean reviewing() {return preview!=null;}
    boolean canFinish() {return active() && !playing && !repeat && pending==null && index>=2;}
    boolean handles(String q) {
        return active() || q.matches("workflows|workflow help|(?:learn|run|forget) workflow(?: .*)?");
    }
    void clear() {
        name=original=selection=null;index=0;repeat=playing=false;
        steps.clear();samples.clear();pending=null;preview=null;
    }
    private String stop(String message) {clear();return message;}
    private static List<Step> decode(Object record) {
        if(!(record instanceof String) || !((String)record).matches("[a-z-]{2,32}(,[a-z-]{2,32}){1,3}"))
            throw new IllegalArgumentException("Invalid saved workflow.");
        List<Step> result=new ArrayList<>();
        for(String token:((String)record).split(",")) {
            Step s=STEPS.get(token);
            if(s==null || result.contains(s))throw new IllegalArgumentException("Invalid saved action.");
            result.add(s);
        }
        return result;
    }
    private static String describe(List<Step> sequence) {
        List<String> labels=new ArrayList<>();
        for(Step step:sequence)labels.add(step.title);
        return String.join(" then ",labels);
    }
    static final class Change {
        final String name,value,previous,description;
        final long shown;
        Change(String name,String value,String previous,List<Step> steps,long now) {
            this.name=name;this.value=value;this.previous=previous;shown=now;
            description=name+"\n"+describe(steps);
        }
        boolean valid(Map<String,?> saved,long now) {
            return now>=shown && now-shown<120000 && (value==null?previous.equals(saved.get(name))
                :!saved.containsKey(name) && saved.size()<LIMIT);
        }
    }
    private Change change;
    Change takeChange() {Change c=change;change=null;return c;}
    private String save(long now) {
        List<String> ids=new ArrayList<>();
        for(Step step:steps)ids.add(step.id);
        change=new Change(name,String.join(",",ids),null,steps,now);
        return stop("Both examples match. Review the workflow.");
    }
    private String ask() {
        return "Step "+(index+1)+" · "+pending.title+"\n"+Shell.ASK[pending.mode];
    }
    private String begin(String q,Map<String,?> saved,long now) {
        if(q.equals("workflow help"))return HELP;
        if(q.equals("workflows")) {
            List<String> rows=new ArrayList<>();
            for(String k:new TreeSet<>(saved.keySet())) {
                try {rows.add(k+"\n"+describe(decode(saved.get(k))));}
                catch(IllegalArgumentException bad) {rows.add(k+" (invalid)");}
            }
            return rows.isEmpty()?"No workflows. Try workflow help.":String.join("\n\n",rows);
        }
        Matcher m=COMMAND.matcher(q);
        if(!m.matches())return "Use a short name of one or two words. Try workflow help.";
        String key=m.group(2);
        if(key.length()>32 || key.matches(".*\\b(run|workflow|workflows|forget|learn|cancel|yes|confirm|clear)\\b.*"))
            return "Choose a short name without command words.";
        if(m.group(1).equals("learn")) {
            if(saved.containsKey(key))return "Choose another name or forget that workflow first.";
            if(saved.size()>=LIMIT)return "Forget a workflow first.";
            name=key;started=now;
            return "Example 1 · "+name+"\nRun two to four different actions, one at a time. Try sum: 12 18. Say finish example when done.";
        }
        if(!saved.containsKey(key))return "Unknown workflow. Try workflows.";
        List<Step> sequence=decode(saved.get(key));
        String stored=(String)saved.get(key);
        if(m.group(1).equals("forget")) {
            change=new Change(key,null,stored,sequence,now);
            return "Review removal.";
        }
        name=key;original=stored;steps.addAll(sequence);playing=true;started=now;
        pending=steps.get(0);
        return describe(steps)+"\n"+ask();
    }
    String submit(String raw,Map<String,?> saved,long now) {
        change=null;
        String q=Engine.key(raw).replaceFirst("[?.]$","");
        if(!active()) {
            try {return begin(q,saved,now);}
            catch(IllegalArgumentException bad) {return stop(bad.getMessage());}
        }
        if(q.startsWith("forget workflow ")) {
            clear();return submit(raw,saved,now);
        }
        if(q.matches("cancel|no|/?clear"))return stop("Workflow closed.");
        if(now<started || now-started>=120000 || (playing?!original.equals(saved.get(name)):saved.containsKey(name)))
            return stop("Workflow changed or expired. Start again.");
        if(preview!=null) {
            if(!q.matches("yes|run|confirm"))return stop("Review cancelled. Start again.");
            String result=preview.title()+"\n"+preview.approve(pending.mode,selection,pending.title);
            if(!playing && !repeat) {steps.add(pending);samples.add(selection);}
            index++;pending=null;selection=null;preview=null;started=now;
            if(playing || repeat) {
                if(index==steps.size())return result+"\n\n"+(playing?stop("Workflow complete."):save(now));
                if(playing) {pending=steps.get(index);return result+"\n\n"+ask();}
                return result+"\n\nRepeat step "+(index+1)+" with new data.";
            }
            if(index==4)return result+"\n\n"+second(now);
            return result+"\n\n"+(index==1?"Show another action.":"Show another action or say finish example.");
        }
        if(q.equals("finish example"))return canFinish()?second(now):"Complete the remaining steps first.";
        String input=raw.trim();
        if(pending==null) {
            int colon=input.indexOf(':');
            String command=colon<0?q:Engine.key(input.substring(0,colon));
            for(Step step:STEPS.values())if(Engine.key(step.title).equals(command)) {pending=step;break;}
            if(pending==null)return "Use one action name from Tools, for example count words. Or say cancel.";
            if(repeat?pending!=steps.get(index):steps.contains(pending)) {
                pending=null;
                return repeat?"That step differs. Repeat the same action or cancel.":"Choose a different action.";
            }
            if(colon<0)return ask();
            input=input.substring(colon+1).trim();
        }
        if(input.isEmpty() || input.length()>4096 || q.matches("run|confirm|yes"))return ask();
        String value=pending.mode==1?Shell.numbers(input):input;
        if(value==null)return ask();
        if(repeat && value.equals(samples.get(index)))return "Use different input for this example.\n"+ask();
        try {
            preview=new Plan(pending.mode,value,pending.title);
            selection=value;started=now;
            return "Step "+(index+1)+" · "+pending.title+" ("+Shell.MODES[pending.mode]+")\n"+(pending.mode==1 || pending.mode==5?value+"\n":"")+preview.scope()+"\nRun this?";
        } catch(IllegalArgumentException bad) {return bad.getMessage()+"\n"+ask();}
    }
    private String second(long now) {
        index=0;repeat=true;started=now;
        return "Example 2 · "+describe(steps)+"\nRepeat the actions in order with different inputs.";
    }
}
