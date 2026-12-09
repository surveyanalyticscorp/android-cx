package com.questionpro.cxlib;

import android.app.Activity;
import android.app.Application;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import com.questionpro.cxlib.model.Intercept;

import java.lang.ref.WeakReference;

/**
 * Holds a survey until the host app's foreground screen has stayed resumed long enough,
 * so a splash screen that hands off to another screen does not cover the survey.
 */
final class SurveyLaunchGate implements Application.ActivityLifecycleCallbacks {
    static final long SETTLE_MS = 500;
    // ponytail: fixed guess at the longest splash (demo splash is 3s); make it configurable if hosts ship longer ones
    static final long LAUNCHER_SETTLE_MS = 4000;

    private static SurveyLaunchGate instance;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean registered;
    private Intercept pending;
    private String pendingUrl;
    private WeakReference<Activity> resumed;
    private long resumedAt;
    private boolean resumedIsLauncher;

    private final Runnable fire = new Runnable() {
        @Override
        public void run() {
            Activity activity = resumed != null ? resumed.get() : null;
            Intercept intercept = pending;
            if (activity == null || activity.isFinishing() || intercept == null) return;
            pending = null;
            QuestionProCX.getInstance().launchSurvey(activity, intercept, pendingUrl);
        }
    };

    static synchronized SurveyLaunchGate get() {
        if (instance == null) instance = new SurveyLaunchGate();
        return instance;
    }

    synchronized void register(Application app) {
        if (registered) return;
        app.registerActivityLifecycleCallbacks(this);
        registered = true;
    }

    void request(Intercept intercept, String surveyUrl) {
        pending = intercept;
        pendingUrl = surveyUrl;
        schedule();
    }

    @Override
    public void onActivityResumed(Activity activity) {
        if (activity instanceof InteractionActivity) return;
        resumed = new WeakReference<>(activity);
        resumedAt = SystemClock.uptimeMillis();
        resumedIsLauncher = isLauncher(activity);
        schedule();
    }

    @Override
    public void onActivityPaused(Activity activity) {
        if (resumed != null && resumed.get() == activity) {
            resumed = null;
            handler.removeCallbacks(fire);
        }
    }

    private void schedule() {
        handler.removeCallbacks(fire);
        if (pending == null || resumed == null || resumed.get() == null) return;
        long settle = resumedIsLauncher ? LAUNCHER_SETTLE_MS : SETTLE_MS;
        long wait = settle - (SystemClock.uptimeMillis() - resumedAt);
        handler.postDelayed(fire, Math.max(0, wait));
    }

    private static boolean isLauncher(Activity activity) {
        try {
            PackageManager pm = activity.getPackageManager();
            Intent launch = pm.getLaunchIntentForPackage(activity.getPackageName());
            if (launch == null || launch.getComponent() == null) return false;
            ComponentName component = launch.getComponent();
            // Launcher may be an activity-alias; compare against the real activity
            ActivityInfo info = pm.getActivityInfo(component, 0);
            String target = info.targetActivity != null ? info.targetActivity : component.getClassName();
            return activity.getClass().getName().equals(target);
        } catch (Exception e) {
            return false;
        }
    }

    @Override public void onActivityCreated(Activity activity, Bundle savedInstanceState) {}
    @Override public void onActivityStarted(Activity activity) {}
    @Override public void onActivityStopped(Activity activity) {}
    @Override public void onActivitySaveInstanceState(Activity activity, Bundle outState) {}
    @Override public void onActivityDestroyed(Activity activity) {}
}
