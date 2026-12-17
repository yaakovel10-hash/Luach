package il.luach.app;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZonedDateTime;

/** מעדכן הכול בשקיעה, בחצות ובהפעלת הטלפון, ושולח תזכורות לאירועים. */
public class Ticker extends BroadcastReceiver {
    static final String TICK = "il.luach.TICK", REM = "il.luach.REM", REPOST = "il.luach.REPOST";

    @Override
    public void onReceive(Context c, Intent i) {
        String a = i.getAction() == null ? "" : i.getAction();
        if (REM.equals(a)) {
            Notif.reminder(c, i.getStringExtra("t"), i.getStringExtra("w"), i.getStringExtra("d"), i.getIntExtra("id", 0));
            Store.prefs(c).edit().putString("lastRem", i.getStringExtra("k")).apply();
        }
        if (REPOST.equals(a)) { Notif.update(c); return; }
        if (Intent.ACTION_BOOT_COMPLETED.equals(a) || Intent.ACTION_MY_PACKAGE_REPLACED.equals(a)) DateService.start(c);
        refresh(c);
    }

    static void refresh(Context c) {
        Notif.update(c);
        Icons.apply(c);
        W.updateAll(c);
        schedule(c);
    }

    static PendingIntent pi(Context c, String action, int req, Intent extra) {
        Intent i = extra != null ? extra : new Intent();
        i.setClass(c, Ticker.class).setAction(action);
        return PendingIntent.getBroadcast(c, req, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    static void exact(Context c, long at, PendingIntent p) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        try { am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, p); }
        catch (SecurityException e) { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, p); }
    }

    static void schedule(Context c) {
        long now = System.currentTimeMillis();
        long next = Math.min(Heb.nextSunsetMillis(Store.lat(c), Store.lon(c)), Heb.nextMidnightMillis());
        next = Math.min(next, now + 3 * 3600_000L); // לפחות כל 3 שעות (זמני היום בווידג'ט)
        exact(c, next, pi(c, TICK, 1, null));

        // התזכורת הבאה לאירוע
        int rem = Store.rem(c);
        if (rem < 0) { c.getSystemService(AlarmManager.class).cancel(pi(c, REM, 2, null)); return; }
        String last = Store.prefs(c).getString("lastRem", "");
        LocalDate d0 = Heb.today();
        long best = Long.MAX_VALUE;
        Intent bi = null;
        for (int k = 0; k < 3; k++) {
            LocalDate d = d0.plusDays(k);
            for (String[] it : Store.items(c, d)) {
                if (!"ev".equals(it[0]) || it[2] == null || !it[2].matches("\\d{1,2}:\\d{2}")) continue;
                String[] p = it[2].split(":");
                ZonedDateTime t = ZonedDateTime.of(d, LocalTime.of(Integer.parseInt(p[0]), Integer.parseInt(p[1])), Heb.TZ);
                long at = t.toInstant().toEpochMilli() - rem * 60_000L;
                String key = d + " " + it[2] + " " + it[1];
                if (at <= now - 60_000L || key.equals(last) || at >= best) continue;
                best = at;
                String when = (rem == 0 ? "עכשיו" : rem >= 60 ? "בעוד שעה" : "בעוד " + rem + " דק׳") + " · " + it[2];
                bi = new Intent().putExtra("t", it[1]).putExtra("w", when).putExtra("d", d.toString()).putExtra("k", key).putExtra("id", key.hashCode());
            }
        }
        if (bi != null) exact(c, Math.max(best, now + 1000), pi(c, REM, 2, bi));
    }
}
