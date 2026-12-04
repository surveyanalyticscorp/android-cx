package com.questionpro.cxlib;

import android.app.Activity;
import android.app.Application;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import androidx.annotation.NonNull;

import com.questionpro.cxlib.util.CXUtils;

public class ActivityLifecycleCallbacks implements Application.ActivityLifecycleCallbacks{

    private boolean isInForeground = true;
    private int activityStartCount;

    public ActivityLifecycleCallbacks(int activityStartCount) {
        this.activityStartCount = activityStartCount;
    }

    @Override
    public void onActivityStarted(@NonNull Activity activity) {
        if (!isInForeground && activityStartCount == 0) {
            isInForeground = true;
            // App moved to foreground
            CXUtils.printLog("Datta","App moved to foreground...");
            new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
                @Override
                public void run() {
                    try {
                        QuestionProCX.getInstance().fetchInterceptSettings();
                    }catch (Exception e){e.printStackTrace();}
                }
            }, 500);
        }
        activityStartCount++;
    }

    @Override
    public void onActivityStopped(Activity activity) {
        activityStartCount--;
        if (activityStartCount < 0) {
            activityStartCount = 0; // Safety check
        }

        if (activityStartCount == 0) {
            isInForeground = false;
            // App moved to background
            CXUtils.printLog("Datta","App moved to background...");
            QuestionProCX.getInstance().clearSession();
        }
    }

    // Known limit: a tap delivered via onNewIntent to a backgrounded activity is not covered.
    @Override
    public void onActivityCreated(Activity activity, Bundle savedInstanceState) {
        if (savedInstanceState != null || activity instanceof NotificationTapActivity) return;
        Intent intent = activity.getIntent();
        if (intent == null) return;
        String name = intent.getStringExtra(CXPush.EXTRA_EVENT_NAME);
        if (name == null || name.trim().isEmpty()) return;
        intent.removeExtra(CXPush.EXTRA_EVENT_NAME);
        QuestionProCX.getInstance().triggerNotificationEvent(name);
    }

    @Override public void onActivityResumed(Activity activity) {}
    @Override public void onActivityPaused(Activity activity) {}
    @Override public void onActivitySaveInstanceState(Activity activity, Bundle outState) {}
    @Override public void onActivityDestroyed(Activity activity) {}

}
