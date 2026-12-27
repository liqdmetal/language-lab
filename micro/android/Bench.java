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
            {"3","on on off","Count disabled controls","1"}
        };
        for(int d=0;d<=4;d++) for(int op=0;op<=7;op++) for(int size=0;size<=13;size++)
            check(Learned.valid(d,op,size)==(op>0 && op<=6 && d==(op+1)/2 && size>=1 && size<=12));
        for(String s:new String[]{"Click the links","count links and buttons","count hidden buttons","not sum","delete rows","tap disabled controls"})
            for(int d=1;d<=3;d++) check(Engine.predict(d,s)==0);
        Engine.Preview p=new Engine.Preview(1,"2 3","Sum");
        try {p.approve(1,"3 3","Sum"); throw new AssertionError();} catch(IllegalStateException expected){}
        long[] times=new long[3000];
        for(int i=-600;i<times.length;i++) {
            String[] row=cases[(i+600)%6]; int d=Integer.parseInt(row[0]);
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
