package com.example.quicklauncher;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** All launcher settings. Booleans are stored as 0/1 ints for simplicity. */
public class Prefs {
    public static final String COLUMNS = "columns";
    public static final String ICON_DP = "icon_dp";
    public static final String LABEL_SP = "label_sp";
    public static final String SHOW_LABELS = "show_labels";
    public static final String DRAWER_ALPHA = "drawer_alpha";
    public static final String SORT = "sort";
    public static final String SHOW_SEARCH = "show_search";
    public static final String AUTO_KEYBOARD = "auto_keyboard";
    public static final String SHAPE = "shape";
    public static final String DOCK_ICON_DP = "dock_icon_dp";
    public static final String DOCK_LABELS = "dock_labels";
    public static final String DOCK_ALPHA = "dock_alpha";
    public static final String SHOW_CLOCK = "show_clock";
    public static final String CLOCK_SP = "clock_sp";
    public static final String SHOW_DATE = "show_date";
    public static final String SHOW_BATTERY = "show_battery";
    public static final String NOTIF_SWIPE = "notif_swipe";
    public static final String DIM = "dim";
    public static final String ANIM = "anim";
    private static final String HIDDEN = "hidden";
    private static final String DOCK = "dock";

    private static final Map<String, Integer> DEF = new HashMap<>();
    static {
        DEF.put(COLUMNS, 4);
        DEF.put(ICON_DP, 56);
        DEF.put(LABEL_SP, 12);
        DEF.put(SHOW_LABELS, 1);
        DEF.put(DRAWER_ALPHA, 92);
        DEF.put(SORT, 0);
        DEF.put(SHOW_SEARCH, 1);
        DEF.put(AUTO_KEYBOARD, 0);
        DEF.put(SHAPE, 0);
        DEF.put(DOCK_ICON_DP, 56);
        DEF.put(DOCK_LABELS, 0);
        DEF.put(DOCK_ALPHA, 35);
        DEF.put(SHOW_CLOCK, 1);
        DEF.put(CLOCK_SP, 64);
        DEF.put(SHOW_DATE, 1);
        DEF.put(SHOW_BATTERY, 1);
        DEF.put(NOTIF_SWIPE, 1);
        DEF.put(DIM, 8);
        DEF.put(ANIM, 1);
    }

    private final SharedPreferences sp;

    public Prefs(Context c) {
        sp = c.getSharedPreferences("launcher_settings", Context.MODE_PRIVATE);
    }

    public int i(String key) { return sp.getInt(key, DEF.get(key)); }
    public boolean b(String key) { return i(key) != 0; }
    public void set(String key, int v) { sp.edit().putInt(key, v).apply(); }

    /** 0 = fast, 1 = normal, 2 = slow */
    public float animScale() {
        switch (i(ANIM)) {
            case 0: return 0.7f;
            case 2: return 1.6f;
            default: return 1f;
        }
    }

    public Set<String> hidden() {
        return new HashSet<>(sp.getStringSet(HIDDEN, new HashSet<String>()));
    }

    public void setHidden(Set<String> s) { sp.edit().putStringSet(HIDDEN, new HashSet<>(s)).apply(); }

    /** Comma separated package list, or null if the dock was never initialised. */
    public String dock() { return sp.getString(DOCK, null); }
    public void setDock(String s) { sp.edit().putString(DOCK, s).apply(); }

    /** Resets every setting except the dock contents. */
    public void reset() {
        SharedPreferences.Editor e = sp.edit();
        for (String k : DEF.keySet()) e.remove(k);
        e.remove(HIDDEN);
        e.apply();
    }
}
