package lab.pocket;

import java.io.FileInputStream;
import java.io.InputStream;
import java.util.Map;

public final class FileCheck {
    public static void main(String[] args) throws Exception {
        try(InputStream in=new FileInputStream(args[0])) {
            Map<String,String> data=ImportData.parse(in,args[0].endsWith(".csv"));
            if (args[1].equals("reject")) throw new AssertionError("Expected rejection");
            if (data.size()!=1 || !data.containsValue(args[1])) throw new AssertionError("Wrong selection");
            String column=data.values().iterator().next();
            String[] results={"-2","7","5/2","9"};
            for(int i=0;i<results.length;i++) {
                String q=Engine.EXAMPLES[1][i+2];
                if(!new Engine.Preview(1,column,q).approve(1,column,q).equals(results[i]))
                    throw new AssertionError("Wrong statistic for "+q);
            }
        } catch(IllegalArgumentException ex) {
            if (!args[1].equals("reject")) throw ex;
        }
    }
}
