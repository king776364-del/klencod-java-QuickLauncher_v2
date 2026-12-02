package com.example.quicklauncher;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CompoundButton;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class SettingsActivity extends Activity {

    private static final int BG = 0xFF121417;
    private static final int CARD = 0xFF1C1F24;
    private static final int SUB = 0xFF9AA0A6;
    private static final int ACCENT = 0xFF8AB4F8;

    private Prefs p;
    private LinearLayout list;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        p = new Prefs(this);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);

        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(BG);
        sv.setFillViewport(true);
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(dp(16), dp(24), dp(16), dp(32));
        sv.addView(list, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        setContentView(sv);
        build();
    }

    private int dp(float v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    private void build() {
        list.removeAllViews();

        TextView title = new TextView(this);
        title.setText("إعدادات اللانشر");
        title.setTextColor(Color.WHITE);
        title.setTextSize(28);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        title.setPadding(dp(4), dp(8), dp(4), dp(8));
        list.addView(title);

        header("درج التطبيقات");
        slider(Prefs.COLUMNS, "عدد الأعمدة", 3, 6, "");
        slider(Prefs.ICON_DP, "حجم الأيقونات", 36, 84, " dp");
        switchRow(Prefs.SHOW_LABELS, "إظهار أسماء التطبيقات");
        slider(Prefs.LABEL_SP, "حجم خط الأسماء", 9, 16, " sp");
        slider(Prefs.DRAWER_ALPHA, "عتامة خلفية الدرج", 0, 100, "%");
        choice(Prefs.SORT, "ترتيب التطبيقات",
                new String[] { "أ → ي (A–Z)", "ي → أ (Z–A)", "الأحدث تثبيتًا" });
        switchRow(Prefs.SHOW_SEARCH, "شريط البحث");
        switchRow(Prefs.AUTO_KEYBOARD, "فتح لوحة المفاتيح تلقائيًا مع الدرج");
        action("التطبيقات المخفية", "اختر التطبيقات التي تريد إخفاءها من الدرج", new Runnable() {
            @Override public void run() { showHiddenDialog(); }
        });

        header("الأيقونات والشريط السفلي");
        choice(Prefs.SHAPE, "شكل الأيقونات",
                new String[] { "افتراضي النظام", "دائرة", "مربع دائري (Squircle)", "مربع بزوايا ناعمة" });
        slider(Prefs.DOCK_ICON_DP, "حجم أيقونات الشريط", 36, 76, " dp");
        switchRow(Prefs.DOCK_LABELS, "أسماء تطبيقات الشريط");
        slider(Prefs.DOCK_ALPHA, "عتامة خلفية الشريط", 0, 100, "%");

        header("الشاشة الرئيسية");
        switchRow(Prefs.SHOW_CLOCK, "إظهار الساعة");
        slider(Prefs.CLOCK_SP, "حجم الساعة", 40, 96, " sp");
        switchRow(Prefs.SHOW_DATE, "إظهار التاريخ");
        switchRow(Prefs.SHOW_BATTERY, "إظهار نسبة البطارية");
        switchRow(Prefs.NOTIF_SWIPE, "السحب للأسفل يفتح الإشعارات");
        slider(Prefs.DIM, "تعتيم الخلفية", 0, 60, "%");

        header("الحركة");
        choice(Prefs.ANIM, "سرعة الحركات", new String[] { "سريعة", "عادية", "بطيئة" });

        header("النظام");
        action("اللانشر الافتراضي", "اختر Quick Launcher كتطبيق الشاشة الرئيسية", new Runnable() {
            @Override public void run() {
                try { startActivity(new Intent(Settings.ACTION_HOME_SETTINGS)); }
                catch (Exception e) { startActivity(new Intent(Settings.ACTION_SETTINGS)); }
            }
        });
        action("إعادة الضبط", "إرجاع كل الإعدادات إلى الوضع الافتراضي", new Runnable() {
            @Override public void run() {
                new AlertDialog.Builder(SettingsActivity.this)
                        .setMessage("إعادة كل الإعدادات إلى الافتراضي؟")
                        .setPositiveButton("نعم", new DialogInterface.OnClickListener() {
                            @Override public void onClick(DialogInterface d, int w) {
                                p.reset();
                                build();
                            }
                        })
                        .setNegativeButton("إلغاء", null)
                        .show();
            }
        });
    }

    // ------------------------------------------------------------ row builders

    private void header(String text) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextColor(ACCENT);
        t.setTextSize(14);
        t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        t.setPadding(dp(8), dp(20), dp(8), dp(8));
        list.addView(t);
    }

    private LinearLayout card() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable g = new GradientDrawable();
        g.setColor(CARD);
        g.setCornerRadius(dp(18));
        c.setBackground(g);
        c.setPadding(dp(18), dp(14), dp(18), dp(14));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(8);
        c.setLayoutParams(lp);
        list.addView(c);
        return c;
    }

    private TextView label(String text, int size, int color) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(size);
        t.setTextColor(color);
        return t;
    }

    private void slider(final String key, String title, final int min, int max, final String unit) {
        LinearLayout c = card();
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView name = label(title, 16, Color.WHITE);
        final TextView value = label(p.i(key) + unit, 14, ACCENT);
        top.addView(name, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        top.addView(value);
        c.addView(top);

        SeekBar sb = new SeekBar(this);
        sb.setMax(max - min);
        sb.setProgress(p.i(key) - min);
        sb.setProgressTintList(ColorStateList.valueOf(ACCENT));
        sb.setThumbTintList(ColorStateList.valueOf(ACCENT));
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int prog, boolean fromUser) {
                value.setText((prog + min) + unit);
                if (fromUser) p.set(key, prog + min);
            }
            @Override public void onStartTrackingTouch(SeekBar s) {}
            @Override public void onStopTrackingTouch(SeekBar s) { p.set(key, s.getProgress() + min); }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(6);
        c.addView(sb, lp);
    }

    private void switchRow(final String key, String title) {
        LinearLayout c = card();
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(label(title, 16, Color.WHITE),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        Switch sw = new Switch(this);
        sw.setChecked(p.b(key));
        sw.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(CompoundButton v, boolean on) { p.set(key, on ? 1 : 0); }
        });
        row.addView(sw);
        c.addView(row);
    }

    private void choice(final String key, final String title, final String[] options) {
        LinearLayout c = card();
        c.addView(label(title, 16, Color.WHITE));
        final TextView sub = label(options[p.i(key)], 14, SUB);
        c.addView(sub);
        c.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                new AlertDialog.Builder(SettingsActivity.this)
                        .setTitle(title)
                        .setSingleChoiceItems(options, p.i(key), new DialogInterface.OnClickListener() {
                            @Override public void onClick(DialogInterface d, int which) {
                                p.set(key, which);
                                sub.setText(options[which]);
                                d.dismiss();
                            }
                        }).show();
            }
        });
    }

    private void action(String title, String subtitle, final Runnable r) {
        LinearLayout c = card();
        c.addView(label(title, 16, Color.WHITE));
        c.addView(label(subtitle, 14, SUB));
        c.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { r.run(); }
        });
    }

    // ------------------------------------------------------------ hidden apps

    private void showHiddenDialog() {
        PackageManager pm = getPackageManager();
        Intent q = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        final List<String[]> apps = new ArrayList<>(); // {label, pkg}
        Set<String> seen = new HashSet<>();
        for (ResolveInfo r : pm.queryIntentActivities(q, 0)) {
            String pkg = r.activityInfo.packageName;
            if (seen.add(pkg)) apps.add(new String[] { String.valueOf(r.loadLabel(pm)), pkg });
        }
        Collections.sort(apps, new Comparator<String[]>() {
            @Override public int compare(String[] a, String[] b) { return a[0].compareToIgnoreCase(b[0]); }
        });
        final Set<String> hidden = p.hidden();
        String[] names = new String[apps.size()];
        final boolean[] checked = new boolean[apps.size()];
        for (int i = 0; i < apps.size(); i++) {
            names[i] = apps.get(i)[0];
            checked[i] = hidden.contains(apps.get(i)[1]);
        }
        new AlertDialog.Builder(this)
                .setTitle("التطبيقات المخفية")
                .setMultiChoiceItems(names, checked, new DialogInterface.OnMultiChoiceClickListener() {
                    @Override public void onClick(DialogInterface d, int which, boolean on) {
                        checked[which] = on;
                    }
                })
                .setPositiveButton("حفظ", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        Set<String> out = new HashSet<>();
                        for (int i = 0; i < apps.size(); i++) if (checked[i]) out.add(apps.get(i)[1]);
                        p.setHidden(out);
                    }
                })
                .setNegativeButton("إلغاء", null)
                .show();
    }
}
