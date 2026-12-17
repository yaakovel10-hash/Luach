package il.luach.app;

import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.IBinder;

/** שירות קטן שמחזיק את ההתראה הקבועה עם התאריך העברי. */
public class DateService extends Service {
    static void start(Context c) {
        try { c.startForegroundService(new Intent(c, DateService.class)); } catch (Exception e) { Notif.update(c); }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        try {
            if (Build.VERSION.SDK_INT >= 34) startForeground(Notif.ID, Notif.persistent(this), ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
            else startForeground(Notif.ID, Notif.persistent(this));
        } catch (Exception e) {
            Notif.update(this);
        }
        return START_STICKY;
    }

    @Override
    public IBinder onBind(Intent intent) { return null; }
}
