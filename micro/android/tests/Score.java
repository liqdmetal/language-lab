package lab.pocket;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

/** Test-only stdin scoring tool, excluded from APK. */
public final class Score {
    public static void main(String[] args) throws Exception {
        BufferedReader in=new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
        int correct=0, missed=0, blocked=0, unwanted=0, wrong=0, index=0;
        String line;
        while((line=in.readLine())!=null) {
            String[] pair=line.split("\t",-1);
            if(pair.length!=2 || !pair[0].matches("SUM|MEAN|MIN|MAX|MEDIAN|RANGE|LEFT|USED|NONE")) throw new IllegalArgumentException();
            int op=Engine.predict(1,pair[1]);
            String predicted=op==1?"SUM":op==2?"MEAN":
                op==Engine.MIN?"MIN":op==Engine.MAX?"MAX":op==Engine.MEDIAN?"MEDIAN":
                op==Engine.RANGE?"RANGE":op==Engine.LEFT?"LEFT":op==Engine.USED?"USED":op==0?"NONE":"UNKNOWN";
            if(pair[0].equals("NONE")) {
                if(op==0) blocked++; else unwanted++;
            } else if(predicted.equals(pair[0])) correct++;
            else if(op==0) missed++;
            else wrong++;
            System.out.println(++index+" "+pair[0]+" "+predicted);
        }
        if(index==0) throw new IllegalArgumentException("missing evaluation cases");
        System.out.printf("correct=%d missed=%d stopped=%d unwanted=%d wrong=%d%n",correct,missed,blocked,unwanted,wrong);
        if(wrong+unwanted+missed>0) throw new AssertionError("incorrect proposal");
    }
}
