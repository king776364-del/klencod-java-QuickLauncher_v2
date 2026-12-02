package com.example.quicklauncher;

import android.content.Context;
import android.graphics.Outline;
import android.graphics.drawable.AdaptiveIconDrawable;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

public class AppAdapter extends BaseAdapter {
    private final LayoutInflater inflater;
    private final List<AppInfo> items = new ArrayList<>();
    private int iconDp = 56;
    private int labelSp = 12;
    private int shape = 0;
    private boolean showLabels = true;

    public AppAdapter(Context c) {
        inflater = LayoutInflater.from(c);
    }

    public void setStyle(int iconDp, int labelSp, boolean showLabels, int shape) {
        this.iconDp = iconDp;
        this.labelSp = labelSp;
        this.showLabels = showLabels;
        this.shape = shape;
        notifyDataSetChanged();
    }

    public void setItems(List<AppInfo> list) {
        items.clear();
        items.addAll(list);
        notifyDataSetChanged();
    }

    @Override public int getCount() { return items.size(); }
    @Override public AppInfo getItem(int i) { return items.get(i); }
    @Override public long getItemId(int i) { return i; }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        View v = convertView != null ? convertView : inflater.inflate(R.layout.item_app, parent, false);
        AppInfo a = items.get(position);
        styleIcon((ImageView) v.findViewById(R.id.icon), a.icon, iconDp, shape);
        TextView t = (TextView) v.findViewById(R.id.label);
        t.setText(a.label);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, labelSp);
        t.setVisibility(showLabels ? View.VISIBLE : View.GONE);
        return v;
    }

    /** Sizes the icon and optionally clips adaptive icons to the chosen shape. */
    public static void styleIcon(ImageView iv, Drawable d, int sizeDp, final int shape) {
        float den = iv.getResources().getDisplayMetrics().density;
        int px = (int) (sizeDp * den + 0.5f);
        ViewGroup.LayoutParams lp = iv.getLayoutParams();
        if (lp.width != px || lp.height != px) {
            lp.width = px;
            lp.height = px;
            iv.setLayoutParams(lp);
        }
        iv.setImageDrawable(d);
        boolean adaptive = Build.VERSION.SDK_INT >= 26 && d instanceof AdaptiveIconDrawable;
        if (shape == 0 || !adaptive) {
            iv.setOutlineProvider(ViewOutlineProvider.BACKGROUND);
            iv.setClipToOutline(false);
        } else {
            iv.setOutlineProvider(new ViewOutlineProvider() {
                @Override public void getOutline(View view, Outline outline) {
                    int w = view.getWidth();
                    int h = view.getHeight();
                    if (shape == 1) outline.setOval(0, 0, w, h);
                    else outline.setRoundRect(0, 0, w, h, w * (shape == 2 ? 0.32f : 0.16f));
                }
            });
            iv.setClipToOutline(true);
        }
    }
}
