package il.luach.app;

import android.icu.util.HebrewCalendar;
import android.icu.util.TimeZone;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;

/** תאריך עברי, גימטריה, שקיעה וזמני היום. */
final class Heb {
    static final ZoneId TZ = ZoneId.of("Asia/Jerusalem");
    static final String[] WD = {"יום א׳", "יום ב׳", "יום ג׳", "יום ד׳", "יום ה׳", "יום ו׳", "שבת"};
    static final String[] WDS = {"א׳", "ב׳", "ג׳", "ד׳", "ה׳", "ו׳", "ש׳"};
    static final String[] GM = {"ינואר", "פברואר", "מרץ", "אפריל", "מאי", "יוני", "יולי", "אוגוסט", "ספטמבר", "אוקטובר", "נובמבר", "דצמבר"};

    private Heb() {}

    static LocalDate today() { return LocalDate.now(TZ); }

    /** יום בשבוע: 0 = ראשון ... 6 = שבת */
    static int dow(LocalDate d) { return d.getDayOfWeek().getValue() % 7; }

    static String iso(LocalDate d) { return d.toString(); }

    static String gem(int n) {
        if (n == 15) return "טו";
        if (n == 16) return "טז";
        int[] v = {400, 300, 200, 100, 90, 80, 70, 60, 50, 40, 30, 20, 10, 9, 8, 7, 6, 5, 4, 3, 2, 1};
        String[] c = {"ת", "ש", "ר", "ק", "צ", "פ", "ע", "ס", "נ", "מ", "ל", "כ", "י", "ט", "ח", "ז", "ו", "ה", "ד", "ג", "ב", "א"};
        StringBuilder s = new StringBuilder();
        n %= 1000;
        if (n % 100 == 15 || n % 100 == 16) {
            int h = n - n % 100;
            return gem(h) + (n % 100 == 15 ? "טו" : "טז");
        }
        for (int i = 0; i < v.length; i++) while (n >= v[i]) { s.append(c[i]); n -= v[i]; }
        return s.toString();
    }

    /** גימטריה עם גרש או גרשיים: כ״ז, ה׳ */
    static String gemQ(int n) {
        String s = gem(n);
        if (s.length() > 1) return s.substring(0, s.length() - 1) + "״" + s.substring(s.length() - 1);
        return s + "׳";
    }

    static String plain(String s) { return s == null ? "" : s.replace("״", "").replace("׳", "").replace("\"", "").replace("'", ""); }

