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
    public static void main(String[] args) throws Exception {
        check(parse(bytes("\ufeffItem,Qty\r\n\"A,B\",7\r\n\"B\nC\",-2"),true).containsValue("7 -2"));
        check(parse(bytes("2\n-4 5"),false).size()==1);
        check(parse(bytes("Unit\tOther\n3\t9"),false).size()==2);
        reject(bytes("value\n1\n\n9"),true);
        reject(bytes("a,b\n1,2\n3"),true);
        reject(bytes("value\n\"4"),true);
        reject(bytes("value\n\"4\"oops"),true);
        reject(bytes("1,000"),false);
        reject(bytes("0.25"),true);
        reject(bytes("2e9"),true);
        reject(bytes("178956971"),true);
        reject(new byte[]{(byte)0xfe,(byte)0xff},true);
        reject(new byte[ImportData.LIMIT+1],false);
        check(parse(workbook("<c r=\"A2\"><v>23</v></c>"),false).containsValue("23"));
        reject(workbook("<c r=\"A2\"><f>SUM(B1)</f><v>12</v></c>"),false);
        reject(workbook("<c r=\"A2\" s=\"1\"><v>12345</v></c>"),false);
        reject(workbook("<c r=\"A2\"><v>3.4</v></c>"),false);
        check(Engine.teachable("weekly tally") && !Engine.teachable("delete rows") && !Engine.teachable("sum"));
        check(Engine.predict(1,"add these up")==1 && Engine.predict(1,"please find the average")==2);
        check(Engine.predict(2,"link count")==3 && Engine.predict(3,"how many are off?")==6);
        System.out.println("PASS imports, shortcuts and offline phrasing");
    }
}
