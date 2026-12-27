package lab.pocket;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

/** Same limited vocabulary as the synthetic model probe. No step is executed. */
public final class ProbeBaseline {
    public static void main(String[] args) throws Exception {
        BufferedReader in=new BufferedReader(new InputStreamReader(System.in,StandardCharsets.UTF_8));
        String q;
        while((q=in.readLine())!=null) {
            String label="NONE";
            try {
                Plan p=new Plan(1,"3 1 7",q);
                if(!p.multiple()) {
                    if(p.first()==1) label="SUM";
                    if(p.first()==2) label="MEAN";
                    if(p.first()==Engine.MAX) label="MAX";
                }
            } catch(IllegalArgumentException unsupported) {
                // A clarification counts as abstention.
            }
            System.out.println(label);
        }
    }
}
