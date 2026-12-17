package il.luach.app;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** הנתונים שהאתר שולח לאפליקציה (ימים, אירועים, משימות, הגדרות), שמורים בטלפון. */
final class Store {
    private static JSONObject cache;
    private static Map<String, JSONObject> days;

    private Store() {}

    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("luach", Context.MODE_PRIVATE); }

    static synchronized void save(Context c, String json) {
        try {
            JSONObject o = new JSONObject(json);
            // משימות שסומנו בווידג'ט ועוד לא הגיעו לאתר: לשמור את הסימון המקומי
            JSONArray ops = new JSONArray(prefs(c).getString("ops", "[]"));
            if (ops.length() > 0) {
                JSONArray ts = o.optJSONArray("tasks");
                if (ts != null) for (int i = 0; i < ts.length(); i++) {
                    JSONObject t = ts.getJSONObject(i);
                    for (int j = 0; j < ops.length(); j++) {
                        JSONObject op = ops.getJSONObject(j);
                        if (op.optString("id").equals(t.optString("id"))) t.put("done", op.optBoolean("done"));
                    }
                }
            }
            prefs(c).edit().putString("data", o.toString()).apply();
            cache = o;
            days = null;
        } catch (Exception ignored) {}
    }

    static synchronized JSONObject data(Context c) {
        if (cache == null) {
            try { cache = new JSONObject(prefs(c).getString("data", "{}")); } catch (Exception e) { cache = new JSONObject(); }
        }
        return cache;
    }

    static synchronized JSONObject day(Context c, LocalDate d) {
        if (days == null) {
            days = new HashMap<>();
            JSONArray a = data(c).optJSONArray("days");
            if (a != null) for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.optJSONObject(i);
                if (o != null) days.put(o.optString("g"), o);
            }
        }
        return days.get(d.toString());
    }

    /** פריטי היום: כל פריט [סוג, כותרת, שעה] */
    static List<String[]> items(Context c, LocalDate d) {
        List<String[]> out = new ArrayList<>();
        JSONObject o = day(c, d);
        if (o == null) return out;
        JSONArray it = o.optJSONArray("it");
        if (it == null) return out;
        for (int i = 0; i < it.length(); i++) {
            JSONArray x = it.optJSONArray(i);
            if (x != null) out.add(new String[]{x.optString(0), x.optString(1), x.optString(2)});
        }
        return out;
    }

    static boolean hebMode(Context c) { return !"greg".equals(data(c).optString("mode", "heb")); }

    static double lat(Context c) { JSONObject o = data(c).optJSONObject("city"); return o == null ? 31.778 : o.optDouble("lat", 31.778); }
    static double lon(Context c) { JSONObject o = data(c).optJSONObject("city"); return o == null ? 35.235 : o.optDouble("lon", 35.235); }
    static String city(Context c) { JSONObject o = data(c).optJSONObject("city"); return o == null ? "ירושלים" : o.optString("n", "ירושלים"); }
    static int rem(Context c) { return data(c).optInt("rem", 10); }

    static List<String> zsel(Context c) {
        List<String> l = new ArrayList<>();
        JSONArray a = data(c).optJSONArray("zsel");
        if (a == null) { for (String s : new String[]{"netz", "shma", "tfila", "chatzot", "shkia", "tzeit"}) l.add(s); return l; }
        for (int i = 0; i < a.length(); i++) l.add(a.optString(i));
        return l;
    }

    /** [יום, חודש, שנה] בעברית לתאריך הלועזי. קודם מהאתר, ואם אין אז חישוב בטלפון. */
    static String[] heb(Context c, LocalDate d) {
        JSONObject o = day(c, d);
        if (o != null && o.has("hd")) return new String[]{o.optString("hd"), o.optString("hm"), o.optString("hy")};
        Object[] h = Heb.hebOf(d);
        return new String[]{Heb.gemQ((Integer) h[0]), (String) h[1], Heb.gemQ((Integer) h[2] % 1000)};
    }

    static JSONArray tasks(Context c) {
        JSONArray a = data(c).optJSONArray("tasks");
        return a == null ? new JSONArray() : a;
    }

    static int openTasks(Context c) {
        JSONArray a = tasks(c);
        int n = 0;
        for (int i = 0; i < a.length(); i++) { JSONObject t = a.optJSONObject(i); if (t != null && !t.optBoolean("done")) n++; }
        return n;
    }

    /** סימון משימה מהווידג'ט: מעדכן מקומית ושומר פעולה שהאתר יסנכרן לגוגל. */
    static synchronized void toggle(Context c, String id) {
        try {
            JSONObject d = data(c);
            JSONArray a = tasks(c);
            boolean v = false;
            for (int i = 0; i < a.length(); i++) {
                JSONObject t = a.getJSONObject(i);
                if (t.optString("id").equals(id)) { v = !t.optBoolean("done"); t.put("done", v); }
            }
            JSONArray ops = new JSONArray(prefs(c).getString("ops", "[]"));
            JSONArray n = new JSONArray();
            for (int i = 0; i < ops.length(); i++) if (!ops.getJSONObject(i).optString("id").equals(id)) n.put(ops.get(i));
            n.put(new JSONObject().put("id", id).put("done", v));
            prefs(c).edit().putString("ops", n.toString()).putString("data", d.toString()).apply();
        } catch (Exception ignored) {}
    }

    static synchronized String takeOps(Context c) {
        String s = prefs(c).getString("ops", "[]");
        prefs(c).edit().putString("ops", "[]").apply();
        return s;
    }

    static int color(String kind) {
        switch (kind == null ? "" : kind) {
            case "hol": return 0xFFA9303F;
            case "fast": return 0xFF5B6170;
            case "rc": return 0xFF3C5A7A;
            case "bday": return 0xFF93600F;
            case "minor": return 0xFF2E6E8E;
            case "task": return 0xFF19A9F0;
            default: return 0xFF1170A0;
        }
    }
}
