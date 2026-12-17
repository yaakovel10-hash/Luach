package il.luach.app;

import android.content.Context;

import org.json.JSONObject;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** זמני היום לווידג'ט, לפי הזמנים שנבחרו באפליקציה. */
final class Zman {
    private Zman() {}

    /** כל פריט: {שם, דקות מחצות} ; פריט מיוחד (שבת/חג/צום) מסומן בכוכבית בתחילת השם */
    static List<Object[]> list(Context c, LocalDate d) {
        double lat = Store.lat(c), lon = Store.lon(c);
        Heb.Sun z = Heb.Sun.of(d, lat, lon);
        double sr = z.at(.833, true), ss = z.at(.833, false), h = (ss - sr) / 12;
        double a72 = sr - 72, t72 = ss + 72, h72 = (t72 - a72) / 12;
        List<Object[]> out = new ArrayList<>();

        // שבת, חג וצום
        JSONObject td = Store.day(c, d), tm = Store.day(c, d.plusDays(1));
        boolean restToday = td != null ? td.optInt("r") == 1 : Heb.dow(d) == 6;
        boolean restTom = tm != null ? tm.optInt("r") == 1 : Heb.dow(d) == 5;
        String city = Store.city(c);
        int cm = "ירושלים".equals(city) ? 40 : "חיפה".equals(city) ? 30 : 20;
        String nameTom = Heb.dow(d.plusDays(1)) == 6 && (tm == null || tm.optInt("yt") == 0) ? "שבת" : "החג";
        String nameToday = Heb.dow(d) == 6 && (td == null || td.optInt("yt") == 0) ? "שבת" : "החג";
        if (restTom && !restToday) out.add(new Object[]{"*הדלקת נרות · כניסת " + nameTom, ss - cm});
        if (restToday && restTom) out.add(new Object[]{"*הדלקת נרות (לא לפני)", z.at(8.5, false)});
        if (restToday && !restTom) {
            out.add(new Object[]{"*יציאת " + nameToday, z.at(8.5, false)});
            out.add(new Object[]{"*יציאה · רבנו תם", t72});
        }
        String fs = td == null ? "" : td.optString("fs");
        String fsTom = tm == null ? "" : tm.optString("fs");
        if ("תשעה באב".equals(fsTom)) out.add(new Object[]{"*כניסת הצום", ss});
        if (!fs.isEmpty()) {
            if (!"תשעה באב".equals(fs) && !"יום כיפור".equals(fs)) out.add(new Object[]{"*תחילת הצום", z.at(16.1, true)});
            out.add(new Object[]{"*סוף הצום", z.at(6.45, false)});
        }

        for (String k : Store.zsel(c)) {
            switch (k) {
                case "alot": out.add(new Object[]{"עלות השחר", z.at(16.1, true)}); break;
                case "alot72": out.add(new Object[]{"עלות השחר 72", a72}); break;
                case "misheyakir": out.add(new Object[]{"משיכיר", z.at(11.5, true)}); break;
                case "netz": out.add(new Object[]{"נץ החמה", sr}); break;
                case "shma_mga": out.add(new Object[]{"סוף ק״ש מג״א", a72 + 3 * h72}); break;
                case "shma": out.add(new Object[]{"סוף ק״ש גר״א", sr + 3 * h}); break;
                case "tfila_mga": out.add(new Object[]{"סוף תפילה מג״א", a72 + 4 * h72}); break;
                case "tfila": out.add(new Object[]{"סוף תפילה גר״א", sr + 4 * h}); break;
                case "chatzot": out.add(new Object[]{"חצות", z.noon()}); break;
                case "mg": out.add(new Object[]{"מנחה גדולה", sr + 6.5 * h}); break;
                case "mk": out.add(new Object[]{"מנחה קטנה", sr + 9.5 * h}); break;
                case "plag": out.add(new Object[]{"פלג המנחה", sr + 10.75 * h}); break;
                case "shkia": out.add(new Object[]{"שקיעה", ss}); break;
                case "tzeit": out.add(new Object[]{"צאת הכוכבים", z.at(8.5, false)}); break;
                case "tzeit72": out.add(new Object[]{"צאת הכוכבים 72", t72}); break;
                default: break;
            }
        }
        out.sort((x, y) -> Double.compare((Double) x[1], (Double) y[1]));
        return out;
    }
}
