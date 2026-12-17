package il.luach.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.Icon;

import java.time.LocalDate;

/** ההתראה הקבועה עם התאריך העברי, והתזכורות לאירועים. */
final class Notif {
    static final int ID = 1;
    static final String CH_DATE = "date", CH_REM = "rem";

    private Notif() {}

    static void channels(Context c) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        NotificationChannel d = new NotificationChannel(CH_DATE, "התאריך העברי", NotificationManager.IMPORTANCE_LOW);
        d.setShowBadge(false);
        d.setSound(null, null);
        d.enableVibration(false);
        nm.createNotificationChannel(d);
        NotificationChannel r = new NotificationChannel(CH_REM, "תזכורות לאירועים", NotificationManager.IMPORTANCE_HIGH);
        nm.createNotificationChannel(r);
    }

    static PendingIntent open(Context c, String go, int req) {
        Intent i = new Intent(c, MainActivity.class).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        if (go != null) i.putExtra("go", go);
        return PendingIntent.getActivity(c, req, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    static Notification persistent(Context c) {
        channels(c);
        LocalDate hd = Heb.hebDayNow(Store.lat(c), Store.lon(c));
        LocalDate today = Heb.today();
        String[] h = Store.heb(c, hd);
        boolean night = !hd.equals(today);
        int w = Heb.dow(today);
        String when = night ? "ליל " + (Heb.dow(hd) == 6 ? "שבת" : Heb.WD[Heb.dow(hd)].replace("יום ", "")) : (w == 6 ? "שבת" : Heb.WD[w]);
        StringBuilder sub = new StringBuilder(when).append(" · ").append(h[2]).append(" · ").append(today.getDayOfMonth()).append(" ב").append(Heb.GM[today.getMonthValue() - 1]);
        for (String[] it : Store.items(c, hd)) if (!"ev".equals(it[0]) && !"bday".equals(it[0]) && !"task".equals(it[0])) { sub.append(" · ").append(it[1]); break; }
        int open = Store.openTasks(c);
        Notification.Builder b = new Notification.Builder(c, CH_DATE)
                .setSmallIcon(Icon.createWithBitmap(badge(Heb.plain(h[0]), Heb.plain(h[1]))))
                .setContentTitle(h[0] + " " + h[1])
                .setContentText(sub.toString())
                .setOngoing(true)
                .setShowWhen(false)
                .setOnlyAlertOnce(true)
                .setCategory(Notification.CATEGORY_STATUS)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setContentIntent(open(c, null, 1))
                .setDeleteIntent(PendingIntent.getBroadcast(c, 9, new Intent(c, Ticker.class).setAction(Ticker.REPOST), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
        if (open > 0) b.setSubText(open == 1 ? "משימה אחת פתוחה" : open + " משימות פתוחות");
        return b.build();
    }

    /** הסמל בשורה העליונה: היום בגדול, ומתחתיו החודש */
    static Bitmap badge(String day, String month) {
        int S = 96;
        Bitmap bm = Bitmap.createBitmap(S, S, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(bm);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(0xFFFFFFFF);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTypeface(Typeface.create("sans-serif-black", Typeface.BOLD));
        p.setStyle(Paint.Style.FILL_AND_STROKE);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setStrokeWidth(5f);
        p.setTextSize(70);
        float w = p.measureText(day);
        cv.save();
        if (w > S - 2) { cv.scale((S - 2) / w, 1, S / 2f, 0); }
        cv.drawText(day, S / 2f, 60, p);
        cv.restore();
        p.setTextSize(36);
        p.setStrokeWidth(3.5f);
        float mw = p.measureText(month);
        cv.save();
        cv.scale(Math.min((float) S / mw, 1.6f), 1, S / 2f, 0);
        cv.drawText(month, S / 2f, 93, p);
        cv.restore();
        return bm;
    }

    static void update(Context c) {
        try {
            c.getSystemService(NotificationManager.class).notify(ID, persistent(c));
        } catch (Exception ignored) {}
    }

    static void reminder(Context c, String title, String when, String iso, int id) {
        channels(c);
        Notification n = new Notification.Builder(c, CH_REM)
                .setSmallIcon(Icon.createWithResource(c, R.drawable.ic_stat))
                .setContentTitle(title)
                .setContentText(when)
                .setAutoCancel(true)
                .setCategory(Notification.CATEGORY_EVENT)
                .setContentIntent(open(c, "d=" + iso, 100 + id % 1000))
                .build();
        try { c.getSystemService(NotificationManager.class).notify(1000 + id % 100000, n); } catch (Exception ignored) {}
    }
}
