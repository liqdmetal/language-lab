package lab.pocket;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.zip.*;

public final class ImportChecks {
    static void check(boolean value) {if (!value) throw new AssertionError();}
    static Map<String,String> parse(byte[] bytes,boolean csv) throws Exception {
        return ImportData.parse(new ByteArrayInputStream(bytes),csv);
    }
    static byte[] bytes(String s) {return s.getBytes(StandardCharsets.UTF_8);}
    static void reject(byte[] bytes,boolean csv) throws Exception {
        try {parse(bytes,csv); throw new AssertionError("accepted invalid data");}
        catch(IllegalArgumentException | IOException expected) {}
    }
    static byte[] workbook(String cell) throws IOException {
        ByteArrayOutputStream raw=new ByteArrayOutputStream();
        try(ZipOutputStream z=new ZipOutputStream(raw)) {
            z.putNextEntry(new ZipEntry("xl/workbook.xml"));
            z.write(bytes("<workbook><sheets><sheet name=\"Items\"/></sheets></workbook>"));
            z.putNextEntry(new ZipEntry("xl/sharedStrings.xml"));
            z.write(bytes("<sst><si><t>Units</t></si></sst>"));
            z.putNextEntry(new ZipEntry("xl/worksheets/sheet1.xml"));
            z.write(bytes("<worksheet><sheetData><row r=\"1\"><c r=\"A1\" t=\"s\"><v>0</v></c></row>"
                 +"<row r=\"2\">"+cell+"</row></sheetData></worksheet>"));
        }
        return raw.toByteArray();
    }
    static void documents() throws Exception {
        String[][] samples={
            {"First note\n\nSecond note","4","2"},
            {"\t \n\r\n","0","0"},
            {"one\r\ntwo\rthree\nfour\n","4","4"},
            {"\u732b\u00a0dog\u2028  \u2029a\u0085b","4","3"},
            {"a,b!   c-d \t...","3","1"},
            {"send this file\ncount words","5","2"}
        };
        for(String[] row:samples) {
            String text=Document.read(new ByteArrayInputStream(bytes("\ufeff"+row[0])));
            check(text.equals(row[0]));
            for(int n=0;n<2;n++) {
                String q=Engine.EXAMPLES[4][n];
                Engine.Preview preview=new Engine.Preview(4,text,q);
                check(preview.approve(4,text,q).equals(row[n+1]));
                try {preview.approve(4,"X"+text.substring(1),q); throw new AssertionError();}
                catch(IllegalStateException expected) {}
                try {preview.approve(4,text,Engine.EXAMPLES[4][1-n]); throw new AssertionError();}
                catch(IllegalStateException expected) {}
            }
        }
        check(Engine.predict(4,"How many words are there in this document?")==7);
        check(Engine.predict(4,"Please count non-empty lines.")==8);
        for(String q:new String[]{"count lines","count unique words","count words in paragraph one",
                "count words and share","don't count words","count words except numbers",
                "count nonblank lines or words","email the word count","count words in this file and delete it"})
            check(Engine.predict(4,q)==0 && !Engine.teachable(q));
        String max=new String(new char[32768]).replace('\0','x');
        check(Document.read(new ByteArrayInputStream(bytes(max))).equals(max));
        for(byte[] bad:new byte[][]{bytes(""),bytes("\0"),bytes(max+"x"),{(byte)0xff}}) {
            try {Document.read(new ByteArrayInputStream(bad)); throw new AssertionError();}
            catch(IOException | IllegalArgumentException expected) {}
        }
        for(int d=0;d<=5;d++) for(int op=0;op<=9;op++) for(int size:new int[]{-1,0,1,32768,32769})
            check(Learned.validText(d,op,size)==(d==4 && (op==7 || op==8) && size>=1 && size<=32768));
    }
    public static void main(String[] args) throws Exception {
        documents();
        check(parse(bytes("\ufeffItem,Qty\r\n\"A,B\",7\r\n\"B\nC\",-2"),true).containsValue("7 -2"));
        check(parse(bytes("2\n-4 5"),false).size()==1);
        check(parse(bytes("Unit\tOther\n3\t9"),false).size()==2);
        reject(bytes("value\n1\n\n9"),true);
        reject(bytes("a,b\n1,2\n3"),true);
        reject(bytes("value\n\"4"),true);
        reject(bytes("value\n\"4\"oops"),true);
        reject(bytes("1,000"),false);
        check(parse(bytes("0.25"),true).containsValue("0.25"));
        reject(bytes("0.251"),true);
        reject(bytes("2e9"),true);
        reject(bytes("178956971"),true);
        reject(new byte[]{(byte)0xfe,(byte)0xff},true);
        reject(new byte[ImportData.LIMIT+1],false);
        check(parse(workbook("<c r=\"A2\"><v>23</v></c>"),false).containsValue("23"));
        reject(workbook("<c r=\"A2\"><f>SUM(B1)</f><v>12</v></c>"),false);
        reject(workbook("<c r=\"A2\" s=\"1\"><v>12345</v></c>"),false);
        check(parse(workbook("<c r=\"A2\"><v>3.4</v></c>"),false).containsValue("3.4"));
        check(Engine.teachable("weekly tally") && !Engine.teachable("delete rows") && !Engine.teachable("sum"));
        check(Engine.predict(1,"add these up")==1 && Engine.predict(1,"please find the average")==2);
        check(Engine.predict(2,"link count")==3 && Engine.predict(3,"how many are off?")==6);
        System.out.println("PASS documents, imports, shortcuts and offline phrasing");
    }
}
