package lab.pocket;

import java.util.Collections;

public final class ReportChecks {
    private static void check(boolean b) {if(!b) throw new AssertionError();}
    private static String run(int domain,String input,String request) {
        Engine.Preview p=new Engine.Preview(domain,input,request);
        check(p.size()>0 && !p.scope().isEmpty());
        String result=p.approve(domain,input,request);
        check(new Engine.Preview(domain,input,request).approve(domain,input,request).equals(result));
        try {p.approve(domain,input+"\n",request); throw new AssertionError();}
        catch(IllegalStateException expected) {}
        try {p.approve(domain,input,request+"0"); throw new AssertionError();}
        catch(IllegalStateException expected) {}
        try {p.approve(1,input,request); throw new AssertionError();}
        catch(IllegalStateException expected) {}
        return result;
    }
    public static void main(String[] args) {
        String csv="Date,Amount,Category\r\n2027-01-04,9.99,Music\r\n2026-12-01,9.99,MUSIC\r\n"
            +"2027-01-05,-1.99,Music\r\n2027-01-02,2,\"Office supplies\"\r\n";
        String rows=ImportData.expenses(csv);
        String result=run(6,rows,"Budget report 30");
        check(result.equals("2027-01  \u00b7  Net 10.00\nBudget 30.00  \u00b7  33.33% used\nBalance 20.00"
            +"\n\nCategories\nmusic 8.00\noffice supplies 2.00\n\nPossible repeats across months\nmusic 9.99"));
        check(run(6,rows,"budget report 5.25").contains("Balance -4.75"));
        check(!run(6,rows,"Spend report").contains("Budget"));
        check(run(6,"2027-01-01 -2 Food","budget report 1").contains("Balance 3.00"));
        String twelve=String.join("\n",Collections.nCopies(12,"2026-03-01 0.10 Taxi"));
        check(run(6,twelve,"Budget report 1.2").contains("Balance 0.00"));
        for(String bad:new String[]{"budget report","budget report 0","Budget report -1",
                "budget report 10.005","send spend report","spend report and delete","budget report 1e2"})
            try {new Engine.Preview(6,rows,bad);throw new AssertionError();}
            catch(IllegalArgumentException ok) {}
        for(String bad:new String[]{"date,amount,category","2026-02-29,1,x","2026-01-01,2,x,y",
                "2026-12-01,=1+1,X","2026-12-01,1,\"X\n2026-12-02 2 Y\"",
                "2026-12-01,1.002,Y",twelve+"\n2026-03-30 1 Taxi"})
            try {ImportData.expenses(bad);throw new AssertionError();}
            catch(IllegalArgumentException ok) {}
        check(run(5,"2028-02-28 2028-03-13","Deadline brief").equals(
            "2028-02-28 to 2028-03-13\nDue Monday\n14 days, 10 weekdays before deadline"));
        check(run(4,"2028-02-29\nNote\nNote","Text brief").equals(
            "3 words, 3 nonblank lines\n\nDates\n2028-02-29\n\nDuplicate lines\nNote"));
        check(Engine.predict(4,"Spend report")==0 && Engine.predict(6,"Text brief")==0);
        System.out.println("PASS four reports, CSV validation, replay, period boundaries and stale approvals");
    }
}
