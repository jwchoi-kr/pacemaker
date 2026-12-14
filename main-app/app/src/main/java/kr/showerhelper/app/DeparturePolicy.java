package kr.showerhelper.app;

import java.time.*;

final class DeparturePolicy {
    enum Action { NONE, START, LOCK, FINISH }
    static final long WAKE = 60_000, GRACE = 20 * 60_000, AWAY = 3 * 60_000;
    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private long awakeSince = -1;
    private String candidateDay;

    void resetWake() { awakeSince = -1; candidateDay = null; }

    Action evaluate(ZonedDateTime time, long now, boolean screenActive, boolean scanning,
                    long observationStart, long lastSeen, boolean packet, String usedDay,
                    long deadline, boolean locked) {
        ZonedDateTime local = time.withZoneSameInstant(SEOUL);
        String day = local.toLocalDate().toString();
        boolean weekend = local.getDayOfWeek().getValue() >= 6;
        if (deadline >= 0 || locked) {
            resetWake();
            if (!weekend || !day.equals(usedDay)) return Action.FINISH;
            if (!scanning) return !locked && now >= deadline ? Action.LOCK : Action.NONE;
            if (now - Math.max(observationStart,lastSeen) >= AWAY) return Action.FINISH;
            // A new home packet after the deadline distinguishes being home from just leaving.
            if (!locked && packet && lastSeen >= deadline) return Action.LOCK;
            return Action.NONE;
        }
        if (!weekend || local.getHour()<8 || local.getHour()>=11 || day.equals(usedDay)
                || !screenActive || !scanning || lastSeen<0 || now-lastSeen>=ArrivalPolicy.MAX_GAP) {
            resetWake();
            return Action.NONE;
        }
        if (!day.equals(candidateDay)) {
            candidateDay = day;
            awakeSince = now;
        }
        if (now-awakeSince < WAKE) return Action.NONE;
        resetWake();
        return Action.START;
    }
}
