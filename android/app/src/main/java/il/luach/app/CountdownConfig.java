package il.luach.app;

import android.app.Activity;
import android.app.DatePickerDialog;
import android.appwidget.AppWidgetManager;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONObject;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** בחירת האירוע לווידג'ט הספירה לאחור. */
public class CountdownConfig extends Activity {
    int wid;
    LocalDate picked;
    EditText name;
    TextView dateLbl;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        wid = getIntent().getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID);
        setResult(RESULT_CANCELED, new Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, wid));
        if (wid == AppWidgetManager.INVALID_APPWIDGET_ID) { finish(); return; }

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.setPadding(dp(20), dp(20), dp(20), dp(12));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFF1E1F24);
        bg.setCornerRadius(dp(24));
        root.setBackground(bg);

        root.addView(text("ספירה לאחור", 20, true, 0xFFFDFDFF));
        root.addView(text("לאיזה אירוע?", 14, false, 0xFF98999E));

        name = new EditText(this);
        name.setHint("שם האירוע");
        name.setTextColor(0xFFFDFDFF);
        name.setHintTextColor(0xFF6E6F74);
        name.setInputType(InputType.TYPE_CLASS_TEXT);
        root.addView(name);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        dateLbl = text("לא נבחר תאריך", 15, false, 0xFFFDFDFF);
        row.addView(dateLbl, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        Button pick = btn("בחירת תאריך", false);
        pick.setOnClickListener(v -> {
            LocalDate d = picked != null ? picked : Heb.today();
            new DatePickerDialog(this, (dp, y, m, day) -> setDate(LocalDate.of(y, m + 1, day)), d.getYear(), d.getMonthValue() - 1, d.getDayOfMonth()).show();
        });
        row.addView(pick);
        root.addView(row);

        root.addView(text("או לבחור מהלוח:", 14, false, 0xFF98999E));
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        ScrollView sv = new ScrollView(this);
        sv.addView(list);
        root.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(300)));

        Set<String> seen = new HashSet<>();
        LocalDate t = Heb.today();
        int n = 0;
        for (int k = 0; k < 400 && n < 80; k++) {
            LocalDate d = t.plusDays(k);
            List<String[]> its = Store.items(this, d);
            for (String[] it : its) {
                String key = it[1].replaceAll(" · .*", "");
                if ("rc".equals(it[0]) || !seen.add(key)) continue;
                n++;
                TextView o = text(it[1] + "   ·   " + W.dLabel(this, d), 15, false, 0xFFFDFDFF);
                o.setPadding(dp(4), dp(10), dp(4), dp(10));
                final LocalDate dd = d;
                final String nn = key;
                o.setOnClickListener(v -> { name.setText(nn); setDate(dd); });
                list.addView(o);
            }
        }
        if (n == 0) list.addView(text("כדי לראות כאן אירועים וחגים, פתחו פעם אחת את האפליקציה.", 14, false, 0xFF98999E));

        Button save = btn("שמירה", true);
        save.setOnClickListener(v -> done());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(12);
        root.addView(save, lp);
        setContentView(root);

        try {
            JSONObject o = new JSONObject(Store.prefs(this).getString("cd_" + wid, "{}"));
            if (o.has("n")) name.setText(o.optString("n"));
            if (o.has("d")) setDate(LocalDate.parse(o.getString("d")));
        } catch (Exception ignored) {}
    }

    void setDate(LocalDate d) {
        picked = d;
        dateLbl.setText(W.dLabel(this, d));
    }

    void done() {
        if (picked == null) { dateLbl.setText("צריך לבחור תאריך"); dateLbl.setTextColor(0xFFFC6C64); return; }
        String n = name.getText().toString().trim();
        if (n.isEmpty()) n = "האירוע";
        try {
            Store.prefs(this).edit().putString("cd_" + wid, new JSONObject().put("n", n).put("d", picked.toString()).toString()).apply();
        } catch (Exception ignored) {}
        W.build(this, AppWidgetManager.getInstance(this), "count", wid);
        setResult(RESULT_OK, new Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, wid));
        finish();
    }

    TextView text(String s, int sp, boolean bold, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(t.getTypeface(), android.graphics.Typeface.BOLD);
        t.setPadding(0, dp(4), 0, dp(4));
        return t;
    }

    Button btn(String s, boolean primary) {
        Button b = new Button(this);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextColor(primary ? Color.WHITE : 0xFF19A9F0);
        GradientDrawable g = new GradientDrawable();
        g.setColor(primary ? 0xFF19A9F0 : 0x2219A9F0);
        g.setCornerRadius(dp(22));
        b.setBackground(g);
        b.setPadding(dp(18), 0, dp(18), 0);
        return b;
    }

    int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }
}
