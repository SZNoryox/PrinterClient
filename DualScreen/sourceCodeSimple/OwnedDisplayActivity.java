package com.example.dualscreen;

import android.app.Activity;
import android.app.Presentation;
import android.hardware.display.DisplayManager;
import android.media.MediaRouter;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Display;
import android.view.Gravity;
import android.widget.TextView;

// 中文：方案 2-B 的主屏 Activity 参考；字段和方法管理副屏 Presentation 窗口。
// EN: Scenario 2-B main-screen activity reference; these fields and methods manage the secondary Presentation window.
public class OwnedDisplayActivity extends Activity {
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

    private DisplayManager displayManager;
    private Presentation secondaryPresentation;
    private TextView secondaryText;
    private String latestOrder = "订单金额 / Order total: 0.00";
    private boolean displayReleased;

    private final DisplayManager.DisplayListener displayListener = new DisplayManager.DisplayListener() {
        @Override public void onDisplayAdded(int id) { }
        @Override public void onDisplayChanged(int id) {
            if (secondaryPresentation != null && secondaryPresentation.getDisplay().getDisplayId() == id) {
                Display display = displayManager.getDisplay(id);
                if (display == null || !display.isValid() || display.getState() == Display.STATE_OFF
                        || (display.getFlags() & Display.FLAG_PRIVATE) != 0
                        || (display.getFlags() & Display.FLAG_PRESENTATION) == 0) { hideSecondaryContent(); }
            }
        }
        @Override public void onDisplayRemoved(int id) {
            if (secondaryPresentation != null && secondaryPresentation.getDisplay().getDisplayId() == id) {
                hideSecondaryContent();
            }
        }
    };

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        // 中文：在此处保留主屏 Activity 的布局初始化和业务初始化。
        // EN: Keep the main-screen activity layout and business initialization here.
        displayManager = getSystemService(DisplayManager.class);
        if (displayManager != null) {
            displayManager.registerDisplayListener(displayListener, new Handler(Looper.getMainLooper()));
        }
    }

    public void showSecondaryOrder(int displayId, String orderText) {
        checkDisplayThread();
        if (displayReleased || isFinishing() || isDestroyed()) {
            throw new IllegalStateException("主屏 Activity 已结束 / Main-screen activity has finished");
        }
        Display display = requireSecondaryDisplay(displayId);
        if ((display.getFlags() & Display.FLAG_PRESENTATION) == 0) {
            throw new IllegalStateException("目标副屏不支持 Presentation / Target secondary display lacks Presentation support");
        }
        updateSecondaryOrder(orderText);
        if (secondaryPresentation != null && secondaryPresentation.isShowing()
                && secondaryPresentation.getDisplay().getDisplayId() == displayId) { return; }
        hideSecondaryContent();
        final Presentation created = new Presentation(this, display) {
            @Override protected void onCreate(Bundle state) {
                super.onCreate(state);
                // 中文：使用当前 Presentation 的 Context 创建新的副屏 View。
                // EN: Create a new secondary view with the current Presentation's context.
                TextView view = new TextView(getContext());
                view.setTextSize(28);
                view.setGravity(Gravity.CENTER);
                view.setText(latestOrder);
                setContentView(view);
                secondaryText = view;
            }
        };
        secondaryPresentation = created;
        created.setOnDismissListener(dialog -> {
            if (secondaryPresentation == created) { secondaryPresentation = null; secondaryText = null; }
        });
        try { created.show(); }
        catch (RuntimeException error) { hideSecondaryContent(); throw error; }
    }

    public void updateSecondaryOrder(String orderText) {
        checkDisplayThread();
        if (displayReleased) { throw new IllegalStateException("副屏窗口管理已释放 / Secondary-window management released"); }
        if (orderText == null) { throw new IllegalArgumentException("订单文本不能为空 / Order text must not be null"); }
        latestOrder = orderText;
        if (secondaryText != null) { secondaryText.setText(latestOrder); }
    }

    public void hideSecondaryContent() {
        checkDisplayThread();
        Presentation old = secondaryPresentation;
        secondaryPresentation = null;
        secondaryText = null;
        if (old != null) { old.dismiss(); }
    }

    private void checkDisplayThread() {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            throw new IllegalStateException("请在主线程操作 / Call on the main thread");
        }
    }

    @Override protected void onDestroy() {
        displayReleased = true;
        try { hideSecondaryContent(); }
        finally {
            if (displayManager != null) { displayManager.unregisterDisplayListener(displayListener); }
            super.onDestroy();
        }
    }

    // 中文：路径 A 从媒体路由取屏，并复用当前主屏 Activity 的显示、更新和关闭方法。
    // EN: Method A obtains the display from the media route and reuses the current main-screen activity show/update/cleanup methods.
    public void showUsingMediaRoute(String orderText) {
        checkDisplayThread();
        Display selected = findSingleSecondaryDisplay();
        MediaRouter router = getSystemService(MediaRouter.class);
        MediaRouter.RouteInfo route = router == null ? null
                : router.getSelectedRoute(MediaRouter.ROUTE_TYPE_LIVE_VIDEO);
        Display routed = route == null ? null : route.getPresentationDisplay();
        if (routed == null || routed.getDisplayId() != selected.getDisplayId()) {
            throw new IllegalStateException("媒体路由未匹配目标副屏 / Media route does not match target secondary");
        }
        showSecondaryOrder(routed.getDisplayId(), orderText);
    }
}
