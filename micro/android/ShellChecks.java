package lab.pocket;

public final class ShellChecks {
    private static void check(boolean b) {if(!b) throw new AssertionError();}
    public static void main(String[] args) {
        Shell s=new Shell();
        s.submit("what is 12 + 8?");check(s.run().equals("Total\n20"));s.clear();
        s.submit("what is twelve plus eight?");check(s.run().equals("Total\n20"));s.clear();
        s.submit("count words in Meet at 10:30.");check(s.run().equals("Words\n3"));s.clear();
        s.submit("add twelve and eight"); check(s.reviewing());
        check(s.submit("Confirm.").equals("Total\n20"));
        check(s.submit("average").contains("Run this?"));
        check(s.submit("yes").equals("Average\n10"));
        s.submit("clear");check(!s.reviewing());
        check(s.submit("average").contains("Enter numbers"));
        s.submit("10 15 20");check(s.run().equals("Average\n15"));
        s.submit("sum and median: 4 6 8");check(s.run().equals("Total  18\nMedian  6"));
        s.submit("count words in a short note");check(s.run().equals("Words\n3"));
        s.submit("days between 2028-02-28 and 2028-03-13");check(s.run().endsWith("\n14"));
        s.submit("count links: link button link");check(s.run().equals("Links\n2"));
        s.submit("count buttons");s.submit("cancel");check(!s.reviewing());
        s.submit("clear");s.submit("sum 1 2");s.submit("delete the rows");check(!s.reviewing());
        check(!s.submit("confirm").contains("Total\n3"));
        s.submit("clear");s.submit("count words");s.submit("please delete these rows");
        check(s.run().equals("Words\n4"));
        s.submit("clear");s.submit("add 12 and email it");check(!s.reviewing());
        long[] ns=new long[500];
        for(int i=0;i<600;i++) {
            long start=System.nanoTime();
            int choice=Ensemble.index(6,"expenses grouped by category");
            long elapsed=System.nanoTime()-start;
            if(i>=100)ns[i-100]=elapsed;
            check(choice==0);
        }
        java.util.Arrays.sort(ns);
        System.out.println("PASS console and ensemble rows="+ExpertData.ROWS+" median_ns="+ns[250]+" p95_ns="+ns[474]);
    }
}
