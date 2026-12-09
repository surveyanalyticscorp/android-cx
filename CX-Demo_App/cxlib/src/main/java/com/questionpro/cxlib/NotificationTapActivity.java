package com.questionpro.cxlib;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;

import com.questionpro.cxlib.model.Intercept;

/**
 * Invisible target of a NOTIFICATION intercept tap: queues the survey, opens the host app
 * normally, and lets SurveyLaunchGate show the survey once the app's screens have settled.
 */
public class NotificationTapActivity extends Activity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        try {
            Intercept intercept = (Intercept) getIntent().getSerializableExtra("INTERCEPT");
            if (intercept != null) {
                CXGlobalInfo.restoreIfNeeded(this);
                // Registered here too: on a cold start the host may call init() after its first screen resumes
                SurveyLaunchGate.get().register(getApplication());
                QuestionProCX.getInstance().queueSurvey(this, intercept);
                Intent launcher = getPackageManager().getLaunchIntentForPackage(getPackageName());
                if (launcher != null) startActivity(launcher.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            }
        } catch (Exception e) {
            new CXApiHandler(this).logError(e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName(),
                    500, "/notificationTap", e, "NotificationException");
        }
        finish();
    }
}
