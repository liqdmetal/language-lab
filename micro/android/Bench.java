package lab.pocket;

import java.util.Arrays;

public final class Bench {
    private static void check(boolean value) {
        if (!value) throw new AssertionError();
    }
    public static void main(String[] args) {
        String[][] cases={
            {"1","-3 7 2","What is the sum of my numbers?","6"},
            {"1","1 1 2","Average","4/3"},
            {"2","button link link","How many links are there?","2"},
            {"2","button link other","Count buttons","1"},
            {"3","on on off","Count enabled controls","2"},
            {"3","on on off","Count disabled controls","1"},
            {"1","-5 -2 -5","What is the lowest number?","-5"},
            {"1","-4 -7 -1","Find the maximum","-1"},
            {"1","2 -5 9 -3","Median","-1/2"},
            {"1","178956970 -178956970","Range","357913940"},
            {"1","0.10 0.20","Sum","0.30"},
            {"1","100 12.25 20.10 -2.35","Budget left","70.00"},
            {"1","3.00 1","Budget used","33.33%"},
            {"1","50 51.50","Budget left","-1.50"},
            {"1","1 -0.50","Percent of budget used","-50.00%"},
            {"1","1 0.01 0.02","Median","0.02"},
            {"1","1.01 1.02","Average","203/200"},
            {"1","-1.25 -0.01","Maximum","-0.01"},
            {"1","178956970.00 -178956970.00","Range","357913940.00"}
        };
        for(int d=0;d<=4;d++) for(int op=0;op<=15;op++) for(int size=0;size<=13;size++)
            check(Learned.valid(d,op,size)==(((op>0 && op<=6 && d==(op+1)/2) || (op>=9 && op<=12 && d==1) || (d==1 && (op==13 || op==14) && size>=2)) && size>=1 && size<=12));
        for(String s:new String[]{"Click the links","count links and buttons","count hidden buttons","not sum","delete rows","tap disabled controls"})
            for(int d=1;d<=3;d++) check(Engine.predict(d,s)==0);
        for(String q:new String[]{"maximum and minimum","max of first two","average median",
                "share the highest number","delete lowest","range of positive numbers","min or max"})
            check(Engine.predict(1,q)==0 && !Engine.teachable(q));
        for(String q:new String[]{"Maximum","Minimum","Median","Range"}) {
            for(int domain=2;domain<=4;domain++) check(Engine.predict(domain,q)==0);
            check(new Engine.Preview(1,"7",q).approve(1,"7",q).equals(q.equals("Range")?"0":"7"));
        }
        for(String bad:new String[]{"10","0 2","-10 1","5 1.005","1 2e2","100 $5","1 0,3","178956970.01 1"})
            try {new Engine.Preview(1,bad,"Budget left"); throw new AssertionError();}
            catch(IllegalArgumentException expected) {}
        Engine.Preview budget=new Engine.Preview(1,"10 2.50","Budget left");
        try {budget.approve(1,"11 2.50","Budget left"); throw new AssertionError();}
        catch(IllegalStateException expected) {}
        Engine.Preview median=new Engine.Preview(1,"8 1 3","Median");
        check(median.approve(1,"8 1 3","Median").equals("3"));
        try {median.approve(1,"1 3 8","Median"); throw new AssertionError();} catch(IllegalStateException expected){}
        try {median.approve(1,"8 1 3","Maximum"); throw new AssertionError();} catch(IllegalStateException expected){}
        Engine.Preview p=new Engine.Preview(1,"2 3","Sum");
        try {p.approve(1,"3 3","Sum"); throw new AssertionError();} catch(IllegalStateException expected){}
        long[] times=new long[3000];
        for(int i=-600;i<times.length;i++) {
            String[] row=cases[(i+600)%cases.length]; int d=Integer.parseInt(row[0]);
            long start=System.nanoTime();
            String r=new Engine.Preview(d,row[1],row[2]).approve(d,row[1],row[2]);
            long elapsed=System.nanoTime()-start;
            check(r.equals(row[3]));
            if(i>=0) times[i]=elapsed;
        }
        Arrays.sort(times);
        System.out.println("PASS reads=3000 median_ns="+times[1500]+" p95_ns="+times[2849]);
    }
}
