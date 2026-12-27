package lab.pocket;

import java.util.*;
import java.io.*;

/** Optional adb shell entry point for the isolated on-device model runner. */
public final class ExpertCli {
    static boolean eligible(String raw) {
        String q=Engine.key(raw).replaceFirst("[?.]$","");
        if(!q.matches("[a-z ]{3,96}") || Ensemble.blocked(q) ||
           q.matches(".*\\b(teach|forget|timer|event|call|message|text|book|schedule|skip|drop|filter|ignore|less|more|minus|over|under|above|below|top|bottom|outliers|refunds|third|some|each|tax|discount)\\b.*"))
            return false;
        Shell s=new Shell();
        return s.submit(q).startsWith("I couldn't match");
    }

    static String hint(String raw,String label) {
        if(!eligible(raw))return "STOP";
        String q=Engine.key(raw);
        // The model can propose a menu item only with independent supporting terms.
        if(label.equals("SUM") && q.matches(".*\\b(sum|total|combine|combined|add|together)\\b.*"))return "Sum";
        if(label.equals("MEAN") && q.matches(".*\\b(mean|average|typical)\\b.*"))return "Average";
        if(label.equals("MAX") && q.matches(".*\\b(largest|biggest|highest|maximum|greatest)\\b.*"))return "Maximum";
        return "STOP";
    }

    public static void main(String[] args) throws IOException {
        String raw=new BufferedReader(new InputStreamReader(System.in,"UTF-8")).readLine();
        if(raw==null || raw.length()>96 || !raw.matches("[a-zA-Z ]{3,96}[?.]?")) {System.out.println("STOP");return;}
        System.out.println(args.length==0?(eligible(raw)?"ASK":"STOP"):hint(raw,args[0]));
    }
}
