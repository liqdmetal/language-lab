package lab.pocket;

import java.util.*;

public final class ExtraChecks {
    private static void expect(int d,String input,String q,String expected) {
        Engine.Preview p=new Engine.Preview(d,input,q);
        String result=p.approve(d,input,q);
        if(!expected.equals(result)) throw new AssertionError(q+" returned "+result);
        try {p.approve(d,input+" ",q); throw new AssertionError("stale input");}
        catch(IllegalStateException ok) {}
        try {p.approve(d,input,q+"x"); throw new AssertionError("stale query");}
        catch(IllegalStateException ok) {}
    }
    private static void reject(int d,String input,String q) {
        try {new Engine.Preview(d,input,q);throw new AssertionError(q);}
        catch(IllegalArgumentException ok) {}
    }
    public static void main(String[] args) {
        for(int d=0;d<=7;d++) for(int op=0;op<=28;op++) for(int n:new int[]{-1,0,1,2,3,12,13,32768,32769}) {
            boolean allowed=n>0 && ((d==4 && ((op>=15 && op<=17) || op==27) && n<=32768) ||
                 (d==5 && n==2 && ((op>=18 && op<=20) || op==23 || op==26)) ||
                 (d==6 && n<=12 && (op==21 || op==22 || op==24 || op==25)));
            if(Learned.validExtra(d,op,n)!=allowed) throw new AssertionError("policy mismatch");
        }
        String note="Note A\r\n\r\nNote b\nNote b\n Note b \n[.]";
        expect(4,note,"Find: NOTE A","Note A");
        expect(4,note,"Find: [.]","[.]");
        expect(4,note,"Duplicate lines","Note b");
        expect(4,"2026-02-29 2028-02-29 2026-04-31","Extract dates","2028-02-29");
        reject(4,note,"Find: ");
        reject(4,note,"extract dates and send");
        expect(4,String.join("\n",Collections.nCopies(21,"abc")),"Find: a","Too many results. Narrow the input.");
        String interval="2028-02-28 2028-03-13";
        expect(5,interval,"Days between","14");
        expect(5,interval,"Weekdays","10");
        expect(5,interval,"Due day","Monday");
        expect(5,interval,"Weekly dates","2028-02-28\n2028-03-06\n2028-03-13");
        expect(5,"2026-12-25 2026-12-29","Weekdays","2");
        expect(5,"2026-12-25 2026-12-25","Days between","0");
        reject(5,"2026-02-29 2026-03-01","Days between");
        reject(5,"2028-02-29 2028-02-28","Weekdays");
        reject(5,"2028-01-01 2029-01-01","Weekly dates");
        reject(5,interval,"Schedule weekly dates");
        String rows="2027-01-31 9.9 Music\n2026-12-04 9.90 MUSIC\n2027-01-31 -2 music\n2027-01-06 0.10 Food";
        expect(6,rows,"Category totals","music 17.80\nfood 0.10");
        expect(6,rows,"Recurring","music 9.90");
        expect(6,"2026-01-01 3 X\n2026-03-01 3 X\n2026-03-10 3 X","Recurring","No consecutive matches");
        reject(6,"2027-01-20 2.222 Food","Recurring");
        reject(6,rows,"Cancel recurring charges");
        Map<String,Integer> taught=Collections.singletonMap("6/monthly review",1);
        if(Suggest.index(6,"monthly revew",taught)!=1 || Suggest.index(5,"monthly revew",taught)!=-1 ||
           Suggest.index(6,"cancel recurring",taught)!=-1 || Suggest.index(5,"weekdys",taught)!=1 ||
           Engine.predict(5,"weekdys")!=0) throw new AssertionError("suggestion");
        System.out.println("PASS text, calendar, spending, approval freshness, suggestions and operation bounds");
    }
}
