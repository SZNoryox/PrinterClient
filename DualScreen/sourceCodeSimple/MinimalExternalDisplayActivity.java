package com.example.dualscreen;

import android.app.Activity;
import android.app.ActivityOptions;
import android.content.Intent;

// 中文：在满足副屏可用、目标应用可启动及包可见性配置的前提下，从前台主屏 Activity 调用。
// EN: Call from the foreground main-screen activity with an available secondary, launchable target and package visibility configured.
public class MinimalExternalDisplayActivity extends Activity {
    public void openExternalAppMinimal(String packageName) {
        int displayId = 2; //only for DP11
        // 中文：DP11 固定副屏编号；调用前已满足副屏可用且目标应用可启动的前提。
        // EN: Fixed secondary ID for DP11; the secondary must be available and the target app launchable.
        Intent intent = getPackageManager().getLaunchIntentForPackage(packageName);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        ActivityOptions options = ActivityOptions.makeBasic();
        options.setLaunchDisplayId(displayId);
        startActivity(intent, options.toBundle());
    }
}
