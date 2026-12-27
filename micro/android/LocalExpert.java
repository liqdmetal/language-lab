package lab.pocket;

import java.io.*;
import java.security.MessageDigest;
import java.util.concurrent.*;

/** Optional CPU-only runner. No shell, network, stored prompts, or executable model output. */
final class LocalExpert {
    static final String HELP="import expert\nenable expert\ndisable expert\nremove expert\nexpert status\n\n"
        +"On a missed whole-selection request, ask the optional local 4B model. "
        +"It can suggest Sum, Average, Maximum, Count words, Weekdays or Category totals. Review before use. Tap Cancel to stop.";
    private static final String HASH="ba476fb88f856d329ce98786e26b6574b2c556864f9651132d46a0589b74272c";
    private final File runner,model,cache;
    private Process process;
    private volatile boolean cancelled;
    LocalExpert(File lib,File files,File cache) {
        runner=new File(lib,"libpocket-expert.so");
        model=new File(files,"dory.gguf");
        this.cache=cache;
    }
    boolean available() {return runner.canExecute();}
    boolean remove() {return !model.exists() || model.delete();}
    void install(InputStream stream) throws Exception {
        if(stream==null)throw new IOException();
        File part=File.createTempFile("dory-import-",".part",model.getParentFile());
        try {
            MessageDigest hash=MessageDigest.getInstance("SHA-256");
            try(OutputStream out=new FileOutputStream(part)) {
                byte[] buf=new byte[1024*1024];
                long total=0;
                for(int n;(n=stream.read(buf))!=-1;) {
                    total+=n;
                    if(cancelled || total>2763124960L)throw new IOException();
                    hash.update(buf,0,n);out.write(buf,0,n);
                }
            }
            byte[] digest=hash.digest();
            for(int i=0;i<digest.length;i++)if((digest[i]&255)!=Integer.parseInt(HASH.substring(i*2,i*2+2),16))
                throw new IOException("Model mismatch");
            synchronized(this) {
                if(cancelled || !part.renameTo(model))throw new IOException();
            }
        } finally {part.delete();}
    }
    boolean installed() {return runner.canExecute() && model.length()==2763124960L;}
    synchronized void cancel() {
        cancelled=true;
        Process p=process;
        if(p!=null)p.destroyForcibly();
    }
    static String label(String output) {
        return output.matches("(SUM|MEAN|MAX|WORD|DAY|COST)\\n")?output.trim():"NONE";
    }
    String run(String query) throws Exception {
        if(!installed() || !ExpertCli.escalatable(query))return "STOP";
        ProcessBuilder pb=new ProcessBuilder(runner.getAbsolutePath(),model.getAbsolutePath());
        ReadIntent read=ReadIntent.match(query);
        if(read!=null)pb.command().add("reads");
        pb.directory(cache).redirectError(new File("/dev/null"));
        final Process child;
        synchronized(this) {
            if(cancelled)throw new InterruptedException();
            if(process!=null)throw new IllegalStateException("Expert already running");
            process=child=pb.start();
        }
        try {
            try(OutputStream input=child.getOutputStream()) {
                input.write((read==null?query:read.cue(query)).getBytes("US-ASCII"));
            }
            if(!child.waitFor(35,TimeUnit.SECONDS))throw new TimeoutException("Expert timed out");
            if(cancelled)throw new InterruptedException();
            try(InputStream in=child.getInputStream()) {
                byte[] buf=new byte[16];int n=0;
                while(n<buf.length) {
                    int size=in.read(buf,n,buf.length-n);
                    if(size<0)break;
                    n+=size;
                }
                if(child.exitValue()!=0)throw new IOException("Exit "+child.exitValue());
                return n==buf.length?"STOP":ExpertCli.hint(query,label(new String(buf,0,n,"UTF-8")));
            }
        } finally {
            // Only an explicit cancel retires the job. Reap each subprocess independently.
            try {
                if(child.isAlive()) {
                    child.destroyForcibly();
                    child.waitFor(2,TimeUnit.SECONDS);
                }
            } finally {
                synchronized(this) {process=null;}
            }
        }
    }
}
