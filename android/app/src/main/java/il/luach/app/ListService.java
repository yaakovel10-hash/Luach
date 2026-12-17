package il.luach.app;

import android.appwidget.AppWidgetManager;
import android.content.Context;
import android.content.Intent;
import android.view.View;
import android.widget.RemoteViews;
import android.widget.RemoteViewsService;

import org.json.JSONArray;
import org.json.JSONObject;

import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;

/** שורות הרשימות בווידג'טים: רשימה, היום, זמנים ומשימות. */
public class ListService extends RemoteViewsService {
    @Override
    public RemoteViewsFactory onGetViewFactory(Intent intent) {
        return new F(getApplicationContext(), intent.getStringExtra("kind"));
    }

    static final class Row {
        String kind, title, time, dayLabel, dayNum, go, taskId, due;
        boolean today, first, done, bold;
    }

    static final class F implements RemoteViewsFactory {
        final Context c;
        final String kind;
        List<Row> rows = new ArrayList<>();

        F(Context c, String kind) { this.c = c; this.kind = kind == null ? "agenda" : kind; }

        @Override public void onCreate() {}
        @Override public void onDestroy() {}
        @Override public int getCount() { return rows.size(); }
        @Override public RemoteViews getLoadingView() { return null; }
        @Override public int getViewTypeCount() { return 3; }
        @Override public long getItemId(int p) { return p; }
        @Override public boolean hasStableIds() { return false; }

        @Override
        public void onDataSetChanged() {
            List<Row> out = new ArrayList<>();
            LocalDate today = Heb.today();
            boolean heb = Store.hebMode(c);
            switch (kind) {
                case "agenda": {
                    int open = Store.openTasks(c);
                    if (open > 0) {
                        Row r = new Row();
                        r.kind = "tasksum"; r.title = (open == 1 ? "משימה אחת" : open + " משימות") + " שעוד לא בוצעו";
                        r.time = ""; r.first = true; r.today = true; r.go = "tasks";
                        r.dayLabel = Heb.WDS[Heb.dow(today)] + "(" + Heb.plain(Store.heb(c, today)[0]) + ")";
                        r.dayNum = heb ? Heb.plain(Store.heb(c, today)[0]) : String.valueOf(today.getDayOfMonth());
                        out.add(r);
                    }
                    for (int k = 0; k < 45 && out.size() < 60; k++) {
                        LocalDate d = today.plusDays(k);
                        List<String[]> its = Store.items(c, d);
                        JSONArray ts = Store.tasks(c);
                        for (int i = 0; i < ts.length(); i++) {
                            JSONObject t = ts.optJSONObject(i);
                            if (t != null && !t.optBoolean("done") && d.toString().equals(t.optString("due"))) its.add(new String[]{"task", "☐ " + t.optString("t"), ""});
                        }
                        boolean firstOfDay = true;
                        if (k == 0 && !out.isEmpty()) firstOfDay = false;
                        for (String[] it : its) {
                            Row r = new Row();
                            r.kind = it[0]; r.title = it[1]; r.time = it[2]; r.today = k == 0; r.go = "d=" + d; r.first = firstOfDay;
                            String hd = Heb.plain(Store.heb(c, d)[0]);
                            r.dayLabel = Heb.WDS[Heb.dow(d)] + "(" + (heb ? String.valueOf(d.getDayOfMonth()) : hd) + ")";
                            r.dayNum = heb ? hd : String.valueOf(d.getDayOfMonth());
                            out.add(r);
                            firstOfDay = false;
                        }
                    }
                    break;
                }
                case "day": {
                    for (String[] it : Store.items(c, today)) {
                        Row r = new Row(); r.kind = it[0]; r.title = it[1]; r.time = it[2]; r.go = "d=" + today; out.add(r);
                    }
                    JSONArray ts = Store.tasks(c);
                    for (int i = 0; i < ts.length(); i++) {
                        JSONObject t = ts.optJSONObject(i);
                        if (t != null && !t.optBoolean("done") && today.toString().equals(t.optString("due"))) {
                            Row r = new Row(); r.kind = "task"; r.title = "☐ " + t.optString("t"); r.time = ""; r.go = "tasks"; out.add(r);
                        }
                    }
                    break;
                }
                case "zmanim": {
                    ZonedDateTime now = ZonedDateTime.now(Heb.TZ);
                    double min = now.getHour() * 60 + now.getMinute();
                    boolean marked = false;
                    for (Object[] z : Zman.list(c, today)) {
                        Row r = new Row();
                        String n = (String) z[0];
                        double t = (Double) z[1];
                        r.kind = n.startsWith("*") ? "special" : "z";
                        r.title = n.startsWith("*") ? n.substring(1) : n;
                        r.time = Heb.hm(t);
                        r.done = t < min;
                        if (!marked && t >= min) { r.bold = true; marked = true; }
                        r.go = "zmanim";
                        out.add(r);
                    }
                    break;
                }
                default: { // tasks
                    JSONArray ts = Store.tasks(c);
                    for (int pass = 0; pass < 2; pass++) for (int i = 0; i < ts.length(); i++) {
                        JSONObject t = ts.optJSONObject(i);
                        if (t == null || t.optBoolean("done") != (pass == 1)) continue;
                        if (pass == 1 && out.size() > 40) break;
                        Row r = new Row(); r.kind = "task"; r.title = t.optString("t"); r.taskId = t.optString("id"); r.done = t.optBoolean("done");
                        String due = t.optString("due");
                        if (!due.isEmpty()) {
                            try {
                                LocalDate d = LocalDate.parse(due);
                                r.due = (d.equals(today) ? "היום" : d.equals(today.plusDays(1)) ? "מחר" : d.getDayOfMonth() + " ב" + Heb.GM[d.getMonthValue() - 1]) + " · " + Store.heb(c, d)[0] + " " + Store.heb(c, d)[1];
                                r.bold = d.isBefore(today);
                            } catch (Exception ignored) {}
                        }
                        out.add(r);
                    }
                    break;
                }
            }
            rows = out;
        }

