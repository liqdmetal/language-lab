package lab.pocket;
import java.util.*;
import java.io.*;

public final class EvalExperts {
    static String label(int d,int index) {
        return index<0?"-":Engine.EXAMPLES[d][index];
    }
    // Start with no selected mode. Accept a suggestion, supply fixtures, stop at review.
    static int clarified;
    static String route(String q,int d,String expected) {
        Shell s=new Shell();
        String reply=s.submit(q);
        if(s.clarifying()) {
            if(expected.equals("-"))return "unexpected question";
            reply=s.submit(expected);
            if(s.clarifying())return "wrong choices";
        } else if(reply.startsWith("Unsure.")) {
            if(expected.equals("-") || !reply.equals("Unsure. Say "+expected+" if that is what you meant."))return "wrong hint";
            clarified++;
            reply=s.submit(expected);
        } else if(s.suggesting()) {
            if(expected.equals("-") || !reply.equals("Did you mean "+expected+"?")) return "wrong suggestion";
            reply=s.submit("yes");
        }
        if(!reply.endsWith("Or say cancel.") && !s.reviewing()) return "-";
        if(expected.equals("-") || s.reviewing()) return "unexpected route";
        String[] data={"","12 8","link button","on off","hello world","2028-02-28 2028-03-13","2026-01-01 1 food"};
        String preview=s.submit(data[d]);
        Plan wanted=new Plan(d,data[d],expected);
        return s.reviewing() && s.context().equals(Shell.MODES[d]+" in memory")
            && preview.startsWith(wanted.title()+"\n") ? expected : "wrong route";
    }
    public static void main(String[] args) throws Exception {
        BufferedReader in=new BufferedReader(new InputStreamReader(System.in,"UTF-8"));
        int[][] counts=new int[4][4];
        String line;
        while((line=in.readLine())!=null) {
            String[] parts=line.split("\t");
            int d=Integer.parseInt(parts[0]);
            String expected=parts[1],q=parts[2];
            if(!expected.equals("-") && !Arrays.asList(Engine.EXAMPLES[d]).contains(expected)) throw new AssertionError();
            int[] predictions={Suggest.spelling(d,q,Collections.emptyMap()),Ensemble.index(d,q),
                Suggest.index(d,q,Collections.emptyMap())};
            String routed=route(q,d,expected);
            for(int i=0;i<4;i++) {
                String actual=i==3?routed:label(d,predictions[i]);
                if(expected.equals("-")) counts[i][actual.equals("-")?2:3]++;
                else if(actual.equals(expected)) counts[i][0]++;
                else counts[i][actual.equals("-")?1:3]++;
            }
            System.out.println(line+"\t"+label(d,predictions[2])+"\t"+routed);
        }
        System.out.println("Explicit restatements: "+clarified);
        System.out.println("Correct, missed, stopped, wrong or unwanted");
        for(int[] row:counts) System.out.println(Arrays.toString(row));
        if(counts[3][3]!=0 || counts[3][0]<24 || counts[2][3]!=0 || counts[2][0]<=counts[0][0]) throw new AssertionError();
    }
}
