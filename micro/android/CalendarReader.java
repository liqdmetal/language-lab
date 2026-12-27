package lab.pocket;

import android.content.*;
import android.database.Cursor;
import android.net.Uri;
import android.os.CancellationSignal;
import android.provider.CalendarContract.*;
import java.time.*;
import java.util.*;

final class CalendarReader {
    static final String PERMISSION="android.permission.READ_CALENDAR";
    static final String[] FIELDS={Instances.BEGIN,Instances.END,Instances.ALL_DAY,Instances.VISIBLE,
        Instances.AVAILABILITY,Instances.STATUS,Instances.SELF_ATTENDEE_STATUS};
    static List<Availability.Block> query(ContentResolver resolver,ZonedDateTime now,int buffer,CancellationSignal signal) {
        Uri.Builder uri=Instances.CONTENT_URI.buildUpon();
        // Pad for UTC-encoded all-day dates and tomorrow's pre-event travel.
        LocalDate day=now.toLocalDate();
        long utc=day.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli();
        long end=day.plusDays(1).atStartOfDay(now.getZone()).toInstant().toEpochMilli()+buffer*60000L;
        ContentUris.appendId(uri,Math.min(utc,now.toInstant().toEpochMilli()));
        ContentUris.appendId(uri,Math.max(utc+86400000L,end));
        try(Cursor c=resolver.query(uri.build(),FIELDS,null,null,null,signal)) {
            if(c==null)throw new IllegalStateException();
            return decode(c,now.getZone());
        }
    }
    static List<Availability.Block> decode(Cursor c,ZoneId zone) {
        List<Availability.Block> blocks=new ArrayList<>();
        while(c.moveToNext()) {
            if(c.getInt(3)==0 || c.getInt(4)==Events.AVAILABILITY_FREE || c.getInt(5)==Events.STATUS_CANCELED
                    || c.getInt(6)==Attendees.ATTENDEE_STATUS_DECLINED)continue;
            if(c.isNull(0) || c.isNull(1))throw new IllegalStateException();
            boolean day=c.getInt(2)!=0;
            Instant start=Instant.ofEpochMilli(c.getLong(0)),end=Instant.ofEpochMilli(c.getLong(1));
            if(day) {
                start=start.atZone(ZoneOffset.UTC).toLocalDate().atStartOfDay(zone).toInstant();
                end=end.atZone(ZoneOffset.UTC).toLocalDate().atStartOfDay(zone).toInstant();
            }
            blocks.add(new Availability.Block(start,end,day));
        }
        return blocks;
    }
}
