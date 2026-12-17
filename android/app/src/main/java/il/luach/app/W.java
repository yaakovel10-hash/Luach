package il.luach.app;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.net.Uri;
import android.os.Build;
import android.view.View;
import android.widget.RemoteViews;

import org.json.JSONObject;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

/** כל הווידג'טים. */
public final class W {
    private W() {}

    public static class Agenda extends AppWidgetProvider { @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) { for (int id : ids) build(c, m, "agenda", id); } }
    public static class Month extends AppWidgetProvider { @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) { for (int id : ids) build(c, m, "month", id); } }
    public static class Week extends AppWidgetProvider { @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) { for (int id : ids) build(c, m, "week", id); } }
    public static class Day extends AppWidgetProvider { @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) { for (int id : ids) build(c, m, "day", id); } }
    public static class Zmanim extends AppWidgetProvider { @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) { for (int id : ids) build(c, m, "zmanim", id); } }
    public static class Count extends AppWidgetProvider {
        @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) { for (int id : ids) build(c, m, "count", id); }
        @Override public void onDeleted(Context c, int[] ids) { for (int id : ids) Store.prefs(c).edit().remove("cd_" + id).apply(); }
    }
    public static class Tasks extends AppWidgetProvider {
        static final String TOGGLE = "il.luach.TOGGLE";
        @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) { for (int id : ids) build(c, m, "tasks", id); }
        @Override public void onReceive(Context c, Intent i) {
            if (TOGGLE.equals(i.getAction())) {
                String id = i.getStringExtra("id");
                if (id != null) { Store.toggle(c, id); updateAll(c); Notif.update(c); }
                return;
            }
            super.onReceive(c, i);
        }
    }

    static final Class<?>[] ALL = {Agenda.class, Month.class, Week.class, Day.class, Zmanim.class, Count.class, Tasks.class};
    static final String[] KIND = {"agenda", "month", "week", "day", "zmanim", "count", "tasks"};

    static void updateAll(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        for (int k = 0; k < ALL.length; k++) {
            int[] ids = m.getAppWidgetIds(new ComponentName(c, ALL[k]));
            for (int id : ids) {
                try { build(c, m, KIND[k], id); } catch (Exception ignored) {}
            }
            if (ids.length > 0) m.notifyAppWidgetViewDataChanged(ids, R.id.list);
        }
    }

    static PendingIntent go(Context c, String go, int req) { return Notif.open(c, go, req); }

    static void tint(RemoteViews v, int id, int color) {
        if (Build.VERSION.SDK_INT >= 31) v.setColorStateList(id, "setBackgroundTintList", ColorStateList.valueOf(color));
        else v.setInt(id, "setBackgroundColor", color);
    }

    static void list(Context c, RemoteViews v, String kind, int id, String tmplGo) {
        Intent si = new Intent(c, ListService.class).putExtra("kind", kind).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id);
        si.setData(Uri.parse("luach://" + kind + "/" + id));
        v.setRemoteAdapter(R.id.list, si);
        v.setEmptyView(R.id.list, R.id.empty);
        if ("tasks".equals(kind)) {
            Intent t = new Intent(c, Tasks.class).setAction(Tasks.TOGGLE);
            v.setPendingIntentTemplate(R.id.list, PendingIntent.getBroadcast(c, 7000 + id, t, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_MUTABLE));
        } else {
            Intent t = new Intent(c, MainActivity.class).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            v.setPendingIntentTemplate(R.id.list, PendingIntent.getActivity(c, 8000 + id, t, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_MUTABLE));
        }
    }

    static String dLabel(Context c, LocalDate d) {
        String[] h = Store.heb(c, d);
        return d.getDayOfMonth() + " ב" + Heb.GM[d.getMonthValue() - 1] + " · " + h[0] + " " + h[1];
    }

    static void build(Context c, AppWidgetManager m, String kind, int id) {
        LocalDate today = Heb.today();
        String[] th = Store.heb(c, today);
        boolean heb = Store.hebMode(c);
        RemoteViews v;
        switch (kind) {
            case "agenda": {
                v = new RemoteViews(c.getPackageName(), R.layout.w_list);
                v.setTextViewText(R.id.title, heb ? th[1] + " (" + Heb.GM[today.getMonthValue() - 1] + ")" : Heb.GM[today.getMonthValue() - 1] + " (" + th[1] + ")");
                v.setOnClickPendingIntent(R.id.add, go(c, "add=" + today, 10));
                v.setOnClickPendingIntent(R.id.title, go(c, null, 11));
                v.setTextViewText(R.id.empty, "אין אירועים קרובים");
                list(c, v, "agenda", id, null);
                break;
            }
            case "zmanim": {
                v = new RemoteViews(c.getPackageName(), R.layout.w_list);
                v.setTextViewText(R.id.title, "זמני היום · " + Store.city(c));
                v.setViewVisibility(R.id.add, View.GONE);
                v.setOnClickPendingIntent(R.id.title, go(c, "zmanim", 12));
                v.setTextViewText(R.id.empty, "");
                list(c, v, "zmanim", id, null);
                break;
            }
            case "tasks": {
                v = new RemoteViews(c.getPackageName(), R.layout.w_list);
                int n = Store.openTasks(c);
                v.setTextViewText(R.id.title, n == 0 ? "משימות" : n == 1 ? "משימה אחת פתוחה" : n + " משימות פתוחות");
                v.setOnClickPendingIntent(R.id.add, go(c, "tasknew", 13));
                v.setOnClickPendingIntent(R.id.title, go(c, "tasks", 14));
                v.setTextViewText(R.id.empty, "אין משימות פתוחות 🎉");
                list(c, v, "tasks", id, null);
                break;
            }
            case "day": {
                v = new RemoteViews(c.getPackageName(), R.layout.w_day);
                LocalDate hd = Heb.hebDayNow(Store.lat(c), Store.lon(c));
                String[] h = Store.heb(c, today);
                int w = Heb.dow(today);
                if (heb) {
                    v.setTextViewText(R.id.big, h[0]);
                    v.setTextViewText(R.id.l1, (w == 6 ? "שבת" : Heb.WD[w]) + " · " + h[1]);
                    v.setTextViewText(R.id.l2, today.getDayOfMonth() + " ב" + Heb.GM[today.getMonthValue() - 1] + (hd.equals(today) ? "" : " · הערב " + Store.heb(c, hd)[0]));
                } else {
                    v.setTextViewText(R.id.big, String.valueOf(today.getDayOfMonth()));
                    v.setTextViewText(R.id.l1, (w == 6 ? "שבת" : Heb.WD[w]) + " · " + Heb.GM[today.getMonthValue() - 1]);
                    v.setTextViewText(R.id.l2, h[0] + " " + h[1] + " " + h[2]);
                }
                v.setOnClickPendingIntent(R.id.add, go(c, "add=" + today, 15));
                v.setOnClickPendingIntent(R.id.big, go(c, "d=" + today, 16));
                v.setTextViewText(R.id.empty, "אין אירועים היום");
                list(c, v, "day", id, null);
                break;
            }
            case "count": {
                v = new RemoteViews(c.getPackageName(), R.layout.w_count);
                String cfg = Store.prefs(c).getString("cd_" + id, null);
                try {
                    JSONObject o = new JSONObject(cfg == null ? "{}" : cfg);
                    String name = o.optString("n", "");
                    if (name.isEmpty() || !o.has("d")) {
                        v.setTextViewText(R.id.name, "ספירה לאחור");
                        v.setTextViewText(R.id.num, "?");
                        v.setTextViewText(R.id.unit, "לחיצה לבחירת אירוע");
                        v.setTextViewText(R.id.date, "");
                        Intent ci = new Intent(c, CountdownConfig.class).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                        v.setOnClickPendingIntent(R.id.root, PendingIntent.getActivity(c, 9000 + id, ci, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
                    } else {
                        LocalDate d = LocalDate.parse(o.getString("d"));
                        long n = ChronoUnit.DAYS.between(today, d);
                        v.setTextViewText(R.id.name, name);
                        v.setTextViewText(R.id.num, n == 0 ? "היום!" : String.valueOf(Math.abs(n)));
                        v.setTextViewText(R.id.unit, n == 0 ? "" : n > 0 ? (n == 1 ? "יום אחד נשאר" : "ימים נשארו") : (n == -1 ? "עבר אתמול" : "ימים שעברו"));
                        v.setTextViewText(R.id.date, dLabel(c, d));
                        Intent ci = new Intent(c, CountdownConfig.class).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                        v.setOnClickPendingIntent(R.id.root, PendingIntent.getActivity(c, 9000 + id, ci, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
                    }
                } catch (Exception e) { v.setTextViewText(R.id.name, "ספירה לאחור"); }
                break;
            }
            case "week": {
                v = new RemoteViews(c.getPackageName(), R.layout.w_week);
                LocalDate s = today.minusDays(Heb.dow(today));
                v.setTextViewText(R.id.title, heb ? th[1] + " · " + Heb.GM[today.getMonthValue() - 1] : Heb.GM[today.getMonthValue() - 1] + " · " + th[1]);
                v.setOnClickPendingIntent(R.id.add, go(c, "add=" + today, 17));
                for (int k = 0; k < 7; k++) {
                    LocalDate d = s.plusDays(k);
                    String[] h = Store.heb(c, d);
                    int wc = id(c, "wc" + k), wh = id(c, "wh" + k), wb = id(c, "wb" + k), ws = id(c, "ws" + k);
                    v.setTextViewText(wh, Heb.WDS[k]);
                    v.setTextViewText(wb, heb ? Heb.plain(h[0]) : String.valueOf(d.getDayOfMonth()));
                    v.setTextViewText(ws, heb ? String.valueOf(d.getDayOfMonth()) : Heb.plain(h[0]));
                    int col = d.equals(today) ? 0xFF19A9F0 : k == 6 ? 0xFFFC6C64 : 0xFFFDFDFF;
                    v.setTextColor(wb, col);
                    v.setInt(wc, "setBackgroundResource", d.equals(today) ? R.drawable.w_tile_today : R.drawable.w_tile);
                    List<String[]> its = Store.items(c, d);
                    for (int j = 0; j < 5; j++) {
                        int iid = id(c, "w" + k + "i" + j);
                        if (j < its.size()) {
                            String[] it = its.get(j);
                            v.setViewVisibility(iid, View.VISIBLE);
                            v.setTextViewText(iid, (it[2].isEmpty() ? "" : it[2] + " ") + it[1]);
                            v.setInt(iid, "setBackgroundColor", Store.color(it[0]));
                        } else v.setViewVisibility(iid, View.GONE);
                    }
                    v.setOnClickPendingIntent(wc, go(c, "d=" + d, 200 + k));
                }
                break;
            }
            default: { // month
                v = new RemoteViews(c.getPackageName(), R.layout.w_month);
                LocalDate first;
                int len;
                String title;
                if (heb) {
                    Object[] h = Heb.hebOf(today);
                    first = today.minusDays((Integer) h[0] - 1);
                    LocalDate x = first.plusDays(28);
                    while ((Integer) Heb.hebOf(x)[0] != 1) x = x.plusDays(1);
                    len = (int) ChronoUnit.DAYS.between(first, x);
                    title = th[1] + " " + th[2];
                } else {
                    first = today.withDayOfMonth(1);
                    len = today.lengthOfMonth();
                    title = Heb.GM[today.getMonthValue() - 1] + " " + today.getYear();
                }
                v.setTextViewText(R.id.title, title);
                v.setOnClickPendingIntent(R.id.add, go(c, "add=" + today, 18));
                v.setOnClickPendingIntent(R.id.title, go(c, "d=" + today, 19));
                LocalDate s = first.minusDays(Heb.dow(first));
                int cells = Heb.dow(first) + len;
                int rows = (cells + 6) / 7;
                for (int r = 0; r < 6; r++) v.setViewVisibility(id(c, "r" + r), r < rows ? View.VISIBLE : View.GONE);
                for (int i = 0; i < 42; i++) {
                    LocalDate d = s.plusDays(i);
                    boolean in = !d.isBefore(first) && d.isBefore(first.plusDays(len));
                    String[] h = Store.heb(c, d);
                    int b = id(c, "b" + i), sm = id(c, "s" + i), e = id(c, "e" + i), cell = id(c, "c" + i);
                    v.setTextViewText(b, heb ? Heb.plain(h[0]) : String.valueOf(d.getDayOfMonth()));
                    v.setTextViewText(sm, heb ? String.valueOf(d.getDayOfMonth()) : Heb.plain(h[0]));
                    int big = d.equals(today) ? 0xFF19A9F0 : !in ? 0x22FFFFFF : Heb.dow(d) == 6 ? 0x66FFFFFF : 0x4DFFFFFF;
                    v.setTextColor(b, big);
                    v.setTextColor(sm, d.equals(today) ? 0xFF19A9F0 : in ? (Heb.dow(d) == 6 ? 0xFFFC6C64 : 0xFFFDFDFF) : 0x44FFFFFF);
                    v.setInt(cell, "setBackgroundResource", !in ? R.drawable.w_tile_out : d.equals(today) ? R.drawable.w_tile_today : R.drawable.w_tile);
                    List<String[]> its = Store.items(c, d);
                    if (!its.isEmpty() && in) {
                        v.setViewVisibility(e, View.VISIBLE);
                        v.setTextViewText(e, its.get(0)[1]);
                        v.setInt(e, "setBackgroundColor", Store.color(its.get(0)[0]));
                    } else v.setViewVisibility(e, View.GONE);
                    v.setOnClickPendingIntent(cell, go(c, "d=" + d, 300 + i));
                }
                break;
            }
        }
        m.updateAppWidget(id, v);
    }

    static int id(Context c, String name) { return c.getResources().getIdentifier(name, "id", c.getPackageName()); }
}
