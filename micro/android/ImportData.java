package lab.pocket;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.*;
import javax.xml.parsers.SAXParserFactory;
import org.xml.sax.*;
import org.xml.sax.helpers.DefaultHandler;

/** Bounded, read-only UTF-8 or plain single-sheet workbook import. */
final class ImportData {
    static final int LIMIT = 1024 * 1024;
    static IllegalArgumentException invalid(String reason) { return new IllegalArgumentException(reason); }

    static byte[] read(InputStream in, int max) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int n;
        while ((n=in.read(buffer)) != -1) {
            if (bytes.size()+n > max) throw invalid("File too large. Choose a smaller selection.");
            bytes.write(buffer,0,n);
        }
        return bytes.toByteArray();
    }

    static String utf8(byte[] bytes) throws IOException {
        String s=StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString();
        if (s.indexOf('\0')>=0) throw invalid("Expected UTF-8 text.");
        return s.startsWith("\ufeff")?s.substring(1):s;
    }

    static Map<String,String> parse(InputStream in, boolean csv) throws Exception {
        byte[] raw=read(in,LIMIT);
        if (raw.length>=4 && raw[0]=='P' && raw[1]=='K') return workbook(raw);
        String text=utf8(raw).replaceFirst("[\\r\\n]+$", "");
        if (text.length()>32768) throw invalid("Text exceeds 32 KB.");
        if (!csv && !text.contains("\t")) {
            Engine.parse(1,text);
            return Collections.singletonMap("Text",text);
        }
        return columns(table(text,text.contains("\t")?'\t':','));
    }

    static String expenses(String source) {
        if(source.length()>4096) throw invalid("Choose up to 12 expenses.");
        String text=source.replaceFirst("[\\r\\n]+$", "");
        if(text.contains(",")) {
            List<String> lines=new ArrayList<>();
            int rowNumber=0;
            for(String[] row:table(text,',')) {
                rowNumber++;
                if(row.length!=3) throw invalid("Expected date, amount and category.");
                if(lines.isEmpty() && row[0].equalsIgnoreCase("date") &&
                   row[1].equalsIgnoreCase("amount") && row[2].equalsIgnoreCase("category") &&
                   rowNumber==1) continue;
                if(!row[0].matches("[0-9]{4}-[0-9]{2}-[0-9]{2}") ||
                   !Engine.NUMBER.matcher(row[1]).matches() ||
                   !row[2].matches("[\\p{L}0-9][\\p{L}0-9 _-]{0,31}"))
                    throw invalid("Check expense columns.");
                lines.add(String.join(" ",row));
            }
            text=String.join("\n",lines);
        }
        new Engine.Preview(6,text,"Category totals");
        return text;
    }

    static List<String[]> table(String text, char separator) {
        List<String[]> rows=new ArrayList<>();
        List<String> fields=new ArrayList<>();
        StringBuilder cell=new StringBuilder();
        boolean quoted=false,closed=false;
        for(int i=0;i<=text.length();i++) {
            char c=i==text.length()?'\n':text.charAt(i);
            if(quoted) {
                if(c!='"') cell.append(c);
                else if(i+1<text.length() && text.charAt(i+1)=='"') {cell.append('"'); i++;}
                else {quoted=false; closed=true;}
            } else if(c==separator || c=='\r' || c=='\n') {
                if(fields.size()>=32) throw invalid("Too many columns.");
                fields.add(cell.toString().trim()); cell.setLength(0); closed=false;
                if(c!=separator) {
                    if(c=='\r' && i+1<text.length() && text.charAt(i+1)=='\n') i++;
                    rows.add(fields.toArray(new String[0])); fields.clear();
                    if(rows.size()>13) throw invalid("Select at most 12 data rows.");
                }
            } else if(c=='"' && cell.length()==0 && !closed) quoted=true;
            else if(closed || c=='"') throw invalid("Bad quote in row "+(rows.size()+1)+", column "+(fields.size()+1));
            else cell.append(c);
            if(cell.length()>256) throw invalid("Field too long.");
        }
        if(quoted) throw invalid("Unclosed quote in row "+(rows.size()+1));
        return rows;
    }

    static Map<String,String> columns(List<String[]> rows) {
        if(rows.isEmpty() || rows.get(0).length>32) throw invalid("Choose a table with 1 to 32 columns.");
        int width=rows.get(0).length;
        for(String[] row:rows) if(row.length!=width) throw invalid("Rows must have the same number of columns.");
        boolean header=true;
        for(String field:rows.get(0)) if(!field.matches("[\\p{L}][\\p{L}0-9 _-]{0,39}")) header=false;
        int start=header?1:0;
        if(rows.size()-start>12) throw invalid("Select up to 12 data rows.");
        Map<String,String> out=new LinkedHashMap<>();
        for(int col=0;col<width;col++) {
            StringBuilder values=new StringBuilder();
            for(int r=start;r<rows.size();r++) {
                String s=rows.get(r)[col];
                if(!Engine.NUMBER.matcher(s).matches()) {values.setLength(0); break;}
                if (values.length()>0) values.append(' ');
                values.append(s);
            }
            if(values.length()>0) {
                try {Engine.parse(1,values.toString());}
                catch (IllegalArgumentException bad) {continue;}
                out.put("Column "+(col+1)+(header?" · "+rows.get(0)[col]:""),values.toString());
            }
        }
        if(out.isEmpty()) throw invalid("Choose a complete numeric column with up to two decimal places.");
        return out;
    }

    static Map<String,String> workbook(byte[] raw) throws Exception {
        Map<String,byte[]> parts=new HashMap<>();
        int available=4*LIMIT, entries=0;
        try(ZipInputStream z=new ZipInputStream(new ByteArrayInputStream(raw))) {
            for(ZipEntry entry;(entry=z.getNextEntry())!=null;) {
                String name=entry.getName();
                if(++entries>128 || parts.containsKey(name) || name.contains("..") ||
                   name.toLowerCase(Locale.ROOT).contains("vbaproject") ||
                   (name.matches("xl/worksheets/[^/]+\\.xml") && !name.equals("xl/worksheets/sheet1.xml")))
                    throw invalid("Choose a plain single-sheet workbook.");
                byte[] bytes=read(z,available);
                available-=bytes.length;
                parts.put(name,bytes);
            }
        }
        if(!parts.containsKey("xl/workbook.xml") || !parts.containsKey("xl/worksheets/sheet1.xml"))
            throw invalid("Choose an XLSX workbook.");
        Sheet handler=new Sheet();
        handler.parse(parts.get("xl/workbook.xml"));
        if(handler.sheets!=1) throw invalid("Choose one visible sheet.");
        if(parts.containsKey("xl/sharedStrings.xml")) handler.parse(parts.get("xl/sharedStrings.xml"));
        handler.parse(parts.get("xl/worksheets/sheet1.xml"));
        return columns(handler.rows);
    }

    static final class Sheet extends DefaultHandler {
        final List<String> shared=new ArrayList<>();
        final List<String[]> rows=new ArrayList<>();
        final List<String> row=new ArrayList<>();
        StringBuilder value;
        String type;
        int depth, sheets;
        boolean reading;
        void parse(byte[] bytes) throws Exception {
            String xml=utf8(bytes);
            if(xml.contains("<!DOCTYPE") || xml.contains("<!ENTITY")) throw invalid("Unsupported workbook XML.");
            SAXParserFactory f=SAXParserFactory.newInstance();
            f.setNamespaceAware(true);
            f.newSAXParser().parse(new InputSource(new StringReader(xml)),this);
        }
        public InputSource resolveEntity(String pub,String sys) throws SAXException {throw new SAXException("External data");}
        public void startElement(String uri,String tag,String q,Attributes a) {
            if(++depth>32) throw invalid("Workbook structure too deep.");
            if(tag.equals("sheet")) {
                sheets++;
                if(a.getValue("state")!=null && !"visible".equals(a.getValue("state"))) throw invalid("Hidden sheet.");
            }
            if(tag.equals("f") || tag.equals("mergeCell") || "1".equals(a.getValue("hidden")) || "true".equals(a.getValue("hidden")))
                throw invalid("Remove formulas, merges and hidden rows or columns first.");
            if(tag.equals("si")) {value=new StringBuilder();}
            if(tag.equals("row")) {
                if(rows.size()>=13 || !String.valueOf(rows.size()+1).equals(a.getValue("r")))
                    throw invalid("Start in A1 and use up to 12 consecutive data rows.");
                row.clear();
            }
            if(tag.equals("c")) {
                int col=row.size();
                String ref=(col<26?"":"A")+(char)('A'+col%26)+(rows.size()+1);
                if(col>=32 || !ref.equals(a.getValue("r"))) throw invalid("Use a rectangular table starting in A1.");
                type=a.getValue("t"); value=new StringBuilder();
                if(type!=null && !type.equals("n") && !type.equals("s") && !type.equals("inlineStr"))
                    throw invalid("Unsupported cell type.");
                if((type==null || type.equals("n")) && a.getValue("s")!=null && !"0".equals(a.getValue("s")))
                    throw invalid("Use unformatted numbers to avoid converting dates or percentages.");
            }
            if(tag.equals("v") || tag.equals("t")) reading=true;
        }
        public void characters(char[] ch,int start,int len) {
            if(reading && value!=null) {
                if(value.length()+len>256) throw invalid("Cell too long.");
                value.append(ch,start,len);
            }
        }
        public void endElement(String uri,String tag,String q) {
            depth--;
            if(tag.equals("v") || tag.equals("t")) reading=false;
            if(tag.equals("si")) {
                if(shared.size()>=512) throw invalid("Too many text cells.");
                shared.add(value.toString());
            }
            if(tag.equals("c")) {
                String s=value.toString();
                if("s".equals(type)) s=shared.get(Integer.parseInt(s));
                row.add(s);
            }
            if(tag.equals("row")) rows.add(row.toArray(new String[0]));
        }
    }
}
