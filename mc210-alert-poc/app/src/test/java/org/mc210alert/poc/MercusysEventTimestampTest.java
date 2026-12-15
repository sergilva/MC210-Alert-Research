package org.mc210alert.poc;
import org.junit.Test;
import java.time.*;
import static org.junit.Assert.assertEquals;
public class MercusysEventTimestampTest {
 private static final ZoneId UTC=ZoneId.of("UTC");
 @Test public void parsesSameDay(){long p=Instant.parse("2026-12-15T12:00:05Z").toEpochMilli();long a=MercusysEventTimestamp.parseEpochSeconds("\"Hall\": movimento foi detectado em 12:00:03.",p,UTC);assertEquals(Instant.parse("2026-12-15T12:00:03Z").getEpochSecond(),a);}
 @Test public void resolvesPreviousDayAtMidnight(){long p=Instant.parse("2026-12-15T00:00:05Z").toEpochMilli();long a=MercusysEventTimestamp.parseEpochSeconds("\"Hall\": pessoa detetada em 23:59:58.",p,UTC);assertEquals(Instant.parse("2026-12-14T23:59:58Z").getEpochSecond(),a);}
 @Test public void rejectsMissingTime(){long p=Instant.parse("2026-12-15T12:00:05Z").toEpochMilli();assertEquals(-1L,MercusysEventTimestamp.parseEpochSeconds("\"Hall\": movimento detetado.",p,UTC));}
}
