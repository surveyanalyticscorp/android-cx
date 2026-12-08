package com.questionpro.cxlib;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

import com.questionpro.cxlib.model.Intercept;

final class CXNotification {
    static final String CHANNEL_ID = "questionpro_cx_surveys";
    static final String META_NOTIFICATION_ICON = "com.questionpro.cxlib.notification_icon";

    private CXNotification() {}

    static boolean post(Context context, Intercept intercept) {
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return false;

        NotificationManager manager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                    new NotificationChannel(CHANNEL_ID, "Surveys", NotificationManager.IMPORTANCE_DEFAULT));
        }

        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(smallIcon(context))
                .setContentTitle(intercept.notification.title)
                .setContentText(intercept.notification.message)
                .setAutoCancel(true)
                .setContentIntent(buildTapIntent(context, intercept));
        manager.notify(intercept.id, builder.build());
        return true;
    }

    // Launcher icons render as a white square (and adaptive ones can crash API 26), so default to a monochrome SDK icon
    private static int smallIcon(Context context) {
        try {
            Bundle meta = context.getPackageManager()
                    .getApplicationInfo(context.getPackageName(), PackageManager.GET_META_DATA).metaData;
            int icon = meta != null ? meta.getInt(META_NOTIFICATION_ICON, 0) : 0;
            if (icon != 0) return icon;
        } catch (PackageManager.NameNotFoundException ignored) {}
        return R.drawable.cx_ic_notification;
    }

    // Trampoline, not the survey directly: the survey must wait for the host's splash to hand off
    private static PendingIntent buildTapIntent(Context context, Intercept intercept) {
        Intent tap = new Intent(context, NotificationTapActivity.class);
        tap.putExtra("INTERCEPT", intercept);
        tap.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);

        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) flags |= PendingIntent.FLAG_IMMUTABLE;
        return PendingIntent.getActivity(context, intercept.id, tap, flags);
    }
}
