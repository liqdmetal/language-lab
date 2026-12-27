package lab.pocket;

import java.util.*;
import java.util.regex.Pattern;

/** One selection, up to four independently checked reads. Never skip an unknown clause. */
final class Plan {
    private static final Pattern JOIN=Pattern.compile(" *, *(?:(?:and then|and|then) )?| (?:and then|and|then) ");
    private final String input,request;
    private final int domain;
    private final List<String> commands=new ArrayList<>();
    private final List<Engine.Preview> steps=new ArrayList<>();

    private static String normalize(String clause) {
        return clause.replaceFirst("^(?:please )?(?:can you |could you )?(?:show me |give me |find |calculate |get |tell me |what is )?(?:the )?","");
    }

    private static String command(int domain,String clause) {
        String s=normalize(clause);
        if(domain==1) {
            switch(s) {
                case "total": case "total of these numbers": case "add these up": case "add these figures together": return "Sum";
                case "mean": case "arithmetic mean": case "average value": return "Average";
                case "lowest": case "smallest": case "smallest value": case "min": return "Minimum";
                case "highest": case "largest": case "biggest value": case "biggest": case "max": return "Maximum";
            }
        }
        if(domain==4) {
            if(s.equals("word count")) return "Count words";
            if(s.equals("nonblank line count")) return "Count nonblank lines";
            if(s.equals("list dates")) return "Extract dates";
        }
        if(domain==5 && s.equals("days until deadline")) return "Days between";
        if(domain==6) {
            if(s.equals("spending by category")) return "Category totals";
            if(s.equals("recurring charges") || s.equals("monthly charges")) return "Recurring";
        }
        for(String example:Engine.EXAMPLES[domain])
            if(example.equalsIgnoreCase(s) && Engine.predict(domain,example)>0 &&
                Engine.predict(domain,example)<Report.SPEND) return example;
        throw new IllegalArgumentException("Use a supported action in every step.");
    }

    Plan(int d,String data,String question) {
        domain=d; input=data; request=question;
        if(d<1 || d>=Engine.EXAMPLES.length || question.length()>256)
            throw new IllegalArgumentException("Use a shorter request.");
        String text=Engine.key(question).replaceFirst("[?.]$","");
        // Search arguments can contain commas or conjunctions.
        String[] clauses=text.startsWith("find:") ? new String[]{text} : JOIN.split(text,-1);
        if(clauses.length>4) throw new IllegalArgumentException("Choose up to four actions.");
        Set<Integer> seen=new HashSet<>();
        for(String clause:clauses) {
            String cmd=question;
            if(clauses.length>1) cmd=command(d,clause);
            else if(d==1 && Engine.predict(d,question)==0 && !text.isEmpty())
                cmd=command(d,clause.replaceFirst(" here$",""));
            Engine.Preview p=new Engine.Preview(d,data,cmd);
            if(!seen.add(p.op)) throw new IllegalArgumentException("Use each action once.");
            commands.add(cmd);
            steps.add(p);
        }
        if(multiple() && (seen.contains(Engine.LEFT) || seen.contains(Engine.USED)) &&
           !(seen.size()==2 && seen.contains(Engine.LEFT) && seen.contains(Engine.USED)))
            throw new IllegalArgumentException("Keep budget entries separate from ordinary numbers.");
    }

    boolean multiple() {return steps.size()>1;}
    int first() {return steps.get(0).op;}
    int size() {return steps.get(0).size();}
    String title() {return multiple()?steps.size()+" actions":Engine.NAMES[first()];}
    String routine() {
        if(!multiple()) throw new IllegalStateException();
        return String.join(" then ",commands);
    }
    String scope() {
        if(!multiple()) return steps.get(0).scope();
        StringBuilder s=new StringBuilder();
        for(int i=0;i<steps.size();i++) {
            Engine.Preview p=steps.get(i);
            if(i>0) s.append('\n');
            s.append(i+1).append(". ").append(Engine.NAMES[p.op]);
            if(domain>=4 || p.op==Engine.LEFT || p.op==Engine.USED) s.append(" · ").append(p.scope());
        }
        if(domain<4) s.append("\nAll ").append(size()).append(" entries");
        return s.toString();
    }
    private String approvedTotals;
    String approvedTotals() {return approvedTotals;}
    String approve(int current,String data,String question) {
        approvedTotals=null;
        if(domain!=current || !input.equals(data) || !request.equals(question))
            throw new IllegalStateException("Selection changed. Review again.");
        List<String> lines=new ArrayList<>();
        for(int i=0;i<steps.size();i++) {
            Engine.Preview step=steps.get(i);
            String value=step.approve(current,data,commands.get(i));
            if(!multiple()) {
                approvedTotals=step.categoryValues();
                return value;
            }
            lines.add(Engine.NAMES[step.op]+(value.contains("\n")?"\n":"  ")+value);
        }
        return String.join("\n",lines);
    }
}
