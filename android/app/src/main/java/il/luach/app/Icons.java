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
            int day = (Integer) Heb.hebOf(d)[0];
            int cur = Store.prefs(c).getInt("icon", 1);
            if (day == cur) return;
            PackageManager pm = c.getPackageManager();
            pm.setComponentEnabledSetting(new ComponentName(c, c.getPackageName() + ".D" + day), PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP);
            pm.setComponentEnabledSetting(new ComponentName(c, c.getPackageName() + ".D" + cur), PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP);
            Store.prefs(c).edit().putInt("icon", day).apply();
        } catch (Exception ignored) {}
    }
}