        @Override
        public RemoteViews getViewAt(int p) {
            if (p >= rows.size()) return null;
            Row r = rows.get(p);
            RemoteViews v;
            if ("agenda".equals(kind)) {
                v = new RemoteViews(c.getPackageName(), R.layout.row_agenda);
                v.setTextViewText(R.id.dl, r.first ? r.dayLabel : "");
                v.setTextViewText(R.id.dn, r.first ? r.dayNum : "");
                v.setTextColor(R.id.dn, r.today ? 0xFF19A9F0 : 0xFFFDFDFF);
                v.setInt(R.id.dn, "setBackgroundResource", r.first && r.today ? R.drawable.w_today : 0);
                v.setTextViewText(R.id.t, r.title);
                v.setTextViewText(R.id.tm, r.time == null ? "" : r.time);
                if ("tasksum".equals(r.kind)) {
                    W.tint(v, R.id.chip, 0xFF2A2B31);
                    v.setTextViewText(R.id.t, "✓ " + r.title);
                } else W.tint(v, R.id.chip, Store.color(r.kind));
                v.setOnClickFillInIntent(R.id.chip, new Intent().putExtra("go", r.go));
            } else if ("tasks".equals(kind)) {
                v = new RemoteViews(c.getPackageName(), R.layout.row_task);
                v.setTextViewText(R.id.t, r.title);
                v.setTextColor(R.id.t, r.done ? 0xFF98999E : 0xFFFDFDFF);
                v.setImageViewResource(R.id.cki, r.done ? R.drawable.w_checked : R.drawable.w_check);
                if (r.due != null) { v.setViewVisibility(R.id.due, View.VISIBLE); v.setTextViewText(R.id.due, r.due); v.setTextColor(R.id.due, r.bold && !r.done ? 0xFFFC6C64 : 0xFF98999E); }
                else v.setViewVisibility(R.id.due, View.GONE);
                v.setOnClickFillInIntent(R.id.ck, new Intent().putExtra("id", r.taskId));
                v.setOnClickFillInIntent(R.id.body, new Intent().putExtra("id", r.taskId));
            } else {
                v = new RemoteViews(c.getPackageName(), R.layout.row_line);
                v.setTextViewText(R.id.t, r.title);
                v.setTextViewText(R.id.tm, r.time == null ? "" : r.time);
                if ("zmanim".equals(kind)) {
                    boolean sp = "special".equals(r.kind);
                    v.setViewVisibility(R.id.bar, sp || r.bold ? View.VISIBLE : View.INVISIBLE);
                    v.setInt(R.id.bar, "setBackgroundColor", sp ? 0xFFFC6C64 : 0xFF19A9F0);
                    int col = r.bold ? 0xFF19A9F0 : r.done ? 0xFF6E6F74 : 0xFFFDFDFF;
                    v.setTextColor(R.id.t, col);
                    v.setTextColor(R.id.tm, col);
                } else {
                    v.setViewVisibility(R.id.bar, View.VISIBLE);
                    v.setInt(R.id.bar, "setBackgroundColor", Store.color(r.kind));
                }
                v.setOnClickFillInIntent(R.id.row, new Intent().putExtra("go", r.go));
            }
            return v;
        }
    }
}