    /** [יום, חודש (שם), שנה] לתאריך הלועזי, לפי לוח ICU */
    static Object[] hebOf(LocalDate d) {
        HebrewCalendar c = new HebrewCalendar(TimeZone.getTimeZone("Asia/Jerusalem"));
        c.clear();
        java.util.Calendar g = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("Asia/Jerusalem"));
        g.clear();
        g.set(d.getYear(), d.getMonthValue() - 1, d.getDayOfMonth(), 12, 0, 0);
        c.setTimeInMillis(g.getTimeInMillis());
        int day = c.get(HebrewCalendar.DAY_OF_MONTH), m = c.get(HebrewCalendar.MONTH), y = c.get(HebrewCalendar.EXTENDED_YEAR);
        return new Object[]{day, monthName(m, y), y, m};
    }

    static boolean leap(int y) { return ((7 * y + 1) % 19) < 7; }

    static String monthName(int m, int y) {
        switch (m) {
            case 0: return "תשרי";
            case 1: return "חשון";
            case 2: return "כסלו";
            case 3: return "טבת";
            case 4: return "שבט";
            case 5: return "אדר א׳";
            case 6: return leap(y) ? "אדר ב׳" : "אדר";
            case 7: return "ניסן";
            case 8: return "אייר";
            case 9: return "סיון";
            case 10: return "תמוז";
            case 11: return "אב";
            default: return "אלול";
        }
    }

    /** התאריך הלועזי שהתאריך העברי שלו בתוקף עכשיו (אחרי השקיעה: מחר). */
    static LocalDate hebDayNow(double lat, double lon) {
        ZonedDateTime now = ZonedDateTime.now(TZ);
        LocalDate d = now.toLocalDate();
        double ss = Sun.of(d, lat, lon).at(0.833, false);
        double min = now.getHour() * 60 + now.getMinute();
        return (min >= ss) ? d.plusDays(1) : d;
    }

    /** הזמן הבא שבו התאריך העברי מתחלף (השקיעה הבאה). */
    static long nextSunsetMillis(double lat, double lon) {
        ZonedDateTime now = ZonedDateTime.now(TZ);
        for (int i = 0; i < 3; i++) {
            LocalDate d = now.toLocalDate().plusDays(i);
            double ss = Sun.of(d, lat, lon).at(0.833, false);
            if (Double.isNaN(ss)) continue;
            ZonedDateTime t = d.atStartOfDay(TZ).plusSeconds((long) (ss * 60) + 20);
            if (t.isAfter(now)) return t.toInstant().toEpochMilli();
        }
        return System.currentTimeMillis() + 3600_000L;
    }

    static long nextMidnightMillis() {
        return today().plusDays(1).atStartOfDay(TZ).plusSeconds(15).toInstant().toEpochMilli();
    }

    static String hm(double minutes) {
        if (Double.isNaN(minutes)) return "—";
        long s = Math.round(minutes * 60);
        return String.format(java.util.Locale.US, "%d:%02d", (s / 3600) % 24, (s / 60) % 60);
    }

    /** חישוב השמש (NOAA), התוצאות בדקות מחצות לפי שעון ישראל. */
    static final class Sun {
        final double jd0, lat, lon, off;
        static final double R = Math.PI / 180;

        private Sun(LocalDate d, double lat, double lon) {
            this.jd0 = d.toEpochDay() + 2440587.5;
            this.lat = lat;
            this.lon = lon;
            this.off = TZ.getRules().getOffset(LocalDateTime.of(d, java.time.LocalTime.NOON)).getTotalSeconds() / 60.0;
        }

        static Sun of(LocalDate d, double lat, double lon) { return new Sun(d, lat, lon); }

        private double[] pos(double jd) {
            double T = (jd - 2451545) / 36525;
            double L = (280.46646 + T * (36000.76983 + T * .0003032)) % 360;
            double M = 357.52911 + T * (35999.05029 - .0001537 * T);
            double e = .016708634 - T * (.000042037 + .0000001267 * T);
            double C = Math.sin(M * R) * (1.914602 - T * (.004817 + .000014 * T)) + Math.sin(2 * M * R) * (.019993 - .000101 * T) + Math.sin(3 * M * R) * .000289;
            double O = 125.04 - 1934.136 * T;
            double lam = L + C - .00569 - .00478 * Math.sin(O * R);
            double eps = 23 + (26 + (21.448 - T * (46.815 + T * (.00059 - T * .001813))) / 60) / 60 + .00256 * Math.cos(O * R);
            double dec = Math.asin(Math.sin(eps * R) * Math.sin(lam * R));
            double yv = Math.pow(Math.tan(eps * R / 2), 2);
            double eq = 4 / R * (yv * Math.sin(2 * L * R) - 2 * e * Math.sin(M * R) + 4 * e * yv * Math.sin(M * R) * Math.cos(2 * L * R) - .5 * yv * yv * Math.sin(4 * L * R) - 1.25 * e * e * Math.sin(2 * M * R));
            return new double[]{dec, eq};
        }

        double noon() {
            double u = 720 - 4 * lon - pos(jd0 + 0.5)[1];
            u = 720 - 4 * lon - pos(jd0 + u / 1440)[1];
            return u + off;
        }

        /** הזמן שבו השמש בגובה ‎-alt‎ מעלות, בזריחה או בשקיעה. */
        double at(double alt, boolean rise) {
            double u = 720 - 4 * lon - pos(jd0 + 0.5)[1];
            for (int i = 0; i < 3; i++) {
                double[] p = pos(jd0 + u / 1440);
                double c = (Math.sin(-alt * R) - Math.sin(lat * R) * Math.sin(p[0])) / (Math.cos(lat * R) * Math.cos(p[0]));
                if (c < -1 || c > 1) return Double.NaN;
                double ha = Math.acos(c) / R;
                u = 720 - 4 * lon - p[1] + (rise ? -4 * ha : 4 * ha);
            }
            return u + off;
        }
    }
}
