package il.luach.app;

import android.content.ComponentName;
import android.content.Context;
import android.content.pm.PackageManager;

import java.time.LocalDate;

/** אייקון האפליקציה מתחלף לפי התאריך העברי (30 אייקונים, מתחלפים בשקיעה). */
final class Icons {
    private Icons() {}

    static void apply(Context c) {
        if (!Store.data(c).optBoolean("dynIcon", true)) return;
        if (MainActivity.visible) return; // מחליפים רק כשהאפליקציה ברקע, כדי לא לסגור אותה באמצע
        try {
            LocalDate d = Heb.hebDayNow(Store.lat(c), Store.lon(c));
            String key;
            if ("greg".equals(Store.data(c).optString("iconMode", "heb"))) {
                LocalDate t = Heb.today();
                key = "g" + Heb.dow(t) + "_" + t.getDayOfMonth();
            } else {
                int day = (Integer) Heb.hebOf(d)[0];
                key = Heb.dow(d) + "_" + Math.min(day, 30);
            }
            String cur = Store.prefs(c).getString("iconKey", "0_1");
            if (key.equals(cur)) return;
            PackageManager pm = c.getPackageManager();
            pm.setComponentEnabledSetting(new ComponentName(c, c.getPackageName() + ".I" + key), PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP);
            pm.setComponentEnabledSetting(new ComponentName(c, c.getPackageName() + ".I" + cur), PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP);
            Store.prefs(c).edit().putString("iconKey", key).apply();
        } catch (Exception ignored) {}
    }
}
