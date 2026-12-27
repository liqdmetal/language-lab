package lab.pocket;

import java.util.*;
import java.util.regex.*;

/** Explicit named values and recipes. Stored values are never parsed as commands. */
final class Memory {
    private static final String NAME="[a-z]+(?: [a-z]+){0,3}";
    private static final Pattern WRITE=Pattern.compile("(?is)remember (numbers|note|dates|routine) ("+NAME+"?) as (.+)");
    private static final Pattern SHORT=Pattern.compile("save (-?[0-9]{1,9}(?:[.][0-9]{1,2})?) as ("+NAME+")");
    private static final Pattern READ=Pattern.compile("(recall|forget memory|run routine) ("+NAME+")");
    private static final Pattern FLOW=Pattern.compile("([a-z ,]+?) using ("+NAME+"?)(?: then (save result|remind me (?:today|tomorrow) at (?:1[0-2]|[1-9])(?::[0-5][0-9])? ?(?:am|pm)))?");
    private static final Pattern RESERVED=Pattern.compile("\\b(as|then|using)\\b");
    static boolean handles(String q) {
        return SHORT.matcher(q).matches() || q.equals("memory help") || q.equals("memories") || q.startsWith("remember ") || q.startsWith("recall ")
            || q.startsWith("forget memory ") || q.startsWith("run routine ")
            || (q.contains(" using ") && !q.startsWith("count words in ") && !q.startsWith("find:")
                && !q.startsWith("remind me ") && !q.startsWith("event ") && !q.contains(": "));
    }
    enum Kind { VIEW, WRITE, DELETE, RUN }
    final Kind kind;
    final String name,value,preview;
    private final Map<String,?> snapshot;
    private final Flow flow;
    String routineName="";
    private boolean consumed,prepared,transferred;
    private String approved;
    private final long opened=System.nanoTime();
    void fresh(Map<String,?> current) {
        if(!snapshot.equals(current) || System.nanoTime()-opened>120_000_000_000L)
            throw new IllegalArgumentException("Memory changed or review expired. Review again.");
    }

