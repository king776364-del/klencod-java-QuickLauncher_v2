package com.example.quicklauncher;

import android.app.Activity;
import android.app.ActivityOptions;
import android.app.AlertDialog;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.LauncherApps;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.pm.ShortcutInfo;
import android.graphics.Color;
import android.graphics.Insets;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Process;
import android.provider.MediaStore;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.WindowInsets;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.AdapterView;
import android.widget.EditText;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextClock;
import android.widget.TextView;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity implements SwipeRoot.Host {

    private static final int DOCK_MAX = 5;

    private final List<AppInfo> allApps = new ArrayList<>();
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());

    private Prefs prefs;
    private SwipeRoot root;
    private View home, drawer, dim, searchRow, spacer, pill, glance, bottomBar;
    private TextClock clock, dateClock;
    private TextView battery;
    private EditText search;
    private LinearLayout dock;
    private GridView grid;
    private AppAdapter adapter;
    private int insetTop, insetBottom;
    private boolean focusSearchOnOpen;

    private final BroadcastReceiver pkgReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { loadApps(); }
    };

    private final BroadcastReceiver batteryReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { updateBattery(i); }
    };

    // ------------------------------------------------------------ lifecycle

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = new Prefs(this);
        setupEdgeToEdge();
        setContentView(R.layout.activity_main);

        root = (SwipeRoot) findViewById(R.id.root);
        home = findViewById(R.id.home);
        drawer = findViewById(R.id.drawer);
        dim = findViewById(R.id.dim);
        searchRow = findViewById(R.id.searchRow);
        spacer = findViewById(R.id.spacer);
        pill = findViewById(R.id.pill);
        glance = findViewById(R.id.glance);
        bottomBar = findViewById(R.id.bottomBar);
        clock = (TextClock) findViewById(R.id.clock);
        dateClock = (TextClock) findViewById(R.id.date);
        battery = (TextView) findViewById(R.id.battery);
        search = (EditText) findViewById(R.id.search);
        dock = (LinearLayout) findViewById(R.id.dock);
        grid = (GridView) findViewById(R.id.grid);

        clock.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        root.setHost(this);

        adapter = new AppAdapter(this);
        grid.setAdapter(adapter);
        grid.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override public void onItemClick(AdapterView<?> p, View v, int pos, long id) {
                launch(adapter.getItem(pos), v);
            }
        });
        grid.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            @Override public boolean onItemLongClick(AdapterView<?> p, View v, int pos, long id) {
                showMenu(adapter.getItem(pos));
                return true;
            }
        });

        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(Editable s) { refreshGrid(); }
        });
        search.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override public boolean onEditorAction(TextView v, int actionId, KeyEvent e) {
                if (actionId == EditorInfo.IME_ACTION_SEARCH && adapter.getCount() > 0) {
                    launch(adapter.getItem(0), null);
                    return true;
                }
                return false;
            }
        });

        pill.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                focusSearchOnOpen = true;
                root.openDrawer();
            }
        });
        findViewById(R.id.more).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { openSettings(); }
        });

        root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override public WindowInsets onApplyWindowInsets(View v, WindowInsets in) {
                if (Build.VERSION.SDK_INT >= 30) {
                    Insets bars = in.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                    Insets ime = in.getInsets(WindowInsets.Type.ime());
                    insetTop = bars.top;
                    insetBottom = Math.max(bars.bottom, ime.bottom);
                } else {
                    insetTop = in.getSystemWindowInsetTop();
                    insetBottom = in.getSystemWindowInsetBottom();
                }
                applyInsets();
                return in;
            }
        });

        IntentFilter f = new IntentFilter();
        f.addAction(Intent.ACTION_PACKAGE_ADDED);
        f.addAction(Intent.ACTION_PACKAGE_REMOVED);
        f.addAction(Intent.ACTION_PACKAGE_CHANGED);
        f.addDataScheme("package");
        registerReceiver(pkgReceiver, f);

        applyPrefs();
        onProgress(0f);
        loadApps();
    }

    private void setupEdgeToEdge() {
        if (Build.VERSION.SDK_INT >= 30) {
            getWindow().setDecorFitsSystemWindows(false);
        } else {
            getWindow().getDecorView().setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                            | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        }
        if (Build.VERSION.SDK_INT >= 29) {
            getWindow().setNavigationBarContrastEnforced(false);
            getWindow().setStatusBarContrastEnforced(false);
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        registerReceiver(batteryReceiver, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
    }

    @Override
    protected void onStop() {
        try { unregisterReceiver(batteryReceiver); } catch (Exception ignored) { }
        super.onStop();
    }

    @Override
    protected void onResume() {
        super.onResume();
        applyPrefs();
        refreshGrid();
        buildDock();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (Intent.ACTION_MAIN.equals(intent.getAction()) && root.isDrawerShown()) {
            root.closeDrawer();
        }
    }

    @Override
    public void onBackPressed() {
        if (root.isDrawerShown()) root.closeDrawer();
        // On the home screen Back does nothing, like a real launcher.
    }

    @Override
    protected void onDestroy() {
        unregisterReceiver(pkgReceiver);
        executor.shutdownNow();
        super.onDestroy();
    }

    // ------------------------------------------------------------ SwipeRoot.Host

    @Override
    public void onProgress(float p) {
        float h = root.getHeight();
        drawer.setVisibility(p > 0.001f ? View.VISIBLE : View.GONE);
        drawer.setTranslationY((1f - p) * h);
        drawer.setAlpha(Math.min(1f, p * 2f));
        home.setVisibility(p >= 0.999f ? View.INVISIBLE : View.VISIBLE);
        home.setAlpha(1f - Math.min(1f, p * 1.5f));
        float s = 1f - 0.08f * p;
        home.setScaleX(s);
        home.setScaleY(s);
    }

    @Override
    public void onSettled(boolean open) {
        InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (open) {
            if (focusSearchOnOpen || prefs.b(Prefs.AUTO_KEYBOARD)) {
                if (prefs.b(Prefs.SHOW_SEARCH)) {
                    search.requestFocus();
                    if (imm != null) imm.showSoftInput(search, InputMethodManager.SHOW_IMPLICIT);
                }
            }
            focusSearchOnOpen = false;
        } else {
            focusSearchOnOpen = false;
            if (imm != null) imm.hideSoftInputFromWindow(search.getWindowToken(), 0);
            search.clearFocus();
            if (search.getText().length() > 0) search.setText("");
            grid.setSelection(0);
        }
    }

    @Override
    public boolean canCloseDrag(float rawY) {
        int[] loc = new int[2];
        grid.getLocationOnScreen(loc);
        if (rawY < loc[1]) return true;
        if (grid.getChildCount() == 0) return true;
        return grid.getFirstVisiblePosition() == 0 && grid.getChildAt(0).getTop() >= 0;
    }

    @Override public boolean notifSwipeEnabled() { return prefs.b(Prefs.NOTIF_SWIPE); }
    @Override public float animScale() { return prefs.animScale(); }

    @Override
    public void onSwipeDownHome() {
        try {
            Object sb = getSystemService("statusbar");
            Class<?> c = Class.forName("android.app.StatusBarManager");
            c.getMethod("expandNotificationsPanel").invoke(sb);
        } catch (Throwable ignored) { }
    }

    @Override
    public void onLongPressHome() {
        String[] items = new String[] { "⚙️  إعدادات اللانشر", "🖼️  تغيير الخلفية" };
        new AlertDialog.Builder(this)
                .setItems(items, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) {
                        if (which == 0) openSettings();
                        else {
                            try {
                                startActivity(Intent.createChooser(new Intent(Intent.ACTION_SET_WALLPAPER), "الخلفية"));
                            } catch (Exception ignored) { }
                        }
                    }
                }).show();
    }

    // ------------------------------------------------------------ preferences / layout

    private int dp(float v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    private void openSettings() {
        startActivity(new Intent(this, SettingsActivity.class));
    }

    private void applyInsets() {
        glance.setPadding(dp(24), insetTop + dp(36), dp(24), 0);
        bottomBar.setPadding(dp(12), 0, dp(12), insetBottom + dp(10));
        drawer.setPadding(0, insetTop, 0, 0);
        grid.setPadding(dp(8), 0, dp(8), insetBottom + dp(16));
    }

    private void applyPrefs() {
        clock.setVisibility(prefs.b(Prefs.SHOW_CLOCK) ? View.VISIBLE : View.GONE);
        clock.setTextSize(TypedValue.COMPLEX_UNIT_SP, prefs.i(Prefs.CLOCK_SP));
        dateClock.setVisibility(prefs.b(Prefs.SHOW_DATE) ? View.VISIBLE : View.GONE);
        battery.setVisibility(prefs.b(Prefs.SHOW_BATTERY) ? View.VISIBLE : View.GONE);
        dim.setBackgroundColor(Color.argb(prefs.i(Prefs.DIM) * 255 / 100, 0, 0, 0));
        drawer.setBackgroundColor(Color.argb(prefs.i(Prefs.DRAWER_ALPHA) * 255 / 100, 16, 20, 24));
        grid.setNumColumns(prefs.i(Prefs.COLUMNS));
        adapter.setStyle(prefs.i(Prefs.ICON_DP), prefs.i(Prefs.LABEL_SP),
                prefs.b(Prefs.SHOW_LABELS), prefs.i(Prefs.SHAPE));

        boolean s = prefs.b(Prefs.SHOW_SEARCH);
        search.setVisibility(s ? View.VISIBLE : View.GONE);
        spacer.setVisibility(s ? View.GONE : View.VISIBLE);
        pill.setVisibility(s ? View.VISIBLE : View.GONE);

        GradientDrawable gd = new GradientDrawable();
        gd.setCornerRadius(dp(30));
        gd.setColor(Color.argb(prefs.i(Prefs.DOCK_ALPHA) * 255 / 100, 20, 24, 30));
        dock.setBackground(gd);
        dock.setPadding(dp(8), dp(10), dp(8), dp(10));

        Intent b = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (b != null) updateBattery(b);
    }

    private void updateBattery(Intent i) {
        int level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
        int scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
        if (level < 0 || scale <= 0) return;
        int status = i.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
        boolean charging = status == BatteryManager.BATTERY_STATUS_CHARGING
                || status == BatteryManager.BATTERY_STATUS_FULL;
        String pct = NumberFormat.getPercentInstance().format(level / (float) scale);
        battery.setText((charging ? "⚡ " : "🔋 ") + pct);
    }

    // ------------------------------------------------------------ apps

    private void loadApps() {
        executor.execute(new Runnable() {
            @Override public void run() {
                PackageManager pm = getPackageManager();
                Intent q = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
                List<ResolveInfo> res = pm.queryIntentActivities(q, 0);
                final List<AppInfo> list = new ArrayList<>();
                for (ResolveInfo r : res) {
                    try {
                        long t = 0;
                        try { t = pm.getPackageInfo(r.activityInfo.packageName, 0).firstInstallTime; }
                        catch (Exception ignored) { }
                        list.add(new AppInfo(
                                String.valueOf(r.loadLabel(pm)),
                                r.activityInfo.packageName,
                                new ComponentName(r.activityInfo.packageName, r.activityInfo.name),
                                r.loadIcon(pm), t));
                    } catch (Exception ignored) { }
                }
                main.post(new Runnable() {
                    @Override public void run() {
                        allApps.clear();
                        allApps.addAll(list);
                        refreshGrid();
                        buildDock();
                    }
                });
            }
        });
    }

    private void refreshGrid() {
        Set<String> hidden = prefs.hidden();
        String q = search.getText().toString().trim().toLowerCase(Locale.getDefault());
        List<AppInfo> out = new ArrayList<>();
        for (AppInfo a : allApps) {
            if (hidden.contains(a.pkg)) continue;
            if (!q.isEmpty() && !a.label.toLowerCase(Locale.getDefault()).contains(q)) continue;
            out.add(a);
        }
        final int sort = prefs.i(Prefs.SORT);
        Collections.sort(out, new Comparator<AppInfo>() {
            @Override public int compare(AppInfo x, AppInfo y) {
                if (sort == 2) return Long.compare(y.installTime, x.installTime);
                int c = x.label.compareToIgnoreCase(y.label);
                return sort == 1 ? -c : c;
            }
        });
        adapter.setItems(out);
    }

    private void launch(AppInfo a, View from) {
        try {
            Intent i = new Intent(Intent.ACTION_MAIN);
            i.addCategory(Intent.CATEGORY_LAUNCHER);
            i.setComponent(a.component);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
            Bundle opts = null;
            if (from != null && from.getWidth() > 0) {
                opts = ActivityOptions.makeClipRevealAnimation(from, 0, 0,
                        from.getWidth(), from.getHeight()).toBundle();
            }
            startActivity(i, opts);
            // Let the launch animation play from the icon, then reset to the home screen.
            main.postDelayed(new Runnable() {
                @Override public void run() { root.snapClosed(); }
            }, 450);
        } catch (Exception ignored) { }
    }

    // ------------------------------------------------------------ dock

    private List<String> dockPackages() {
        List<String> l = new ArrayList<>();
        String s = prefs.dock();
        if (s != null) for (String p : s.split(",")) if (!p.isEmpty()) l.add(p);
        return l;
    }

    private void saveDock(List<String> l) {
        StringBuilder sb = new StringBuilder();
        for (String p : l) { if (sb.length() > 0) sb.append(','); sb.append(p); }
        prefs.setDock(sb.toString());
    }

    private AppInfo find(String pkg) {
        for (AppInfo a : allApps) if (a.pkg.equals(pkg)) return a;
        return null;
    }

    private void buildDock() {
        dock.removeAllViews();
        if (allApps.isEmpty()) return;
        if (prefs.dock() == null) saveDock(defaultDock());
        LayoutInflater inf = LayoutInflater.from(this);
        int shape = prefs.i(Prefs.SHAPE);
        int count = 0;
        for (String p : dockPackages()) {
            final AppInfo a = find(p);
            if (a == null) continue;
            final View v = inf.inflate(R.layout.item_app, dock, false);
            AppAdapter.styleIcon((ImageView) v.findViewById(R.id.icon), a.icon, prefs.i(Prefs.DOCK_ICON_DP), shape);
            TextView t = (TextView) v.findViewById(R.id.label);
            t.setText(a.label);
            t.setVisibility(prefs.b(Prefs.DOCK_LABELS) ? View.VISIBLE : View.GONE);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            lp.gravity = Gravity.CENTER_VERTICAL;
            v.setLayoutParams(lp);
            v.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View x) { launch(a, v); }
            });
            v.setOnLongClickListener(new View.OnLongClickListener() {
                @Override public boolean onLongClick(View x) { showMenu(a); return true; }
            });
            dock.addView(v);
            count++;
        }
        dock.setVisibility(count == 0 ? View.GONE : View.VISIBLE);
    }

    private List<String> defaultDock() {
        List<String> out = new ArrayList<>();
        PackageManager pm = getPackageManager();
        Intent[] probes = new Intent[] {
                new Intent(Intent.ACTION_DIAL),
                new Intent(Intent.ACTION_VIEW, Uri.parse("sms:")),
                new Intent(Intent.ACTION_VIEW, Uri.parse("http://")),
                new Intent(MediaStore.ACTION_IMAGE_CAPTURE)
        };
        for (Intent i : probes) {
            ResolveInfo r = pm.resolveActivity(i, PackageManager.MATCH_DEFAULT_ONLY);
            if (r != null && r.activityInfo != null && find(r.activityInfo.packageName) != null
                    && !out.contains(r.activityInfo.packageName)) {
                out.add(r.activityInfo.packageName);
            }
        }
        return out;
    }

    // ------------------------------------------------------------ long-press menu

    private void showMenu(final AppInfo a) {
        final List<String> labels = new ArrayList<>();
        final List<Runnable> actions = new ArrayList<>();

        // App shortcuts (works because we are the default home app).
        if (Build.VERSION.SDK_INT >= 25) {
            try {
                final LauncherApps la = (LauncherApps) getSystemService(LAUNCHER_APPS_SERVICE);
                LauncherApps.ShortcutQuery q = new LauncherApps.ShortcutQuery();
                q.setPackage(a.pkg);
                q.setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC
                        | LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST
                        | LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED);
                List<ShortcutInfo> sc = la.getShortcuts(q, Process.myUserHandle());
                if (sc != null) {
                    int n = 0;
                    for (final ShortcutInfo si : sc) {
                        if (!si.isEnabled() || si.getShortLabel() == null) continue;
                        if (n++ >= 4) break;
                        labels.add("⚡  " + si.getShortLabel());
                        actions.add(new Runnable() {
                            @Override public void run() {
                                try { la.startShortcut(si, null, null); } catch (Exception ignored) { }
                            }
                        });
                    }
                }
            } catch (Throwable ignored) { }
        }

        final List<String> dockPk = dockPackages();
        final boolean pinned = dockPk.contains(a.pkg);
        labels.add(pinned ? "📌  إزالة من الشريط السفلي" : "📌  تثبيت في الشريط السفلي");
        actions.add(new Runnable() {
            @Override public void run() {
                if (pinned) dockPk.remove(a.pkg);
                else if (dockPk.size() < DOCK_MAX) dockPk.add(a.pkg);
                saveDock(dockPk);
                buildDock();
            }
        });
        labels.add("ℹ️  معلومات التطبيق");
        actions.add(new Runnable() {
            @Override public void run() {
                startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:" + a.pkg)));
            }
        });
        labels.add("🙈  إخفاء من القائمة");
        actions.add(new Runnable() {
            @Override public void run() {
                Set<String> h = prefs.hidden();
                h.add(a.pkg);
                prefs.setHidden(h);
                refreshGrid();
            }
        });
        labels.add("🗑️  إلغاء التثبيت");
        actions.add(new Runnable() {
            @Override public void run() {
                startActivity(new Intent(Intent.ACTION_DELETE, Uri.parse("package:" + a.pkg)));
            }
        });

        new AlertDialog.Builder(this)
                .setTitle(a.label)
                .setItems(labels.toArray(new String[0]), new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) {
                        actions.get(which).run();
                    }
                }).show();
    }
}