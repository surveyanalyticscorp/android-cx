package com.questionpro.cxlib;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.app.Application;
import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

import androidx.core.app.NotificationCompat;
import androidx.test.core.app.ApplicationProvider;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.LooperMode;
import org.robolectric.shadows.ShadowLog;
import org.robolectric.shadows.ShadowNotificationManager;
import org.robolectric.shadows.ShadowPendingIntent;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
@LooperMode(LooperMode.Mode.PAUSED)
public class HandlePushTest {

    private Application app;
    private NotificationManager nm;
    private ShadowNotificationManager shadowNm;
    private QuestionProCX cx;
    private int originalIcon;

    @Before
    public void setUp() {
        app = ApplicationProvider.getApplicationContext();
        nm = (NotificationManager) app.getSystemService(Context.NOTIFICATION_SERVICE);
        shadowNm = shadowOf(nm);
        shadowNm.setNotificationsEnabled(true);
        cx = QuestionProCX.getInstance();
        ShadowLog.clear();
        originalIcon = app.getApplicationInfo().icon;
    }

    @After
    public void restoreIcon() {
        app.getApplicationInfo().icon = originalIcon;
    }

    private static Map<String, String> payload(String event, String title, String body) {
        Map<String, String> m = new HashMap<>();
        if (event != null) m.put("event_name", event);
        if (title != null) m.put("title", title);
        if (body != null) m.put("body", body);
        return m;
    }

    private static <T> T onWorker(Callable<T> task) throws Exception {
        ExecutorService ex = Executors.newSingleThreadExecutor();
        try {
            return ex.submit(task).get(10, TimeUnit.SECONDS);
        } finally {
            ex.shutdownNow();
        }
    }

    private static CXPush push(String event) {
        return CXPush.fromData(payload(event, null, null));
    }

    @Test
    public void parsePush_returnsFieldsWithoutMutatingInput_whenCalledConcurrently() throws Exception {
        final Map<String, String> data = Collections.unmodifiableMap(
                payload("employee_index", "Survey", "Tell us more"));
        Map<String, String> before = new HashMap<>(data);
        ExecutorService ex = Executors.newFixedThreadPool(2);
        try {
            Callable<CXPush> call = () -> cx.parsePush(data);
            java.util.concurrent.Future<CXPush> a = ex.submit(call);
            java.util.concurrent.Future<CXPush> b = ex.submit(call);
            for (CXPush p : new CXPush[]{a.get(10, TimeUnit.SECONDS), b.get(10, TimeUnit.SECONDS)}) {
                assertEquals("employee_index", p.getEventName());
                assertEquals("Survey", p.getTitle());
                assertEquals("Tell us more", p.getBody());
            }
        } finally {
            ex.shutdownNow();
        }
        assertEquals(before, data);
    }

    @Test
    public void handlePush_returnsFalse_whenEventNameMissingOrBlank() {
        assertFalse(cx.handlePush(app, payload(null, "Survey", null)));
        assertFalse(cx.handlePush(app, payload("   ", null, null)));
        assertFalse(cx.handlePush(app, null));
        assertEquals(0, shadowNm.size());
    }

    @Test
    public void handlePush_postsDefaultNotificationFromWorkerWithoutInit() throws Exception {
        final Map<String, String> data = payload("employee_index", "Survey", "Tell us more");
        boolean handled = onWorker(() -> cx.handlePush(app, data));

        assertTrue(handled);
        assertEquals(1, shadowNm.size());
        Notification n = shadowNm.getAllNotifications().get(0);
        assertEquals("qp_cx_surveys", n.getChannelId());
        assertEquals("Survey", n.extras.getCharSequence(Notification.EXTRA_TITLE).toString());
        assertEquals("Tell us more", n.extras.getCharSequence(Notification.EXTRA_TEXT).toString());

        // nothing launched before the tap
        assertNull(shadowOf(app).getNextStartedActivity());

        ShadowPendingIntent spi = shadowOf(n.contentIntent);
        Intent saved = spi.getSavedIntent();
        assertEquals(NotificationTapActivity.class.getName(), saved.getComponent().getClassName());
        assertEquals("employee_index", saved.getStringExtra(CXPush.EXTRA_EVENT_NAME));
        assertTrue((spi.getFlags() & PendingIntent.FLAG_IMMUTABLE) != 0);
    }

