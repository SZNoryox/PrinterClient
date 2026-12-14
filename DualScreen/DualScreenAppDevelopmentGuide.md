# 双屏应用开发指南 / Dual-screen App Development Guide

本文面向一块主屏、一块副屏的 Android 双屏异显设备。主屏控制应用可将另一个应用启动到副屏，也可在同一应用内创建主屏和副屏界面。下文按两种方案说明配置、关键代码、调用与验证。

This guide assumes an Android device with one main display and one independent secondary display. The main-screen app can launch another app on secondary or create both interfaces within one app. The following sections cover configuration, key code, invocation and verification for these two scenarios.

配套文件 / Companion files：[参考源码 / Reference source](sourceCodeSimple/) · [双屏效果演示 v10 / Dual-screen demonstration v10](dualscreen-v10.apk)

## 目录 / Contents

- [1. 对象与方案选择 / Objects and scenario selection](#choose)
- [2. 接入条件与副屏识别 / Integration requirements and secondary display identification](#shared)
- [3. 方案 1：副屏运行另一个应用 / Another app on secondary](#external)
- [4. 方案 2：同一个应用控制两块屏 / One app controls both displays](#owned)
  - [4.2 A：MediaRouter + Presentation](#method-a)
  - [4.3 B：DisplayManager + Presentation（推荐 / recommended）](#method-b)
  - [4.4 C：ActivityOptions + Activity](#method-c)
- [5. 功能验证与排查 / Verification and troubleshooting](#verify)
- [6. 完整源码参考 / Complete source references](#source)

<a id="choose"></a>
## 1. 对象与方案选择 / Objects and scenario selection

### 　1.1 术语与操作对象 / Terms and operation targets

| 名称 / Term | 本文含义 / Meaning in this guide |
|---|---|
| 主屏控制应用 / Control app | 安装在设备上、从主屏发起显示操作的应用 / The installed app that initiates display actions from the main screen |
| 主屏 Activity / Main-screen activity | 主屏控制应用中发起选屏、启动或更新操作的 Activity / The activity within the control app that selects displays, launches activities or updates content |
| 目标应用 / Target app | 仅指方案 1 中由包名指定的另一个应用，与主屏控制应用使用不同 applicationId / The separate app selected by package name in Scenario 1, with a different applicationId |
| 副屏窗口 / Secondary window | 方案 2-A/B 中由主屏 Activity 创建的 Presentation；窗口不属于目标应用 / The Presentation created by the main-screen activity in Scenario 2-A/B; it does not belong to the target app |
| 副屏 Activity / Secondary activity | 方案 2-C 中新增的 Activity，与主屏 Activity 属于同一个应用 / The additional activity in Scenario 2-C, belonging to the same app as the main-screen activity |
| 目标副屏 / Target secondary display | 本次操作选中的 Android Display；displayId 是逻辑编号 / The Android Display selected for the current action; displayId is a logical ID |

以下“关闭副屏窗口”只指 dismiss Presentation；“结束副屏 Activity”只指 finish 对应 Activity。上述操作均不会结束方案 1 的目标应用。

“Dismiss the secondary window” means dismissing the Presentation. “Finish the secondary activity” means finishing that activity. Neither operation terminates Scenario 1's target app.

### 　1.2 按需求选择方案 / Select a scenario by requirement

| 需求 / Requirement | 方案 / Scenario | 必读 / Read |
|---|---|---|
| 副屏显示已安装的广告、支付或其他独立应用 / Show an installed advertising, payment or other separate app | 方案 1：指定目标应用包名 / Scenario 1: select the target package | 第 2、3 章 / Sections 2 and 3 |
| 设备已存在匹配的媒体路由 / A matching media route already exists | 方案 2-A：MediaRouter + Presentation / Scenario 2-A | 在 B 基础上增加 4.2 / B plus Section 4.2 |
| 主屏处理业务，副屏显示同一应用的订单、金额或二维码 / Main handles business while secondary shows the same app's order, total or QR | 方案 2-B：DisplayManager + Presentation，推荐 / Scenario 2-B, recommended | 第 2、4.1、4.3 节 / Sections 2, 4.1 and 4.3 |
| 副屏页面需要独立 Activity 生命周期或任务 / Secondary page needs a separate activity lifecycle or task | 方案 2-C：ActivityOptions + Activity / Scenario 2-C | 第 2、4.1、4.4 节 / Sections 2, 4.1 and 4.4 |

方案 1 与方案 2 分别接入即可，A/B/C 也不必全部实现。首次接入方案 2 时，优先采用 B。

Integrate only the required scenario; implementing all of A/B/C is unnecessary. Start with B for initial Scenario 2 integration.

### 　1.3 最小接入清单 / Minimum integration checklist

| 路径 / Path | 配置 → 代码 → 调用 → 验证 / Configuration → code → invocation → verification |
|---|---|
| 方案 1 完整检查版 / Scenario 1 checked | 3.1 声明目标包 → 2.2 + 3.2.1 加入主屏 Activity → 3.3.1 绑定主屏按钮 → 核对副屏 / Declare package; add selection and checked launch; bind the matching button; verify secondary |
| 方案 1 DP11 最小版 / Scenario 1 DP11 minimal | 3.1 声明目标包 → 3.2.2 加入主屏 Activity → 3.3.2 绑定主屏按钮 → 核对副屏 / Declare package; add the minimal launch; bind the matching button; verify secondary |
| A | 完成 B → 4.2 加入路由方法 → 使用匹配路由显示 → 验证路由屏与目标副屏一致 / Complete B; add route method; show through matching route; verify display identity |
| B | 2.2 选屏 → 4.3 字段、监听、生命周期和窗口方法加入主屏 Activity → 主屏业务调用 show/update/hide → 验证显示、更新和释放 / Add selection, fields, listener, lifecycle and window methods; invoke show/update/hide; verify rendering, updates and release |
| C | 4.4.1 新建并注册副屏 Activity → 主屏 Activity 加入 2.2 和 4.4.2 启动代码 → 启动/更新副屏页面 → 验证实际落屏和关闭 / Create/register secondary activity; add host selection and launch code; launch/update; verify placement and closure |

正文按接入步骤保留关键片段；第 6 章同时提供完整源码和配套 Java 文件链接，用于核对字段、方法、import 及依赖。

The body retains key excerpts in integration order. Section 6 includes the complete source and links to the companion Java files for checking fields, methods, imports and dependencies.

### 　1.4 代码放置位置与占位值 / Code placement and placeholders

import 放在 Java 文件的 package 之后、class 之前，同一文件内去重。选屏方法、启动方法及 Presentation 字段和方法放在主屏 Activity 类内。已有 onCreate/onDestroy 只合并语句，不重复声明生命周期方法。保留主屏 Activity 原有类名、基类、布局和构建配置。

Place deduplicated imports after package and before class. Add selection/launch methods and Presentation fields/methods inside the main-screen activity. Merge statements into existing onCreate/onDestroy hooks without declaring duplicate methods. Retain the main-screen activity class, superclass, layout and build configuration.

findSingleSecondaryDisplay、requireSecondaryDisplay、showSecondaryOrder 等是本文定义的本地方法，不是 SDK 方法。将所需本地方法放在同一个 Activity 类内后直接调用，无需 import 本地方法。所有显式 import 均来自公开 Android SDK 或 Java 标准库。

findSingleSecondaryDisplay, requireSecondaryDisplay and showSecondaryOrder are local methods defined in this guide, not SDK methods. Place the required local methods inside the same activity class and call them directly; local methods need no imports. All explicit imports use public Android SDK or standard Java types.

| 占位值 / Placeholder | 替换为 / Replace with |
|---|---|
| com.example.targetapp | 方案 1 目标应用的实际 applicationId；queries 和调用参数必须一致 / Actual target applicationId for Scenario 1; use the same value in queries and the launch call |
| com.example.dualscreen | 参考类的实际 Java 源码包名；路径 C 的 Manifest 和 Intent 组件全限定名同步调整；源码包名不必与 applicationId 相同 / Actual Java package for the reference classes; update C's fully qualified manifest/Intent component names; the source package may differ from applicationId |
| SecondaryPageActivity | 方案 2-C 副屏 Activity 类名；源码、Intent 组件和 Manifest 必须对应 / Secondary activity class in C; source, Intent component and manifest must agree |
| 128.00、0.00、欢迎 / Welcome | 用于说明文本更新的示例文本，不代表真实订单 / Example text for explaining updates, not real order state |

示例使用 Java 8 Lambda。若新建参考类并使用 extends Activity，添加 import android.app.Activity；若把方法合并到现有主屏 Activity，则沿用现有基类。

Examples use Java 8 lambdas. Add import android.app.Activity when creating a reference class with extends Activity; retain the existing superclass when merging methods into a main-screen activity.

<a id="shared"></a>
## 2. 接入条件与副屏识别 / Integration requirements and secondary display identification

### 　2.1 平台与线程要求 / Platform and threading requirements

本文以双屏异显配置已完成、Android 可枚举到独立副屏为前提。示例使用 min SDK 26、compile SDK 35；target SDK 按应用发布要求设置。Activity 指定屏启动要求 API 26+ 和系统 FEATURE_ACTIVITIES_ON_SECONDARY_DISPLAYS；API 29+ 使用调用资格预查询。本文的 Presentation 方法还要求目标副屏有效、状态不是 STATE_OFF、非私有且具有 FLAG_PRESENTATION。

The dual-screen configuration is assumed to expose an independent secondary Android display. Examples use min SDK 26 and compile SDK 35; set target SDK according to app release requirements. Activity display targeting requires API 26+ and FEATURE_ACTIVITIES_ON_SECONDARY_DISPLAYS, with eligibility prechecks on API 29+. The Presentation methods here also require a valid, non-private target whose state is not STATE_OFF and whose flags include FLAG_PRESENTATION.

显示操作由前台主屏 Activity 发起；窗口和 View 在主线程操作。setLaunchDisplayId 不提供后台启动豁免，也不会永久绑定目标应用的所有页面。

Initiate display actions from the foreground main-screen activity and manipulate windows/views on the main thread. setLaunchDisplayId provides no background-start exemption and does not permanently bind all pages of the target app.

### 　2.2 在主屏 Activity 中加入选屏方法 / Add selection methods to the main-screen activity

findSingleSecondaryDisplay 识别本设备唯一可用的副屏，requireSecondaryDisplay 在每次操作前重新校验其 displayId。双屏设备的副屏编号不一定是 1，重连后也可能变化，因此完整检查版不硬编码编号或按屏幕名称判断。3.2.2 的 DP11 最小版使用已确认的固定编号 2。无法识别唯一可用副屏时按异常处理，不继续显示操作。

findSingleSecondaryDisplay identifies the device's sole available secondary display; requireSecondaryDisplay revalidates its displayId before each action. The secondary ID need not be 1 and may change after reconnection, so the checked version does not hardcode it or select by display name. The DP11 minimal version in Section 3.2.2 uses the verified fixed ID 2. Treat failure to identify a sole available secondary as an error and stop the display action.

**文件顶部的标准 API import / Standard API imports at file top**

```java
import android.hardware.display.DisplayManager;
import android.view.Display;
```

<!-- CODE:selection -->
```java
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
```
<!-- END-CODE:selection -->


### 　2.3 处理操作失败 / Handle failed actions

主屏按钮或前台业务事件应捕获 RuntimeException，记录失败原因并显示操作提示。无副屏、目标包不可用或系统拒绝启动均不应显示“成功”。副屏重连后重新枚举，由业务事件决定是否恢复显示，不只凭 onDisplayAdded 自动启动目标应用。

Main-screen buttons and foreground business events should catch RuntimeException, log the cause and show an actionable message. Missing displays, unavailable packages and rejected launches must not be reported as success. Rediscover after reconnection and let business events decide whether to restore content; do not launch the target app solely from onDisplayAdded.

<a id="external"></a>
## 3. 方案 1：副屏运行另一个应用 / Another app on secondary

主屏 Activity 只负责查找目标应用入口并提交指定屏启动请求。副屏上的界面、后续跳转和业务数据由目标应用处理。

The main-screen activity resolves the target entry and submits a launch request for the selected display. The target app owns secondary-screen UI, subsequent navigation and business data.

### 　3.1 在 Manifest 声明目标包可见性 / Declare target-package visibility in the manifest

在主屏控制应用的 AndroidManifest.xml 中，将 queries 放在 manifest 下、application 外。把下面包名替换为目标应用的实际 applicationId，并在 3.3 使用相同包名。此配置只用于方案 1；Presentation 不需要该查询。

In the control app's AndroidManifest.xml, place queries under manifest and outside application. Replace the package with the target's actual applicationId and use the same value in Section 3.3. This configuration is for Scenario 1; Presentation does not need the query.

```xml
<queries>
    <package android:name="com.example.targetapp" />
</queries>
```

目标应用必须已安装、已启用，并具有已导出的桌面入口。没有桌面入口的目标应用需要明确的组件和 Intent 协议，不能根据包名猜测 Activity 类名。

The target app must be installed, enabled and expose an exported launcher entry. A target without a launcher needs an explicit component and Intent contract; the package name alone does not determine its activity class.

### 　3.2 在主屏 Activity 中加入启动方法 / Add the launch method to the main-screen activity

本节提供两种独立用法：完整检查版用于保留副屏与应用边界校验；DP11 最小版用于在已满足前提的设备上快速接入。选择一种启动方法，再使用 3.3 中与其对应的按钮调用。

This section offers two separate options: the checked version retains display and app boundary checks; the DP11 minimal version provides a short integration path when its prerequisites are satisfied. Choose one launch method and its matching button call in Section 3.3.

| 用法 / Option | 启动方法 / Launch method | 调用 / Invocation |
|---|---|---|
| 完整检查版 / Checked version | 3.2.1：openExternalApp | 3.3.1 |
| DP11 最小版 / DP11 minimal version | 3.2.2：openExternalAppMinimal | 3.3.2 |

#### 　　3.2.1 完整检查版 / Checked version

以下方法与 2.2 的两个选屏方法放在同一个主屏 Activity 类内。方法依次校验副屏、解析桌面入口、检查系统能力和调用资格，然后通过 ActivityOptions.setLaunchDisplayId 提交启动请求。

Place this method and the two Section 2.2 selection methods inside the same main-screen activity. It validates the display, resolves a launcher, checks system support and caller eligibility, then submits the request through ActivityOptions.setLaunchDisplayId.

**文件顶部的标准 API import / Standard API imports at file top**

```java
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
```

<!-- CODE:external -->
```java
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
```
<!-- END-CODE:external -->



#### 　　3.2.2 DP11 最小版：固定副屏编号 / DP11 minimal version: fixed secondary ID

适用前提：DP11 已配置双屏异显，副屏编号为 2 且可用；目标应用与主屏控制应用不同，已安装、已启用，并具有可从其他应用启动的入口；已按 3.1 声明目标包的 queries；从前台主屏 Activity 发起操作，系统允许将该应用启动到副屏。

Prerequisites: DP11 is configured for independent dual displays, with secondary display ID 2 available; the target differs from the control app, is installed and enabled, and exposes an entry launchable from another app; its package is declared in queries as shown in Section 3.1; the call originates from the foreground main-screen activity and the system permits the target to launch on secondary.

以下方法直接使用编号 2，不枚举屏幕，也不调用 2.2 的选屏方法；它省略副屏、包名、入口和启动资格的预检查。若要检测这些边界并提供操作提示，使用 3.2.1 和 3.3.1。固定编号只适用于这里约定的 DP11 配置，不作为其他设备的编号约定。

The method below uses ID 2 directly, without display enumeration or the Section 2.2 helpers. It omits prechecks for the display, package, entry and launch eligibility. Use Sections 3.2.1 and 3.3.1 when these boundaries must be checked with user feedback. The fixed ID applies only to the DP11 configuration described here, not to other devices.

**文件顶部的标准 API import / Standard API imports at file top**

```java
import android.app.ActivityOptions;
import android.content.Intent;
```

将以下方法加入现有主屏 Activity；不需要导入本地辅助类。独立完整文件：[MinimalExternalDisplayActivity.java](sourceCodeSimple/MinimalExternalDisplayActivity.java)。

Add the method to the existing main-screen activity; no local helper class import is required. Complete standalone file: [MinimalExternalDisplayActivity.java](sourceCodeSimple/MinimalExternalDisplayActivity.java).

<!-- CODE:external-minimal -->
```java
public void openExternalAppMinimal(String packageName) {
    int displayId = 2; //only for Product-DP11
    // 中文：DP11 固定副屏编号；调用前已满足副屏可用且目标应用可启动的前提。
    // EN: Fixed secondary ID for DP11; the secondary must be available and the target app launchable.
    Intent intent = getPackageManager().getLaunchIntentForPackage(packageName);
    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
    ActivityOptions options = ActivityOptions.makeBasic();
    options.setLaunchDisplayId(displayId);
    startActivity(intent, options.toBundle());
}
```
<!-- END-CODE:external-minimal -->

### 　3.3 绑定主屏按钮 / Bind a main-screen button

#### 　　3.3.1 完整检查版调用 / Checked-version invocation

在主屏 Activity 的按钮回调中执行以下调用，包名需与 3.1 的 queries 一致。以下为方法体，Log 和 Toast 的 import 放在主屏 Activity 文件顶部。副屏编号直接由 2.2 的方法识别。

Use this call in the main-screen activity's button callback, with the same package as Section 3.1. The following is a method body; place Log and Toast imports at the top of the activity file. Obtain the secondary ID directly through the Section 2.2 method.

```java
import android.util.Log;
import android.widget.Toast;
```

```java
try {
    int displayId = findSingleSecondaryDisplay().getDisplayId();
    openExternalApp("com.example.targetapp", displayId);
    Toast.makeText(this, "启动请求已提交，请核对副屏 / Launch requested; check secondary",
            Toast.LENGTH_SHORT).show();
} catch (RuntimeException error) {
    Log.e("DualScreen", "目标应用启动失败 / Target-app launch failed", error);
    Toast.makeText(this, "请检查目标应用和副屏 / Check target app and secondary display",
            Toast.LENGTH_LONG).show();
}
```

正常返回只表示启动请求已提交。验证时确认主屏 Activity 仍在主屏、目标应用界面出现在目标副屏，并继续测试目标应用后续页面、返回和重复启动。

A normal return means only that the launch request was submitted. Verify that the main-screen activity remains on main and the target app appears on the target secondary display, then test target navigation, Back and repeated launch.

#### 　　3.3.2 DP11 最小版调用 / DP11 minimal-version invocation

完成 3.1 和 3.2.2 后，在现有主屏按钮的点击回调中加入以下一行；包名必须与 queries 一致。此调用不需要获取 displayId，也不需要额外 import。

After completing Sections 3.1 and 3.2.2, add this line to the existing main-screen button's click callback, using the same package as queries. No displayId lookup or extra imports are needed.

```java
openExternalAppMinimal("com.example.targetapp");
```

最小版的正常返回仍只表示启动请求已提交。确认副屏出现目标应用界面后，再判断显示是否成功；异常处理和失败提示使用完整检查版的调用方式。

A normal return from the minimal version still means only that the launch request was submitted. Confirm the target app appears on secondary before treating display as successful; use the checked-version invocation for exception handling and failure feedback.

### 　3.4 目标应用的退出和数据更新 / Target-app exit and data updates

结束主屏 Activity、dismiss Presentation 或切换显示方案都不会自动结束目标应用。目标应用的退出、内容更新和跨应用数据传输需要目标应用支持相应协议。

Finishing the main-screen activity, dismissing a Presentation or changing display scenarios does not terminate the target app. Target exit, content updates and inter-app data transfer require a supported contract in the target app.

<a id="owned"></a>
## 4. 方案 2：同一个应用控制两块屏 / One app controls both displays

### 　4.1 选择副屏窗口或副屏 Activity / Choose a secondary window or activity

| 路径 / Method | 显示对象 / Display object | 适用条件 / Use |
|---|---|---|
| A：MediaRouter + Presentation | 副屏窗口，目标屏来自当前媒体路由 / Secondary window using the currently routed display | 已有匹配的媒体路由 / A matching route already exists |
| B：DisplayManager + Presentation（推荐） / recommended | 主屏 Activity 创建的副屏窗口 / Secondary window created by the main-screen activity | 订单、金额、图片、二维码等内容 / Orders, totals, images and QR |
| C：ActivityOptions + Activity | 同一应用的独立副屏 Activity / Separate secondary activity in the same app | 需要独立生命周期或任务 / Separate lifecycle or task required |

<a id="method-a"></a>
### 　4.2 可选 A：从当前媒体路由取屏 / Optional A: obtain the current routed display

A 与 B 共用 Presentation 窗口实现。采用 A 时，先将 4.3 的字段、监听、生命周期和窗口方法加入主屏 Activity，再加入本节路由方法；A 的显示入口为 showUsingMediaRoute。

A and B share the Presentation window implementation. For A, first add the fields, listener, lifecycle hooks and window methods from Section 4.3 to the main-screen activity, then add this section's route method. Invoke showUsingMediaRoute to display through A.

仅在产品已有匹配的 LIVE_VIDEO 路由时使用 A。下面方法要求路由的 presentationDisplay 与选中的目标副屏一致，然后调用 4.3 的 showSecondaryOrder。没有匹配路由时可显式采用 B；下面方法不会修改全局媒体路由，也不会自动回退。

Use A only when a matching LIVE_VIDEO route already exists. This method checks that the route's presentationDisplay matches the selected target, then calls showSecondaryOrder from Section 4.3. Explicitly choose B if no matching route exists; the method neither changes global routing nor silently falls back.

**文件顶部的标准 API import / Standard API imports at file top**

```java
import android.media.MediaRouter;
import android.view.Display;
```

<!-- CODE:media-route -->
```java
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
```
<!-- END-CODE:media-route -->


<a id="method-b"></a>
### 　4.3 路径 B：使用 Presentation / B: use Presentation

将 4.3 的字段、监听及方法与 2.2 的选屏方法一起放入主屏 Activity。副屏布局在 Presentation 的 onCreate 中创建，主屏 Activity 的 onCreate 继续初始化主屏布局。

Place the Section 4.3 fields/listener/methods and Section 2.2 selection methods inside the main-screen activity. Create the secondary layout in Presentation.onCreate; keep main-screen layout initialization in the main-screen activity's onCreate.

#### 　　4.3.1 加入字段和显示监听 / Add fields and the display listener

secondaryPresentation 保存当前副屏窗口引用，secondaryText 保存副屏 TextView 引用。屏幕移除、关闭、变为私有或失去 Presentation 能力时，监听隐藏副屏窗口。latestOrder 仅是当前主屏 Activity 的内存文本，不是持久订单数据。

secondaryPresentation references the current secondary window and secondaryText references its TextView. The listener hides the window on removal, power-off, private status or lost Presentation capability. latestOrder is in-memory text in the current main-screen activity, not persistent order data.

**文件顶部的标准 API import / Standard API imports at file top**

```java
import android.app.Presentation;
import android.hardware.display.DisplayManager;
import android.view.Display;
import android.widget.TextView;
```

<!-- CODE:owned-fields -->
```java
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
```
<!-- END-CODE:owned-fields -->


#### 　　4.3.2 初始化显示服务和监听 / Initialize the display service and listener

将下面显示服务与监听注册语句合并到主屏 Activity 已有的 onCreate，保留主屏布局和业务初始化；不要新增第二份 onCreate。

Merge service initialization and listener registration into the main-screen activity's existing onCreate, retaining main-screen layout and business initialization. Do not add a second onCreate.

**文件顶部的标准 API import / Standard API imports at file top**

```java
import android.hardware.display.DisplayManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
```

<!-- CODE:owned-create -->
```java
@Override protected void onCreate(Bundle state) {
    super.onCreate(state);
    // 中文：在此处保留主屏 Activity 的布局初始化和业务初始化。
    // EN: Keep the main-screen activity layout and business initialization here.
    displayManager = getSystemService(DisplayManager.class);
    if (displayManager != null) {
        displayManager.registerDisplayListener(displayListener, new Handler(Looper.getMainLooper()));
    }
}
```
<!-- END-CODE:owned-create -->


#### 　　4.3.3 创建并显示副屏窗口 / Create and show the secondary window

showSecondaryOrder 使用 Presentation 的 Context 创建副屏 TextView。替换副屏布局时，同样使用 Presentation 的 Context inflate 新 View，不要把已挂载到主屏的 View 移到副屏。方法依赖 4.3.4 和 4.3.5 中的本地方法，需一起加入主屏 Activity。

showSecondaryOrder creates a secondary TextView with the Presentation context. Inflate any replacement layout with that same context and create a new view; do not move a view already attached to main. Add the local methods in Sections 4.3.4 and 4.3.5 to the main-screen activity as dependencies.

**文件顶部的标准 API import / Standard API imports at file top**

```java
import android.app.Presentation;
import android.os.Bundle;
import android.view.Display;
import android.view.Gravity;
import android.widget.TextView;
```

<!-- CODE:owned-show -->
```java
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
```
<!-- END-CODE:owned-show -->


主屏业务事件在 try/catch 中调用 `showSecondaryOrder(findSingleSecondaryDisplay().getDisplayId(), orderText)`。orderText 由当前业务数据生成；128.00 仅用于说明调用格式。重复显示时更新现有窗口；副屏重连后再次调用时重新识别副屏，不复用旧编号。

From a main-screen business event, call `showSecondaryOrder(findSingleSecondaryDisplay().getDisplayId(), orderText)` inside try/catch. Generate orderText from current business data; 128.00 is only an invocation example. Repeated display requests update the existing window. Rediscover the secondary display for a new request after reconnection instead of reusing an old ID.

#### 　　4.3.4 更新副屏内容与检查线程 / Update secondary content and check the thread

在主线程调用 updateSecondaryOrder(orderText)：副屏窗口存在时更新 TextView，副屏窗口未显示时仅保存内存文本，不会自动创建窗口。后台回调先用 Activity.runOnUiThread 或主线程 Handler 派发，并丢弃主屏 Activity 销毁后到达的回调。订单标识、异步回调顺序和持久状态由业务数据层管理。

Call updateSecondaryOrder(orderText) on main. It updates the TextView when the secondary window exists; without a displayed window it only stores in-memory text and does not create a window. Dispatch background callbacks through Activity.runOnUiThread or a main Handler and discard callbacks arriving after the main-screen activity is destroyed. The business model manages order identity, callback ordering and persistence.

**文件顶部的标准 API import / Standard API imports at file top**

```java
import android.os.Looper;
```

<!-- CODE:owned-update -->
```java
public void updateSecondaryOrder(String orderText) {
    checkDisplayThread();
    if (displayReleased) { throw new IllegalStateException("副屏窗口管理已释放 / Secondary-window management released"); }
    if (orderText == null) { throw new IllegalArgumentException("订单文本不能为空 / Order text must not be null"); }
    latestOrder = orderText;
    if (secondaryText != null) { secondaryText.setText(latestOrder); }
}

private void checkDisplayThread() {
    if (Looper.myLooper() != Looper.getMainLooper()) {
        throw new IllegalStateException("请在主线程操作 / Call on the main thread");
    }
}
```
<!-- END-CODE:owned-update -->


#### 　　4.3.5 隐藏副屏窗口 / Hide the secondary window

主屏业务结束或需要暂时隐藏副屏内容时，调用 hideSecondaryContent()。方法只 dismiss Presentation 并清空窗口/View 引用，不结束主屏 Activity，不结束副屏 Activity，也不结束目标应用。之后可再次调用 showSecondaryOrder 显示副屏窗口。

Call hideSecondaryContent() when a transaction ends or secondary content should be hidden. It dismisses only the Presentation and clears window/view references; it does not finish the main-screen activity, secondary activity or target app. A later showSecondaryOrder call can show the window again.

**文件顶部的标准 API import / Standard API imports at file top**

```java
import android.app.Presentation;
```

<!-- CODE:owned-hide -->
```java
public void hideSecondaryContent() {
    checkDisplayThread();
    Presentation old = secondaryPresentation;
    secondaryPresentation = null;
    secondaryText = null;
    if (old != null) { old.dismiss(); }
}
```
<!-- END-CODE:owned-hide -->


#### 　　4.3.6 主屏 Activity 销毁时释放资源 / Release resources when the main-screen activity is destroyed

将下面清理语句合并到主屏 Activity 已有的 onDestroy。主屏 Activity 失焦不等于业务结束，副屏获得焦点时不应直接在主屏 onPause 中无条件关闭副屏内容。

Merge this cleanup into the main-screen activity's existing onDestroy. Main-screen focus loss does not end a transaction; do not unconditionally close secondary content in main-screen onPause merely because secondary gains focus.

**文件顶部的标准 API import / Standard API imports at file top**

本段不新增 import，使用前文已声明的类型。 / No new imports; this excerpt uses types already declared above.

<!-- CODE:owned-destroy -->
```java
@Override protected void onDestroy() {
    displayReleased = true;
    try { hideSecondaryContent(); }
    finally {
        if (displayManager != null) { displayManager.unregisterDisplayListener(displayListener); }
        super.onDestroy();
    }
}
```
<!-- END-CODE:owned-destroy -->


配置变化或进程回收后重建的主屏 Activity 不会自动恢复上述内存字段和副屏窗口。需要恢复订单展示时，先从业务数据层取得有效订单，再在主屏 Activity 回到前台后重新选屏并调用 showSecondaryOrder。不要把示例默认文字当作恢复后的订单。

A main-screen activity recreated after configuration change or process reclamation does not automatically restore these fields or the secondary window. To restore an order display, load a valid order from the business model, then rediscover and call showSecondaryOrder after the main-screen activity returns to foreground. Do not treat sample default text as a restored order.

<a id="method-c"></a>
### 　4.4 可选 C：使用独立副屏 Activity / Optional C: use a separate secondary activity

#### 　　4.4.1 新建并注册副屏 Activity / Create and register the secondary activity

在主屏控制应用的源码包中新增 SecondaryPageActivity，完整代码见 6.3；在同一应用 Manifest 的 application 内注册下面节点。Activity 类全限定名、4.4.2 中的 Intent 组件名和源码 package 必须一致。taskAffinity 使用主屏控制应用的专用任务标识，避免与主屏任务混淆。

Add SecondaryPageActivity to the control app's source package; Section 6.3 supplies the complete code. Register this node inside application in the same app's manifest. Match the fully qualified activity name, Section 4.4.2 Intent component and source package. Use an app-specific secondary taskAffinity to distinguish the secondary task from the main task.

```xml
<activity android:name="com.example.dualscreen.SecondaryPageActivity"
    android:exported="false"
    android:resizeableActivity="true"
    android:launchMode="singleTask"
    android:taskAffinity="com.example.dualscreen.secondary"
    android:excludeFromRecents="true" />
```

#### 　　4.4.2 从主屏 Activity 启动或更新副屏页面 / Launch or update the page from main

以下是主屏 Activity 的事件方法体，targetDisplayId 通过 findSingleSecondaryDisplay().getDisplayId() 获取；依赖 2.2 的选屏方法。order_text 是传给副屏页面的文本字段，示例金额替换为业务文本。将 Intent 类名替换为 4.4.1 注册的实际副屏 Activity 全限定名。

The following event-method body runs in the main-screen activity. Obtain targetDisplayId through findSingleSecondaryDisplay().getDisplayId() using the Section 2.2 selection methods. order_text carries text to the secondary page; replace the sample amount with business content. Set the Intent class name to the actual secondary activity registered in Section 4.4.1.

**文件顶部的标准 API import / Standard API imports at file top**

```java
import android.app.ActivityManager;
import android.app.ActivityOptions;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.view.Display;
```

<!-- CODE:owned-page -->
```java
Display display = requireSecondaryDisplay(targetDisplayId);
Intent intent = new Intent().setClassName(this, "com.example.dualscreen.SecondaryPageActivity")
        .putExtra("order_text", "订单金额 / Order total: 128.00")
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
if (!getPackageManager().hasSystemFeature(PackageManager.FEATURE_ACTIVITIES_ON_SECONDARY_DISPLAYS)) {
    throw new IllegalStateException("系统不支持副屏 Activity / Secondary-display activities unsupported");
}
if (Build.VERSION.SDK_INT >= 29) {
    ActivityManager manager = getSystemService(ActivityManager.class);
    if (manager == null || !manager.isActivityStartAllowedOnDisplay(this, display.getDisplayId(), intent)) {
        throw new SecurityException("无副屏启动资格 / Not eligible to launch on the secondary display");
    }
}
ActivityOptions options = ActivityOptions.makeBasic();
options.setLaunchDisplayId(display.getDisplayId());
startActivity(intent, options.toBundle());
```
<!-- END-CODE:owned-page -->


首次启动后核对副屏 Activity 的实际承载屏。后续请求通过 singleTask 的 onNewIntent 更新文字，仍需确认页面位于本设备副屏；此参考不提供任务跨屏迁移。

After the first launch, verify the actual display hosting the secondary activity. Subsequent requests update text through singleTask/onNewIntent; still confirm that the page remains on this device's secondary display. This reference does not implement task migration between displays.

#### 　　4.4.3 结束副屏 Activity / Finish the secondary activity

副屏 Activity 内部调用 finish() 结束当前页面。主屏 Activity 可以在主线程调用 SecondaryPageActivity.finishIfRunning()，结束同一进程中的副屏 Activity；若调整页面类名，关闭调用中的类名也要同步调整。该方法不等待销毁完成，不适用于跨进程或跨应用控制。

Call finish() inside the secondary activity to end that page. On main, the main-screen activity can call SecondaryPageActivity.finishIfRunning() to finish the same-process secondary activity. Update that class reference when renaming the page. This method does not await destruction and does not control other processes or apps.

该关闭调用使用 6.3 链接的同包页面类，不需要 import 非标准类。主屏 Activity 的 onDestroy 应按页面归属调用关闭入口；hideSecondaryContent 只释放 Presentation，不能替代副屏 Activity 的 finish。

The close call uses the same-package page linked in Section 6.3 and needs no nonstandard import. Invoke the close hook from main-screen onDestroy according to page ownership. hideSecondaryContent only releases a Presentation and cannot substitute for finishing the secondary activity.

参考页面在 onCreate 拒绝主屏和无效屏，但 onNewIntent 仅更新文本，未重新校验预期副屏。接入时必须验证重复启动后的实际落屏，不能仅凭文字更新判断启动位置正确。

The reference page rejects main/invalid displays in onCreate, but onNewIntent only updates text without rechecking the expected secondary display. Verify actual placement on repeated launch; a text update alone does not prove correct display placement.

<a id="verify"></a>
## 5. 功能验证与排查 / Verification and troubleshooting

### 　5.1 按方案验证 / Verify each scenario

| 范围 / Scope | 验证内容 / Checks |
|---|---|
| 方案 1 / Scenario 1 | 主屏 Activity 保持在主屏，目标应用在目标副屏；验证后续页面、返回、重复启动及退出协议 / Main-screen activity stays on main; target app is on target secondary; verify navigation, Back, relaunch and exit contract |
| A/B | 使用真实数据显示→更新→隐藏→再次显示；主屏 Activity 销毁后窗口和监听已释放；重建恢复由业务层重新发起 / Real-data show/update/hide/reopen; window/listener released on main-screen destruction; business model initiates restoration |
| C | 副屏 Activity 实际落屏正确，重复 Intent 更新正常，主屏 Activity 调用关闭入口和屏幕移除清理有效 / Correct actual placement, repeated-Intent updates, the close hook called from the main-screen activity and display-removal cleanup |
| 共同 / Shared | 副屏关闭或不可用、断连/重连、错误包名、资格拒绝、字体和实际尺寸 / Secondary off/unavailable, reconnect, invalid package, eligibility rejection, fonts and physical sizing |

分别记录“请求已提交”和“实际图像已显示”。关闭副屏窗口后可能露出副屏上原有的目标应用任务；露出旧任务不表示目标应用被重新启动。

Record request submission and actual visible output separately. Dismissing a secondary window may expose an existing target-app task; exposing that task does not mean the target app was relaunched.

### 　5.2 定位问题 / Troubleshoot issues

| 现象 / Symptom | 优先核对 / First checks |
|---|---|
| 没有可用副屏 / No available secondary | 异显配置、Display 枚举、电源、有效性及 private 标志 / Independent-display configuration, enumeration, power, validity and private flag |
| 目标包解析失败 / Target resolution fails | 目标 applicationId、queries、安装/启用状态、exported 桌面入口 / Target applicationId, queries, installed/enabled state and exported launcher |
| 指定屏启动被拒绝 / Targeted launch rejected | 系统 feature、主屏 Activity 前台状态、API29+资格及目标配置 / System feature, foreground main-screen activity, eligibility and target configuration |
| 副屏内容未显示或未更新 / Missing or stale secondary content | Presentation Context、主线程、业务数据、窗口覆盖/释放、实际承载屏 / Presentation context, main thread, business data, occlusion/release and actual hosting display |

```sh
adb -s SERIAL shell pm list features
adb -s SERIAL shell dumpsys display
adb -s SERIAL shell dumpsys activity activities
```

SERIAL 替换为设备实际序列号。结合主屏控制应用和目标应用的日志，区分入口解析、启动请求、窗口创建、业务数据与实际显示问题。

Replace SERIAL with the device serial. Use control-app and target-app logs to distinguish entry resolution, launch submission, window creation, business data and actual display issues.

<a id="source"></a>
## 6. 完整源码参考 / Complete source references

下列完整文件组合了正文中的字段、监听和方法。ExternalDisplayActivity 和 OwnedDisplayActivity 是主屏 Activity 的实现参考，可将所需成员加入现有主屏 Activity。SecondaryPageActivity 是路径 C 的副屏页面，需要在同一应用中新建并注册。

The complete files combine the fields, listeners and methods from the body. ExternalDisplayActivity and OwnedDisplayActivity are main-screen implementation references; add the required members to the existing main-screen activity. SecondaryPageActivity is C's secondary page and must be created and registered in the same app.

<a id="ref-1"></a>
### 　6.1 方案 1：主屏启动目标应用 / Scenario 1: launch the target app from main

[源码文件 / Source file: ExternalDisplayActivity.java](sourceCodeSimple/ExternalDisplayActivity.java)

<!-- FILE:ExternalDisplayActivity.java -->
```java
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
```
<!-- END-FILE:ExternalDisplayActivity.java -->

<a id="ref-2"></a>
### 　6.2 方案 2-A/B：主屏管理副屏窗口 / Scenario 2-A/B: manage the secondary window from main

[源码文件 / Source file: OwnedDisplayActivity.java](sourceCodeSimple/OwnedDisplayActivity.java)

<!-- FILE:OwnedDisplayActivity.java -->
```java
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
```
<!-- END-FILE:OwnedDisplayActivity.java -->

<a id="ref-3"></a>
### 　6.3 方案 2-C：副屏 Activity / Scenario 2-C: secondary activity

[源码文件 / Source file: SecondaryPageActivity.java](sourceCodeSimple/SecondaryPageActivity.java)

<!-- FILE:SecondaryPageActivity.java -->
```java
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
```
<!-- END-FILE:SecondaryPageActivity.java -->

