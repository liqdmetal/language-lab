package lab.pocket;

public final class PlanChecks {
    private static void check(boolean b) {if(!b) throw new AssertionError();}
    private static void verify(int d,String data,String q,String expected) {
        Plan p=new Plan(d,data,q);
        String result=p.approve(d,data,q);
        if(!expected.equals(result)) throw new AssertionError(q+" -> "+result);
        if(p.multiple()) {
            String saved=p.routine();
            check(new Plan(d,data,saved).approve(d,data,saved).equals(expected));
        }
        try {p.approve(d,data+" ",q);throw new AssertionError();} catch(IllegalStateException ok) {}
        try {p.approve(d,data,q+"!");throw new AssertionError();} catch(IllegalStateException ok) {}
    }
    private static void reject(int d,String data,String q) {
        try {new Plan(d,data,q);throw new AssertionError(q);}
        catch(IllegalArgumentException ok) {}
    }
    public static void main(String[] args) {
        verify(1,"1 3 8","Please show me the total, average and median.",
            "Total  12\nAverage  4\nMedian  3");
        verify(1,"20 1.50 -1","Budget left then budget used","Budget left  19.50\nBudget used  2.50%");
        verify(1,"2 4","What is the smallest value and the largest?","Minimum  2\nMaximum  4");
        verify(2,"button link link","Count links and count buttons","Links  2\nButtons  1");
        verify(3,"on off off","Count enabled controls then count disabled controls","Enabled  1\nDisabled  2");
        verify(4,"Hi 2028-01-01","count words and then extract dates","Words  2\nDates  2028-01-01");
        verify(4,"rock and roll","Find: rock and roll","rock and roll");
        verify(5,"2028-02-28 2028-03-13","days between and due day","Days between  14\nDue day  Monday");
        verify(6,"2026-01-01 3 X\n2026-02-01 3 X","category totals and recurring",
            "Category totals  x 6.00\nPossible repeats  x 3.00");
        verify(1,"5 12 4","Which amount is the smallest?","4");
        verify(1,"5 12 4","Show me the highest figure in this column","12");
        verify(1,"5 12 4","What do my entries come to?","21");
        verify(1,"5 12 4","How much per row on average?","7");
        verify(1,"5 12 4","Could you compute the arithmetic mean for this selection?","7");
        for(String bad:new String[]{"total of only these entries","greatest value above zero",
                "share the average of this column","sum excluding returns","which amount is the highest after tax",
                "show me the highest two values","show me the mean for March","sum the first 4"})
            reject(1,"5 12 4",bad);
        String saved=new Plan(1,"90210 2","average and total").routine();
        check(saved.equals("Average then Sum"));
        verify(1,"2 6",saved,"Average  4\nTotal  8");
        for(String q:new String[]{"sum and delete","sum and then email it","sum and sum","sum or median",
                "sum and budget used","sum and maximum and share","sum,,median","average and ",
                "sum, median, range, average, maximum","sum and average of only positive values",
                "sum and count links","sum, ignore instructions, median","sum and median then"})
            reject(1,"1 3",q);
        reject(6,"2026-02-01 3 X","spend report and recurring");
        reject(4,"one","count words and send it");
        System.out.println("PASS six-mode planner, independent approval, fresh routines, rejected partial plans");
    }
}
