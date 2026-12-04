package com.questionpro.cxlib;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;

/** Invisible trampoline: hands a tapped survey notification's event name to the SDK, then finishes. */
public class NotificationTapActivity extends Activity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        String name = getIntent() == null ? null : getIntent().getStringExtra(CXPush.EXTRA_EVENT_NAME);
        if (savedInstanceState == null && name != null && !name.trim().isEmpty()) {
            QuestionProCX.getInstance().triggerNotificationEvent(name);
        }

        if (isTaskRoot()) {
            Intent launch = getPackageManager().getLaunchIntentForPackage(getPackageName());
            if (launch != null) startActivity(launch);
        }
        finish();
    }
}
