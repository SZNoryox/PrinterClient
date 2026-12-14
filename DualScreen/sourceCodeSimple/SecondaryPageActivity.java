package com.example.dualscreen;

import android.app.Activity;
import android.content.Intent;
import android.hardware.display.DisplayManager;
import android.os.Bundle;
import android.view.Display;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.TextView;
import java.lang.ref.WeakReference;

// 中文：方案 2-C 的副屏 Activity，通过 Intent 更新内容并在目标屏移除时结束页面。
// EN: Scenario 2-C secondary activity; Intent updates content and display removal finishes the page.
public class SecondaryPageActivity extends Activity {
    public static final String EXTRA_ORDER = "order_text";
    private static WeakReference<SecondaryPageActivity> instance = new WeakReference<>(null);
    private TextView order;
    private DisplayManager manager;
    private int displayId = Display.INVALID_DISPLAY;

    private final DisplayManager.DisplayListener listener = new DisplayManager.DisplayListener() {
        @Override public void onDisplayAdded(int id) { }
        @Override public void onDisplayChanged(int id) { }
        @Override public void onDisplayRemoved(int id) { if (id == displayId) { finish(); } }
    };

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Display display = getSystemService(WindowManager.class).getDefaultDisplay();
        displayId = display.getDisplayId();
        if (displayId == Display.DEFAULT_DISPLAY || !display.isValid()) { finish(); return; }
        instance = new WeakReference<>(this);
        manager = getSystemService(DisplayManager.class);
        order = new TextView(this);
        order.setTextSize(28);
        order.setGravity(Gravity.CENTER);
        setContentView(order);
        render(getIntent());
        if (manager != null) { manager.registerDisplayListener(listener, null); }
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        render(intent);
    }

    private void render(Intent intent) {
        String value = intent.getStringExtra(EXTRA_ORDER);
        order.setText(value == null ? "欢迎 / Welcome" : value);
    }

    // 中文：在主线程关闭同一进程中的副屏 Activity；不控制其他应用或其他进程。
    // EN: Finish the secondary activity on the main thread in the same process; no control of other apps or processes.
    public static void finishIfRunning() {
        SecondaryPageActivity activity = instance.get();
        if (activity != null && !activity.isFinishing()) { activity.finish(); }
    }

    @Override protected void onDestroy() {
        if (manager != null) { manager.unregisterDisplayListener(listener); }
        if (instance.get() == this) { instance = new WeakReference<>(null); }
        super.onDestroy();
    }
}
