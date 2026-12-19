package com.tvlauncher.home;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.provider.Settings;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class MainActivity extends Activity {

    private static class AppItem {
        String pkg;
        String label;
        Drawable icon;
        Intent launch;
    }

    private LinearLayout tiles;
    private TextView headline;
    private int focusIndex = 0;
    private String lastSignature = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        tiles = (LinearLayout) findViewById(R.id.tiles);
        headline = (TextView) findViewById(R.id.headline);
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshRow();
    }

    @Override
    public void onBackPressed() {
        // Stay on the home screen.
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_MENU) {
            startActivity(new Intent(Settings.ACTION_SETTINGS));
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    private void refreshRow() {
        List<AppItem> apps = loadApps();
        StringBuilder sig = new StringBuilder();
        for (AppItem a : apps) {
            sig.append(a.pkg).append(';');
        }
        if (sig.toString().equals(lastSignature) && tiles.getChildCount() > 0) {
            return;
        }
        lastSignature = sig.toString();
        buildRow(apps);
    }

    private void buildRow(List<AppItem> apps) {
        tiles.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(this);

        for (int i = 0; i < apps.size(); i++) {
            final AppItem item = apps.get(i);
            final int index = i;

            View tile = inflater.inflate(R.layout.item_app, tiles, false);
            ((ImageView) tile.findViewById(R.id.icon)).setImageDrawable(item.icon);
            tile.setContentDescription(item.label);

            tile.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    open(item);
                }
            });

            tile.setOnFocusChangeListener(new View.OnFocusChangeListener() {
                @Override
                public void onFocusChange(View v, boolean hasFocus) {
                    float scale = hasFocus ? 1.18f : 1f;
                    v.animate()
                            .scaleX(scale)
                            .scaleY(scale)
                            .translationZ(hasFocus ? 20f : 0f)
                            .setDuration(150)
                            .start();
                    if (hasFocus) {
                        focusIndex = index;
                        headline.setText(item.label);
                    }
                }
            });

            tiles.addView(tile);
        }

        if (apps.isEmpty()) {
            headline.setText("Home");
            return;
        }

        final View target = tiles.getChildAt(Math.min(focusIndex, apps.size() - 1));
        tiles.post(new Runnable() {
            @Override
            public void run() {
                target.requestFocus();
            }
        });
    }

    private void open(AppItem item) {
        try {
            startActivity(item.launch);
        } catch (Exception e) {
            Toast.makeText(this, "Cannot open this app", Toast.LENGTH_SHORT).show();
        }
    }

    private List<AppItem> loadApps() {
        PackageManager pm = getPackageManager();
        List<AppItem> items = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        String[] categories = {Intent.CATEGORY_LEANBACK_LAUNCHER, Intent.CATEGORY_LAUNCHER};

        for (String category : categories) {
            Intent query = new Intent(Intent.ACTION_MAIN, null);
            query.addCategory(category);
            List<ResolveInfo> found = pm.queryIntentActivities(query, 0);
            for (ResolveInfo info : found) {
                String pkg = info.activityInfo.packageName;
                if (pkg.equals(getPackageName()) || !seen.add(pkg)) {
                    continue;
                }
                Intent launch = pm.getLeanbackLaunchIntentForPackage(pkg);
                if (launch == null) {
                    launch = pm.getLaunchIntentForPackage(pkg);
                }
                if (launch == null) {
                    continue;
                }
                AppItem item = new AppItem();
                item.pkg = pkg;
                item.label = info.loadLabel(pm).toString();
                item.icon = info.loadIcon(pm);
                item.launch = launch;
                items.add(item);
            }
        }

        Collections.sort(items, new Comparator<AppItem>() {
            @Override
            public int compare(AppItem a, AppItem b) {
                return a.label.compareToIgnoreCase(b.label);
            }
        });

        AppItem settings = new AppItem();
        settings.pkg = "settings";
        settings.label = "Settings";
        Drawable gear = getResources().getDrawable(android.R.drawable.ic_menu_preferences, getTheme());
        gear.mutate().setTint(Color.WHITE);
        settings.icon = gear;
        settings.launch = new Intent(Settings.ACTION_SETTINGS);
        items.add(settings);

        // Google Settings (Google Play services). It has no launcher icon on TV,
        // so open its screen directly, the same way Activity Launcher does.
        ComponentName[] googleSettings = {
                new ComponentName("com.google.android.gms",
                        "com.google.android.gms.app.settings.GoogleSettingsActivity"),
                new ComponentName("com.google.android.gms",
                        "com.google.android.gms.app.settings.GoogleSettingsIALink")
        };
        for (ComponentName cn : googleSettings) {
            try {
                pm.getActivityInfo(cn, 0);
                AppItem google = new AppItem();
                google.pkg = "google-settings";
                google.label = "Google Settings";
                google.icon = pm.getApplicationIcon("com.google.android.gms");
                google.launch = new Intent().setComponent(cn).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                items.add(google);
                break;
            } catch (PackageManager.NameNotFoundException e) {
                // Not on this TV, try the next one.
            }
        }

        return items;
    }
}