    @Test
    public void handlePush_postsWithFallbackIcon_whenAppIconIsZero() {
        app.getApplicationInfo().icon = 0;
        assertTrue(cx.handlePush(app, payload("employee_index", null, null)));

        assertEquals(1, shadowNm.size());
        assertEquals(android.R.drawable.ic_dialog_info, shadowNm.getAllNotifications().get(0).icon);
    }

    @Test
    public void handlePush_returnsTrueAndLogsWithoutPosting_whenNotificationsDisabled() {
        shadowNm.setNotificationsEnabled(false);

        assertTrue(cx.handlePush(app, payload("employee_index", null, null)));

        assertEquals(0, shadowNm.size());
        boolean logged = false;
        for (ShadowLog.LogItem item : ShadowLog.getLogs()) {
            if (item.msg.equals("Notifications disabled, survey push not shown: employee_index")) logged = true;
        }
        assertTrue(logged);
    }

    @Test
    public void notificationBuilder_createsDefaultChannelAndUsesAppDefaults_onApi26AndAbove() {
        assertNull(nm.getNotificationChannel("qp_cx_surveys"));
        app.getApplicationInfo().icon = android.R.drawable.sym_def_app_icon;
        Notification n = cx.notificationBuilder(app, push("evt")).build();

        assertEquals("qp_cx_surveys", n.getChannelId());
        assertNotNull(nm.getNotificationChannel("qp_cx_surveys"));
        assertEquals("Surveys", nm.getNotificationChannel("qp_cx_surveys").getName().toString());
        assertEquals(NotificationManager.IMPORTANCE_DEFAULT,
                nm.getNotificationChannel("qp_cx_surveys").getImportance());
        assertEquals(app.getApplicationInfo().loadLabel(app.getPackageManager()).toString(),
                n.extras.getCharSequence(Notification.EXTRA_TITLE).toString());
        assertEquals(android.R.drawable.sym_def_app_icon, n.icon);
        assertNull(n.extras.getCharSequence(Notification.EXTRA_TEXT));
        assertTrue((n.flags & Notification.FLAG_AUTO_CANCEL) != 0);
    }

    @Test
    @Config(sdk = 25)
    public void notificationBuilder_buildsDefaultNotificationBelowApi26() {
        app.getApplicationInfo().icon = android.R.drawable.sym_def_app_icon;
        Notification n = cx.notificationBuilder(app, push("evt")).build();

        assertNotNull(n);
        assertEquals(android.R.drawable.sym_def_app_icon, n.icon);
        assertNotNull(n.contentIntent);
        assertEquals("evt", shadowOf(n.contentIntent).getSavedIntent()
                .getStringExtra(CXPush.EXTRA_EVENT_NAME));
    }

    @Test
    public void notificationBuilder_usesCustomChannelWithoutCreatingChannels() {
        Notification n = cx.notificationBuilder(app, push("evt"), "partner_surveys").build();

        assertEquals("partner_surveys", n.getChannelId());
        assertNull(nm.getNotificationChannel("partner_surveys"));
        assertNull(nm.getNotificationChannel("qp_cx_surveys"));
    }

    @Test
    public void notificationBuilder_createsDistinctImmutableTapIntentsAcrossOverloads() {
        NotificationCompat.Builder first1 = cx.notificationBuilder(app, push("first"));
        NotificationCompat.Builder first2 = cx.notificationBuilder(app, push("first"));
        NotificationCompat.Builder second = cx.notificationBuilder(app, push("second"), "partner_surveys");

        String[] names = {"first", "first", "second"};
        NotificationCompat.Builder[] builders = {first1, first2, second};
        java.util.Set<Integer> codes = new java.util.HashSet<>();
        for (int i = 0; i < 3; i++) {
            ShadowPendingIntent spi = shadowOf(builders[i].build().contentIntent);
            codes.add(spi.getRequestCode());
            assertTrue((spi.getFlags() & PendingIntent.FLAG_IMMUTABLE) != 0);
            Intent saved = spi.getSavedIntent();
            assertEquals(NotificationTapActivity.class.getName(), saved.getComponent().getClassName());
            assertEquals(names[i], saved.getStringExtra(CXPush.EXTRA_EVENT_NAME));
        }
        assertEquals(3, codes.size());
    }
}
