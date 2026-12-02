package com.example.quicklauncher;

import android.content.ComponentName;
import android.graphics.drawable.Drawable;

public class AppInfo {
    public final String label;
    public final String pkg;
    public final ComponentName component;
    public final Drawable icon;
    public final long installTime;

    public AppInfo(String label, String pkg, ComponentName component, Drawable icon, long installTime) {
        this.label = label;
        this.pkg = pkg;
        this.component = component;
        this.icon = icon;
        this.installTime = installTime;
    }
}
