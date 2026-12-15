package org.mc210alert.poc;
import java.time.*;
import java.util.regex.*;
public final class MercusysEventTimestamp {
 private static final Pattern TIME=Pattern.compile("(?<!\\d)([01]?\\d|2[0-3]):([0-5]\\d):([0-5]\\d)(?!\\d)");
 private MercusysEventTimestamp(){}
 public static long parseEpochSeconds(String text,long postedMillis,ZoneId zone){
  if(text==null||text.isEmpty()||postedMillis<=0||zone==null)return -1L;
  Matcher m=TIME.matcher(text); if(!m.find())return -1L;
  final LocalTime t; try{t=LocalTime.of(Integer.parseInt(m.group(1)),Integer.parseInt(m.group(2)),Integer.parseInt(m.group(3)));}catch(RuntimeException e){return -1L;}
  LocalDateTime posted=Instant.ofEpochMilli(postedMillis).atZone(zone).toLocalDateTime();
  LocalDate d=posted.toLocalDate(); LocalDateTime best=null; long distance=Long.MAX_VALUE;
  for(int n=-1;n<=1;n++){LocalDateTime c=LocalDateTime.of(d.plusDays(n),t);long delta=Math.abs(c.atZone(zone).toInstant().toEpochMilli()-postedMillis);if(delta<distance){best=c;distance=delta;}}
  return best==null?-1L:best.atZone(zone).toEpochSecond();
 }
}