    private Memory(Kind kind,String name,String value,String preview,Map<String,?> prefs,Flow flow) {
        this.kind=kind;this.name=name;this.value=value;this.preview=preview;
        snapshot=new HashMap<>(prefs);this.flow=flow;
    }
    void check(Map<String,?> current) {
        fresh(current);
        if(consumed)throw new IllegalArgumentException("Memory changed. Review again.");
        consumed=true;
    }
    String compute(Map<String,?> current) {
        check(current);
        String result=flow.plan.approve(flow.domain,flow.data,flow.command);
        approved=flow.plan.multiple()?result:flow.plan.title()+"\n"+result;
        return approved;
    }
    Owner next() {
        if(approved==null || prepared)throw new IllegalArgumentException("Run the routine again.");
        prepared=true;
        if(flow.next==null)return null;
        if(flow.next.equals("save result")) return Owner.parse("save result",Collections.emptyMap(),approved);
        return Owner.reminder(flow.reminder,approved.replace('\n',' '));
    }
    void transfer(Map<String,?> current) {
        fresh(current);
        if(!prepared || transferred || flow.next==null)throw new IllegalArgumentException("Run the routine again.");
        transferred=true;
    }
    private static String get(Map<String,?> prefs,String key) {
        Object v=prefs.get(key);
        if(!(v instanceof String) || !((String)v).contains("\n"))throw new IllegalArgumentException("No such memory. Try memories.");
        return (String)v;
    }
    private static String type(String value) {return value.substring(0,value.indexOf('\n'));}
    private static String body(String value) {return value.substring(value.indexOf('\n')+1);}
    private static final class Flow {
        final String key,data,command,next;
        final int domain;
        final Plan plan;
        final Owner reminder;
        Flow(String recipe,Map<String,?> prefs) {
            Matcher m=FLOW.matcher(recipe);
            if(recipe.length()>256 || !m.matches() || RESERVED.matcher(m.group(2)).find())
                throw new IllegalArgumentException("Try sum using groceries then save result.");
            command=m.group(1);key=m.group(2);next=m.group(3);
            String v=get(prefs,key);
            data=body(v);
            switch(type(v)) {
                case "numbers":domain=1;break;
                case "dates":domain=5;break;
                case "note":
                    domain=4;
                    if(!command.matches("count (?:words|nonblank lines)(?:(?: and | then )count (?:words|nonblank lines))?"))
                        throw new IllegalArgumentException("Notes support word and nonblank line counts only.");
                    break;
                default:throw new IllegalArgumentException("Choose data, not another routine.");
            }
            plan=new Plan(domain,data,command);
            reminder=next!=null && next.startsWith("remind me ")
                ?Owner.parse(next+" to review result",Collections.emptyMap(),""):null;
        }
        String preview() {
            return "Using "+key+"\n"+(domain==4?"Note hidden":data)+"\n"+plan.title()+"\n"+plan.scope()
                +(next==null?"":reminder==null?"\nSave the result to a file (separate approval).":
                    "\nThen "+next+" with the result (separate approval).");
        }
    }
    static Memory parse(String raw,Map<String,?> prefs) {
        String q=Engine.key(raw).replaceFirst("[?.]$","");
        if(q.equals("memory help"))return new Memory(Kind.VIEW,"","",
            "save 42 as supplies\nremember numbers groceries as 12 8 4\nremember note errands as Buy apples\nremember dates trip as 2028-05-01 2028-05-12\n\ncount words using errands\ndays between using trip\nremember routine weekly as sum and average using groceries then remind me tomorrow at 3 pm\nrun routine weekly\n\nmemories\nrecall groceries\nforget memory groceries\n\nClear resets the conversation. Saved memories stay until forgotten. Avoid sensitive information.",prefs,null);
        if(q.equals("memories")) {
            List<String> list=new ArrayList<>();
            for(String k:new TreeSet<>(prefs.keySet()))list.add(k+" ("+type(get(prefs,k))+")");
            return new Memory(Kind.VIEW,"","",list.isEmpty()?"No saved memories.":String.join("\n",list),prefs,null);
        }
        Matcher single=SHORT.matcher(q);
        if(single.matches())raw="remember numbers "+single.group(2)+" as "+single.group(1);
        Matcher write=WRITE.matcher(raw.trim());
        if(write.matches()) {
            String type=Engine.key(write.group(1)), name=Engine.key(write.group(2)), data=write.group(3).trim();
            if(name.length()>32 || RESERVED.matcher(name).find())throw new IllegalArgumentException("Use a short name without as, then or using.");
            if(name.matches("help|run|yes|no|confirm|clear|cancel|memories|memory help|save result|sum|average|mean|add"))
                throw new IllegalArgumentException("Choose a name other than a command.");
            if(!prefs.containsKey(name) && prefs.size()>=32)throw new IllegalArgumentException("Forget a memory first. Limit 32.");
            if(data.isEmpty() || data.length()>512)throw new IllegalArgumentException("Use 1 to 512 characters.");
            String show=data;
            if(type.equals("numbers")) {
                data=Shell.numbers(data.replaceFirst("[?.]$",""));
                if(data==null)throw new IllegalArgumentException("Enter numbers only.");
                Engine.parse(1,data);show=data;
            } else if(type.equals("dates")) {
                data=data.replaceFirst("[?.]$","").replace(" and "," ");
                new Plan(5,data,"days between");show=data;
            } else if(type.equals("routine")) {
                data=Engine.key(data).replaceFirst("[?.]$","");
                Flow f=new Flow(data,prefs);
                if(f.key.equals(name))throw new IllegalArgumentException("Choose a different routine name.");
                show=data+"\nUses the latest saved values each time.";
            }
            boolean replace=prefs.containsKey(name);
            if(replace && !type(get(prefs,name)).equals(type))throw new IllegalArgumentException("Forget the existing memory before changing its type.");
            return new Memory(Kind.WRITE,name,type+"\n"+data,(replace?"Replace ":"Save ")+type+" "+name+" on this device?\n"+show,prefs,null);
        }
        Matcher read=READ.matcher(q);
        String routine="";
        if(read.matches()) {
            String key=read.group(2),v=get(prefs,key);
            if(read.group(1).equals("recall"))return new Memory(Kind.VIEW,key,"",key+" ("+type(v)+")\n"+body(v),prefs,null);
            if(read.group(1).equals("forget memory"))return new Memory(Kind.DELETE,key,"","Forget "+key+" on this device?",prefs,null);
            if(!type(v).equals("routine"))throw new IllegalArgumentException("Choose a saved routine.");
            routine=key;q=body(v);
        } else if(q.startsWith("remember ") || q.startsWith("forget ") || q.startsWith("recall ") || q.startsWith("run routine ")) {
            throw new IllegalArgumentException("Try remember numbers groceries as 12 8 4.");
        }
        Flow f=new Flow(q,prefs);
        Memory run=new Memory(Kind.RUN,f.key,"",(routine.isEmpty()?"":routine+"\n")+f.preview(),prefs,f);
        run.routineName=routine;
        return run;
    }
}
