package lab.pocket;

import java.util.*;

public final class ConceptChecks {
    private static void check(boolean ok,String reason) {if(!ok)throw new AssertionError(reason);}
    public static void main(String[] args) {
        check("+Count words".equals(Concepts.vote("quantity of words")),"strong");
        check("?Range".equals(Concepts.vote("separation between extremes")),"weak");
        for(String bad:new String[]{"tally nonempty rows with dates","count filled lines with words",
            "tally lines with repeated words","tally nonempty rows with text and dates",
            "show the quantity of words except names","delete duplicate rows","quantity of words per line"}) {
            Shell shell=new Shell();
            String answer=shell.submit(bad);
            check(!shell.suggesting() && !shell.waitingForData() && !shell.reviewing()
                && !answer.startsWith("Unsure.") && !ExpertCli.supported(bad),bad+" -> "+answer);
        }
        Shell s=new Shell();
        check(s.submit("count words in my memo and my notes").startsWith("Paste one selection")
            && !s.reviewing(),"source clarification");
        s.submit("count words: my memo and my notes");
        check(s.submit("run").equals("Words\n5"),"explicit literal selection");
        s.clear();
        String weak=s.submit("what is the separation between extremes");
        check(weak.startsWith("Unsure. Say Range") && !s.suggesting() && !s.missed(),weak);
        s.submit("yes");
        check(!s.waitingForData() && !s.reviewing(),"weak yes");
        s.clear();
        s.submit("count words in old selection");s.submit("run");
        String q="check the quantity of words";
        s.submit(q);check(s.inferredInput() && !s.missed(),"combined prompt");
        s.submit("yes");check(s.waitingForData() && !s.reviewing(),"fresh selection");
        s.submit("one two");check(s.reviewing() && s.result().isEmpty(),"separate review");
        check(s.submit("run").equals("Words\n2"),"value");
        s.submit(q);s.routing(Collections.emptyMap(),120000);
        check(s.submit("yes").contains("expired"),"expiry");
        System.out.println("PASS concept tiers, filtered requests, expiry, fresh data and review");
    }
}
