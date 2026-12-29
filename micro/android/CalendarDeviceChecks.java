package lab.pocket;

import android.database.MatrixCursor;
import android.provider.CalendarContract.*;
import java.time.*;
import java.util.*;

/** Run via app_process using only synthetic Android cursor rows. */
public final class CalendarDeviceChecks {
    public static void main(String[] args) {
        ZoneId zone=ZoneId.of("America/Denver");
        long day=Instant.parse("2027-03-14T00:00:00Z").toEpochMilli();
        try(MatrixCursor c=new MatrixCursor(CalendarReader.FIELDS)) {
            c.addRow(new Object[]{day,day+86400000,1,1,0,0,0});
            c.addRow(new Object[]{day,day+60000,0,1,Events.AVAILABILITY_FREE,0,0});
            c.addRow(new Object[]{day,day+60000,0,0,0,0,0});
            c.addRow(new Object[]{day,day+60000,0,1,0,Events.STATUS_CANCELED,0});
            c.addRow(new Object[]{day,day+60000,0,1,0,0,Attendees.ATTENDEE_STATUS_DECLINED});
            c.addRow(new Object[]{day,day+60000,0,1,Events.AVAILABILITY_TENTATIVE,null,null});
            List<Availability.Block> blocks=CalendarReader.decode(c,zone);
            Availability.Block b=blocks.get(0);
            if(blocks.size()!=2 || !b.start.equals(Instant.parse("2027-03-14T07:00:00Z"))
                    || Duration.between(b.start,b.end).toHours()!=23 || blocks.get(1).start.toEpochMilli()!=day)
                throw new AssertionError("calendar filtering");
            System.out.println("PASS Android synthetic calendar rows, declined/free/hidden/canceled, tentative and DST all-day");
        }
    }
}
