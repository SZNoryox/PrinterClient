package com.example.dualscreen;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.ActivityOptions;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.hardware.display.DisplayManager;
import android.os.Build;
import android.view.Display;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

// 中文：方案 1 的主屏 Activity 参考；布局由主屏 Activity 初始化。
// EN: Scenario 1 main-screen activity reference; initialize the main layout in that activity.
public class ExternalDisplayActivity extends Activity {
    // 中文：每次操作重新枚举；多个副屏时由选屏界面明确传入目标编号。
    // EN: Rediscover for each action; use an explicit display-picker result for multiple secondary displays.
    private Display findSingleSecondaryDisplay() {
        DisplayManager manager = getSystemService(DisplayManager.class);
        Display found = null;
        if (manager != null) {
            for (Display display : manager.getDisplays()) {
                if (display.getDisplayId() != Display.DEFAULT_DISPLAY && display.isValid()
                        && display.getState() != Display.STATE_OFF
                        && (display.getFlags() & Display.FLAG_PRIVATE) == 0) {
                    if (found != null) {
                        throw new IllegalStateException("存在多个副屏，请明确选择 / Multiple secondary displays; select explicitly");
                    }
                    found = display;
                }
            }
        }
        if (found == null) { throw new IllegalStateException("没有可用副屏 / No available secondary display"); }
        return found;
    }

    private Display requireSecondaryDisplay(int displayId) {
        DisplayManager manager = getSystemService(DisplayManager.class);
        Display display = manager == null ? null : manager.getDisplay(displayId);
        if (display == null || displayId == Display.DEFAULT_DISPLAY || !display.isValid()
                || display.getState() == Display.STATE_OFF
                || (display.getFlags() & Display.FLAG_PRIVATE) != 0) {
            throw new IllegalArgumentException("目标副屏不可用 / Target secondary display unavailable");
        }
        return display;
    }

    // 中文：从前台主屏 Activity 调用；正常返回仅表示启动请求已提交。
    // EN: Call from the foreground main-screen activity; a normal return means launch submission only.
    public void openExternalApp(String packageName, int displayId) {
        Display display = requireSecondaryDisplay(displayId);
        String name = packageName == null ? "" : packageName.trim();
        if (!name.matches("[A-Za-z_][A-Za-z0-9_]*(\\.[A-Za-z_][A-Za-z0-9_]*)*")) {
            throw new IllegalArgumentException("包名无效 / Invalid package name");
        }
        if (name.equals(getPackageName())) {
            throw new IllegalArgumentException("请选择其他应用 / Select another application");
        }
        PackageManager packages = getPackageManager();
        Intent query = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setPackage(name);
        List<ResolveInfo> entries = packages.queryIntentActivities(query, 0);
        List<ActivityInfo> candidates = new ArrayList<>();
        if (entries != null) {
            for (ResolveInfo entry : entries) {
                ActivityInfo activity = entry.activityInfo;
                if (activity != null && name.equals(activity.packageName) && activity.enabled && activity.exported
                        && activity.applicationInfo != null && activity.applicationInfo.enabled) {
                    candidates.add(activity);
                }
            }
        }
        if (candidates.isEmpty()) {
            throw new IllegalArgumentException("目标应用不可见、未安装、已停用或无桌面入口 / Target invisible, missing, disabled or without launcher");
        }
        candidates.sort(Comparator.comparing(activity -> activity.name));
        ActivityInfo chosen = candidates.get(0);
        Intent preferred = packages.getLaunchIntentForPackage(name);
        if (preferred != null && preferred.getComponent() != null) {
            for (ActivityInfo candidate : candidates) {
                if (name.equals(preferred.getComponent().getPackageName())
                        && candidate.name.equals(preferred.getComponent().getClassName())) {
                    chosen = candidate;
                    break;
                }
            }
        }
        Intent intent = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                .setClassName(chosen.packageName, chosen.name).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        if (!packages.hasSystemFeature(PackageManager.FEATURE_ACTIVITIES_ON_SECONDARY_DISPLAYS)) {
            throw new IllegalStateException("系统不支持副屏 Activity / Secondary-display activities unsupported");
        }
        if (Build.VERSION.SDK_INT >= 29) {
            ActivityManager manager = getSystemService(ActivityManager.class);
            if (manager == null || !manager.isActivityStartAllowedOnDisplay(this, displayId, intent)) {
                throw new SecurityException("调用者无启动资格 / Caller is not eligible to launch this activity");
            }
        }
        ActivityOptions options = ActivityOptions.makeBasic();
        options.setLaunchDisplayId(display.getDisplayId());
        startActivity(intent, options.toBundle());
    }
}
