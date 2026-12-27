package lab.pocket;

import java.time.LocalDate;
import java.util.*;
import java.util.regex.*;

/** Two demonstrations, one named sequence. Only fixed operation IDs cross the storage boundary. */
final class Workflow {
    static final String HELP="learn workflow weekly\nsum: 12 18\nrun\ncount words: sample note\nrun\nfinish example\n\n"
        +"Repeat the same actions with different inputs. Confirm Save, then say run workflow weekly.\n"
        +"Try average on same data after sum, or maximum on totals after category totals. Compare months and remind me tomorrow uses the previous expense rows. Each step needs approval. Say cancel to exit.\n\nworkflows\nforget workflow weekly";
    private static final Pattern COMMAND=Pattern.compile("(learn|run|forget) workflow ([a-z]{2,16}(?: [a-z]{2,16})?)");
    private static final int LIMIT=20;
    private enum Source { FRESH, SAME, TOTALS, MONTHS, REMINDER }
    private static final class Step {
        final int mode;
        final String title,id,label;
        final Source source;
        Step(int mode,String title,Source source) {
            this.mode=mode;this.title=title;this.source=source;
            label=title+(source==Source.SAME?" on same data":source==Source.TOTALS?" on totals":"");
            id=Engine.key(label).replace(' ','-');
        }
        boolean terminal() {return source==Source.MONTHS || source==Source.REMINDER;}
        boolean accepts(Step previous) {
            if(previous!=null && previous.terminal())return false;
            if(source==Source.FRESH)return true;
            if(previous==null)return false;
            if(source==Source.TOTALS)return previous.title.equals("Category totals");
            return previous.mode==mode;
        }
    }
    // This list is the on-disk vocabulary. A renamed or missing action fails
    // closed. Adding an action to Tools never authorizes it for replay.
    private static final Map<String,Step> STEPS=new TreeMap<>();
    private static void allow(int mode,String... titles) {
        for(String title:titles) {
            if(!Arrays.asList(Engine.EXAMPLES[mode]).contains(title) || Engine.predict(mode,title)<=0)continue;
            register(new Step(mode,title,Source.FRESH));
            register(new Step(mode,title,Source.SAME));
            if(mode==1 && !title.startsWith("Budget"))register(new Step(mode,title,Source.TOTALS));
        }
    }
    private static void register(Step step) {STEPS.put(step.id,step);}
    static {
        register(new Step(6,"Compare months",Source.MONTHS));
        register(new Step(6,"Compare months and remind me tomorrow",Source.REMINDER));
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
    private boolean repeat,playing,planned,clarifying,offering;
    private LocalDate planDay;
    boolean offering() {return offering;}
    boolean planned() {return planned;}
    private Step pending,previous;
    private String previousData,totals;
    private Exchange comparison,completed;
    Exchange takeComparison() {Exchange result=completed;completed=null;return result;}
    private Plan preview;
    private long started;
    boolean active() {return name!=null;}
    boolean reviewing() {return preview!=null || comparison!=null;}
    boolean canFinish() {return active() && !playing && !repeat && pending==null && index>=2;}
    boolean handles(String q) {
        return active() || GoalPlanner.handles(q) || q.matches("workflows|workflow help|(?:learn|run|forget) workflow(?: .*)?");
    }
    void clear() {
        name=original=selection=null;index=0;repeat=playing=planned=clarifying=offering=false;planDay=null;
        previous=null;previousData=totals=null;comparison=null;
        steps.clear();samples.clear();pending=null;preview=null;
    }
    private String stop(String message) {clear();return message;}
    private static boolean used(List<Step> sequence,Step step) {
        for(Step s:sequence)if(s.title.equals(step.title))return true;
        return false;
    }
    private static List<Step> decode(Object record) {
        if(!(record instanceof String) || !((String)record).matches("[a-z-]{2,48}(,[a-z-]{2,48}){1,3}"))
            throw new IllegalArgumentException("Invalid saved workflow.");
        List<Step> result=new ArrayList<>();
        for(String token:((String)record).split(",")) {
            Step s=STEPS.get(token);
            if(s==null || used(result,s) || !s.accepts(result.isEmpty()?null:result.get(result.size()-1)))throw new IllegalArgumentException("Invalid saved action.");
            result.add(s);
        }
        return result;
    }
    private static String describe(List<Step> sequence) {
        List<String> labels=new ArrayList<>();
        for(Step step:sequence)labels.add(step.label);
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
    // Resolve missing producers, then choose a link only when the previous
    // approved selection has the right type. Never infer cross-domain coercions.
    private String propose(String q,long now,LocalDate today) {
        List<String> outcomes=GoalPlanner.goals(q,clarifying);
        if(outcomes.isEmpty()) {
            name="";planned=clarifying=true;started=now;planDay=today;
            return GoalPlanner.QUESTION;
        }
        List<Step> sequence=new ArrayList<>();
        for(String id:outcomes) {
            Step target=STEPS.get(id);
            if(target==null)return stop("That action is unavailable.");
            Step last=sequence.isEmpty()?null:sequence.get(sequence.size()-1);
            if(last!=null && last.terminal())return stop("Put the month comparison last.");
            if(target.source==Source.TOTALS || target.terminal()) {
                if(!target.accepts(last)) {
                    if(last!=null && last.mode==1 && last.source==Source.TOTALS)
                        return stop("Ask for one calculation on category totals at a time.");
                    Step producer=STEPS.get("category-totals");
                    if(producer==null || used(sequence,producer))return stop("Keep the expense steps together.");
                    sequence.add(producer);last=producer;
                }
            } else if(last!=null && last.mode==target.mode) {
                if(last.source==Source.TOTALS)return stop("Specify a separate request for the numbers.");
                target=STEPS.get(id+"-on-same-data");
            }
            if(target==null || !target.accepts(last) || used(sequence,target))
                return stop("Choose distinct, compatible actions.");
            sequence.add(target);
            if(sequence.size()>4)return stop("Choose at most four steps including required calculations.");
        }
        name="";planned=offering=true;clarifying=false;started=now;planDay=today;
        steps.addAll(sequence);
        StringBuilder text=new StringBuilder("Proposed plan");
        for(int i=0;i<steps.size();i++) {
            Step step=steps.get(i);
            text.append("\n").append(i+1).append(". ").append(step.label);
            if(step.source==Source.FRESH)text.append(" (").append(GoalPlanner.INPUT[step.mode]).append(")");
            if(step.terminal())text.append(" (this month vs last)");
            if(step.source==Source.REMINDER)text.append("\nCalendar draft needs separate review.");
        }
        return text.append("\n\nStart plan? Each step needs approval.").toString();
    }
    private String ask() {
        if(planned && pending.mode==6 && steps.get(steps.size()-1).terminal())
            return "Enter rows for "+java.time.YearMonth.from(planDay)+" and "+java.time.YearMonth.from(planDay).minusMonths(1)
                +". Use YYYY-MM-DD amount category. Separate rows with semicolons.";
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
        return submit(raw,saved,now,LocalDate.now());
    }
    String submit(String raw,Map<String,?> saved,long now,LocalDate today) {
        change=null;completed=null;
        String q=Engine.key(raw).replaceFirst("[?.]$","");
        if(!active()) {
            try {
                if(q.equals("planning help") || q.equals("plan workflow"))return GoalPlanner.HELP;
                if(GoalPlanner.handles(q))return propose(q,now,today);
                return begin(q,saved,now);
            }
            catch(IllegalArgumentException bad) {return stop(bad.getMessage());}
        }
        if(q.startsWith("forget workflow ")) {
            clear();return submit(raw,saved,now);
        }
        if(q.matches("cancel|no|/?clear"))return stop("Workflow closed.");
        boolean changed=planned ? !today.equals(planDay)
            : playing ? !original.equals(saved.get(name)) : saved.containsKey(name);
        if(now<started || now-started>=120000 || changed)
            return stop("Workflow changed or expired. Start again.");
        if(clarifying) {
            try {return propose(q,now,today);}
            catch(IllegalArgumentException bad) {return stop("No plan started. "+bad.getMessage());}
        }
        if(offering) {
            if(!q.matches("start|start plan"))return stop("No plan started. Ask again or say planning help.");
            offering=false;playing=true;pending=steps.get(0);started=now;
            return ask();
        }
        if(reviewing()) {
            if(!q.matches("yes|run|confirm"))return stop("Review cancelled. Start again.");
            String result;
            try {
                if(comparison!=null) {
                    result=comparison.approve(today,now);
                    if(playing)completed=comparison;
                } else result=preview.title()+"\n"+preview.approve(pending.mode,selection,pending.title);
            } catch(IllegalArgumentException | IllegalStateException stale) {
                return stop("Review changed or expired. Start again.");
            }
            totals=preview==null?null:preview.approvedTotals();
            previous=pending;previousData=selection;comparison=null;
            if(!playing && !repeat) {steps.add(pending);samples.add(selection);}
            index++;pending=null;selection=null;preview=null;started=now;
            if(playing || repeat) {
                if(index==steps.size())return result+"\n\n"+(playing?stop("Workflow complete."):save(now));
                if(playing) {
                    pending=steps.get(index);
                    return result+"\n\n"+(pending.source==Source.FRESH?ask():linked(today,now));
                }
                return result+"\n\nRepeat step "+(index+1)+" - "+steps.get(index).label;
            }
            if(index==4 || previous.terminal())return result+"\n\n"+second(now);
            return result+"\n\n"+(index==1?"Show another action.":"Show another action or say finish example.");
        }
        if(q.equals("finish example"))return canFinish()?second(now):"Complete the remaining steps first.";
        String input=raw.trim();
        if(pending==null) {
            int colon=input.indexOf(':');
            String command=colon<0?q:Engine.key(input.substring(0,colon));
            for(Step step:STEPS.values())if(Engine.key(step.label).equals(command)) {pending=step;break;}
            if(pending==null)return "Use one action name from Tools, for example count words. Or say cancel.";
            if(!pending.accepts(previous) || pending.source!=Source.FRESH && colon>=0) {
                pending=null;return "That link needs compatible data from the previous step and no new input.";
            }
            if(repeat?pending!=steps.get(index):used(steps,pending)) {
                pending=null;
                return repeat?"That step differs. Repeat the same action or cancel.":"Choose a different action.";
            }
            if(pending.source!=Source.FRESH)return linked(today,now);
            if(colon<0)return ask();
            input=input.substring(colon+1).trim();
        }
        if(planned && q.matches("start|start plan"))return ask();
        if(input.isEmpty() || input.length()>4096 || q.matches("run|confirm|yes"))return ask();
        String value=pending.mode==1?Shell.numbers(input):input;
        if(value==null)return ask();
        if(pending.mode==6)value=value.replaceAll("; *","\n");
        if(planned && pending.mode==6 && steps.get(steps.size()-1).terminal()) {
            try {
                Extra rows=new Extra(6,Extra.TOTALS,value,"Category totals");
                java.time.YearMonth month=java.time.YearMonth.from(today);
                if(rows.amountsIn(month).isEmpty() || rows.amountsIn(month.minusMonths(1)).isEmpty())
                    return "Both months are required. "+ask();
            } catch(IllegalArgumentException invalid) {return invalid.getMessage()+" "+ask();}
        }
        if(repeat && value.equals(samples.get(index)))return "Use different input for this example.\n"+ask();
        return prepare(value,now);
    }
    private String linked(LocalDate today,long now) {
        try {
            if(pending.terminal()) {
                comparison=new Exchange();
                String command="check my spending this month and compare it with last month"
                    +(pending.source==Source.REMINDER?" then remind me tomorrow to review it":"");
                selection=previousData;started=now;
                return comparison.route(command,command,selection,today,now);
            }
            String value=previousData;
            if(pending.source==Source.TOTALS)
                value=totals;
            return prepare(value,now);
        } catch(IllegalArgumentException bad) {return stop(bad.getMessage()+" Workflow closed.");}
    }
    private String prepare(String value,long now) {
        try {
            preview=new Plan(pending.mode,value,pending.title);
            selection=value;started=now;
            return "Step "+(index+1)+" · "+pending.label+" ("+Shell.MODES[pending.mode]+")\n"+(pending.mode==1 || pending.mode==5?value+"\n":"")+preview.scope()+"\nRun this?";
        } catch(IllegalArgumentException bad) {
            if(pending.source!=Source.FRESH)return stop(bad.getMessage()+" Workflow closed.");
            return bad.getMessage()+"\n"+ask();
        }
    }
    private String second(long now) {
        index=0;repeat=true;previous=null;previousData=totals=null;started=now;
        return "Example 2 · "+describe(steps)+"\nRepeat the actions in order with different inputs.";
    }
}
