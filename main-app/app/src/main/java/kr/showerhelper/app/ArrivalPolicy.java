package kr.showerhelper.app;
import java.time.*;
/** In-memory observation: a new process deliberately requires seeing home again. */
final class ArrivalPolicy {
 static final long CONFIRM=30000, MAX_GAP=10000;
 final long absence;
 static final long WORKOUT_ABSENCE = 20 * 60_000L;
 long last=-1,candidate=-1;
 long qualifyingGap;
 boolean away;
 ArrivalPolicy(long absence){this.absence=absence;}
 void invalidate(){last=-1;candidate=-1;away=false;}
 Event packet(long time,long wall){
  if(last>=0 && time<=last)return null;
  if(last<0){last=time;return null;}
  long gap=time-last;
  if(gap >= Math.min(absence, WORKOUT_ABSENCE)){
   qualifyingGap=away ? Math.max(qualifyingGap,gap) : gap;
   away=true;
  }
  if(away){
   if(candidate<0 || gap>=MAX_GAP)candidate=time;
   if(time-candidate>=CONFIRM){
    String evening=window(wall);
    ZonedDateTime local=Instant.ofEpochMilli(wall).atZone(ZoneId.of("Asia/Seoul"));
    LocalTime confirmedAt = local.toLocalTime();
    boolean workout = !confirmedAt.isBefore(LocalTime.of(8, 30)) && confirmedAt.isBefore(LocalTime.of(13, 0));
    away=false;
    candidate=-1;
    last=time;
    if(workout && qualifyingGap>=WORKOUT_ABSENCE)return new Event("workout-"+local.toLocalDate());
    if(qualifyingGap>=absence)return new Event(evening);
    return null;
   }
  }
  last=time;return null;
 }
 static String window(long wall){
  ZonedDateTime t=Instant.ofEpochMilli(wall).atZone(ZoneId.of("Asia/Seoul"));
  if(t.getHour()>=18)return t.toLocalDate().toString();
  if(t.getHour()<1)return t.toLocalDate().minusDays(1).toString();
  return null;
 }
 static final class Event {final String window;Event(String window){this.window=window;}}
}
