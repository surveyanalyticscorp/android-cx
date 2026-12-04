package com.questionpro.cxlib;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.util.Log;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

import java.util.concurrent.atomic.AtomicInteger;

/** Builds and posts survey-push notifications for {@link QuestionProCX}. */
final class CXNotifications {
    static final String DEFAULT_CHANNEL_ID = "qp_cx_surveys";
    private static final String LOG_TAG = "QuestionProCX";

    private static final AtomicInteger requestCodes = new AtomicInteger((int) System.currentTimeMillis());
    private static final AtomicInteger notificationIds = new AtomicInteger((int) System.currentTimeMillis());

    private CXNotifications() {
    }

    static boolean handlePush(Context ctx, CXPush push) {
        if (push == null) return false;
        Context app = ctx.getApplicationContext();
        NotificationManagerCompat manager = NotificationManagerCompat.from(app);
        if (!manager.areNotificationsEnabled()) {
            Log.d(LOG_TAG, "Notifications disabled, survey push not shown: " + push.getEventName());
            return true;
        }
        try {
            manager.notify(notificationIds.incrementAndGet(), builder(app, push, ensureDefaultChannel(app)).build());
        } catch (SecurityException e) {
            Log.w(LOG_TAG, "POST_NOTIFICATIONS not granted, survey push not shown: " + push.getEventName(), e);
        }
        return true;
    }

    static NotificationCompat.Builder builder(Context ctx, CXPush push) {
        Context app = ctx.getApplicationContext();
        return builder(app, push, ensureDefaultChannel(app));
    }

    static NotificationCompat.Builder builder(Context ctx, CXPush push, String channelId) {
        Context app = ctx.getApplicationContext();
        CharSequence title = push.getTitle() != null
                ? push.getTitle()
                : app.getApplicationInfo().loadLabel(app.getPackageManager());

        Intent tap = new Intent(app, NotificationTapActivity.class)
                .putExtra(CXPush.EXTRA_EVENT_NAME, push.getEventName());
        int flags = PendingIntent.FLAG_UPDATE_CURRENT
                | (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M ? PendingIntent.FLAG_IMMUTABLE : 0);
        PendingIntent contentIntent = PendingIntent.getActivity(app, requestCodes.incrementAndGet(), tap, flags);

        NotificationCompat.Builder builder = new NotificationCompat.Builder(app, channelId)
                .setSmallIcon(app.getApplicationInfo().icon != 0
                        ? app.getApplicationInfo().icon
                        : android.R.drawable.ic_dialog_info)
                .setContentTitle(title)
                .setAutoCancel(true)
                .setContentIntent(contentIntent);
        if (push.getBody() != null) builder.setContentText(push.getBody());
        return builder;
    }

    private static String ensureDefaultChannel(Context app) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationManager nm = app.getSystemService(NotificationManager.class);
            if (nm != null) {
                nm.createNotificationChannel(new NotificationChannel(
                        DEFAULT_CHANNEL_ID, "Surveys", NotificationManager.IMPORTANCE_DEFAULT));
            }
        }
        return DEFAULT_CHANNEL_ID;
    }
}
