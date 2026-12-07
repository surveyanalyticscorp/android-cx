package com.questionpro.cxlib;

import android.app.Notification;
import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import android.os.Looper;

import androidx.core.app.NotificationCompat;
import androidx.test.core.app.ApplicationProvider;

import com.questionpro.cxlib.model.Intercept;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowNotificationManager;

import java.lang.reflect.Field;
import java.time.Duration;
import java.util.List;

import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class NotificationEventTest {

    private static final String EVENT = "notification_test";
    private static final String TITLE = "This is notification title";
    private static final String MESSAGE = "This is an SDK notification description.";

    private Context context;
    private ShadowNotificationManager notifications;

    @Before
    public void setUp() throws Exception {
        context = ApplicationProvider.getApplicationContext();
        setStatic(SharedPreferenceManager.class, "instance", null);
        setStatic(SharedPreferenceManager.class, "interceptProjectStr", null);
        setStatic(QuestionProCX.class, "appContext", context);
        setStatic(CXGlobalInfo.class, "apiKey", null);
        setStatic(CXGlobalInfo.class, "payload", null);
        context.getSharedPreferences(SharedPreferenceManager.PREF_NAME, Context.MODE_PRIVATE).edit().clear().commit();
        context.getSharedPreferences("Intercepts", Context.MODE_PRIVATE).edit().clear().commit();
        notifications = shadowOf((NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE));
    }

    @Test
    public void onNotificationEvent_matchingEvent_postsNotificationWithTitleAndMessage() throws Exception {
        seed(intercept());
        fire(EVENT);

        List<Notification> posted = notifications.getAllNotifications();
        assertEquals(1, posted.size());
        Notification n = posted.get(0);
        assertNotNull(notifications.getNotification(1916));
        assertEquals(TITLE, n.extras.getString(NotificationCompat.EXTRA_TITLE));
        assertEquals(MESSAGE, n.extras.getString(NotificationCompat.EXTRA_TEXT));
        assertEquals("questionpro_cx_surveys", n.getChannelId());
        assertNotNull(((NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE)).getNotificationChannel("questionpro_cx_surveys"));
    }

    @Test
    public void onNotificationEvent_matchingEvent_tapOpensTrampolineWithIntercept() throws Exception {
        seed(intercept());
        fire(EVENT);

        Intent tap = shadowOf(notifications.getNotification(1916).contentIntent).getSavedIntent();
        assertEquals(NotificationTapActivity.class.getName(), tap.getComponent().getClassName());
        assertEquals(1916, ((Intercept) tap.getSerializableExtra("INTERCEPT")).id);
    }

    @Test
    public void onNotificationEvent_unknownEvent_postsNothing() throws Exception {
        seed(intercept());
        fire("other_event");
        assertEquals(0, notifications.size());
    }

    @Test
    public void onNotificationEvent_caseAndWhitespaceDiffer_stillMatches() throws Exception {
        seed(intercept().put("events", new JSONArray().put(new JSONObject().put("name", " notification_test "))));
        fire("Notification_Test");
        assertEquals(1, notifications.size());
    }

    @Test
    public void onNotificationEvent_noPersistedApiKey_postsNothing() throws Exception {
        SharedPreferenceManager.getInstance(context).saveProject(
                new JSONObject().put("intercepts", new JSONArray().put(intercept())).toString());
        fire(EVENT);
        assertEquals(0, notifications.size());
    }

    @Test
    public void onNotificationEvent_noIconMetaData_usesSdkMonochromeIcon() throws Exception {
        seed(intercept());
        fire(EVENT);
        assertEquals(R.drawable.cx_ic_notification, notifications.getNotification(1916).getSmallIcon().getResId());
    }

    @Test
    public void onNotificationEvent_iconMetaData_usesHostIcon() throws Exception {
        android.os.Bundle meta = new android.os.Bundle();
        meta.putInt(CXNotification.META_NOTIFICATION_ICON, android.R.drawable.star_on);
        shadowOf(context.getPackageManager()).getInternalMutablePackageInfo(context.getPackageName())
                .applicationInfo.metaData = meta;
        seed(intercept());
        fire(EVENT);
        assertEquals(android.R.drawable.star_on, notifications.getNotification(1916).getSmallIcon().getResId());
    }

    @Test
    public void onNotificationEvent_zeroDelay_postsWithoutWaitingForMainLooper() throws Exception {
        seed(intercept());
        QuestionProCX.getInstance().onNotificationEvent(context, EVENT);
        assertEquals(1, notifications.size());
    }

    @Test
    public void onNotificationEvent_posted_marksVisitorMatchedOnce() throws Exception {
        seed(intercept());
        fire(EVENT);
        assertEquals("MATCHED", SharedPreferenceManager.getInstance(context).getVisitorStatusForIntercept(1916));
    }

    @Test
    public void onNotificationEvent_notificationsDisabled_doesNotMarkMatched() throws Exception {
        seed(intercept());
        notifications.setNotificationsEnabled(false);
        fire(EVENT);
        assertEquals("", SharedPreferenceManager.getInstance(context).getVisitorStatusForIntercept(1916));
    }

    @Test
    public void onNotificationEvent_nonNotificationInterceptWithEvent_postsNothing() throws Exception {
        seed(intercept().put("type", "PROMPT"));
        fire(EVENT);
        assertEquals(0, notifications.size());
    }

    @Test
    public void onNotificationEvent_nullOrEmptyEvent_postsNothing() throws Exception {
        seed(intercept());
        fire(null);
        fire("");
        assertEquals(0, notifications.size());
    }

    @Test
    public void onNotificationEvent_nullContext_doesNotThrow() throws Exception {
        seed(intercept());
        QuestionProCX.getInstance().onNotificationEvent(null, EVENT);
        shadowOf(Looper.getMainLooper()).idle();
        assertEquals(0, notifications.size());
    }

    @Test
    public void onNotificationEvent_visitorExcluded_postsNothing() throws Exception {
        seed(intercept().put("metaData", new JSONObject().put("visitorStatus", "EXCLUDED")));
        fire(EVENT);
        assertEquals(0, notifications.size());
    }

    @Test
    public void onNotificationEvent_alreadyAnsweredAndNoMultiple_postsNothing() throws Exception {
        seed(intercept());
        SharedPreferenceManager.getInstance(context).saveInterceptIdForLaunchedSurvey(1916, System.currentTimeMillis());
        fire(EVENT);
        assertEquals(0, notifications.size());
    }

    @Test
    public void onNotificationEvent_alreadyAnsweredAndAllowMultiple_posts() throws Exception {
        seed(intercept().put("settings", settings(0).put("allowMultipleResponse", true)));
        SharedPreferenceManager.getInstance(context).saveInterceptIdForLaunchedSurvey(1916, System.currentTimeMillis());
        fire(EVENT);
        assertEquals(1, notifications.size());
    }

    @Test
    public void onNotificationEvent_notificationsDisabled_postsNothing() throws Exception {
        seed(intercept());
        notifications.setNotificationsEnabled(false);
        fire(EVENT);
        assertEquals(0, notifications.size());
    }

    @Test
    public void onNotificationEvent_appContextNull_stillPosts() throws Exception {
        seed(intercept());
        setStatic(QuestionProCX.class, "appContext", null);
        fire(EVENT);
        assertEquals(1, notifications.size());
    }

    @Test
    public void onNotificationEvent_noCachedProject_postsNothing() throws Exception {
        fire(EVENT);
        assertEquals(0, notifications.size());
    }

    @Test
    public void onNotificationEvent_triggerDelay_postsAfterDelay() throws Exception {
        seed(intercept().put("settings", settings(5)));
        QuestionProCX.getInstance().onNotificationEvent(context, EVENT);
        shadowOf(Looper.getMainLooper()).idle();
        assertEquals(0, notifications.size());

        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(5));
        assertEquals(1, notifications.size());
    }

    private void fire(String event) {
        QuestionProCX.getInstance().onNotificationEvent(context, event);
        shadowOf(Looper.getMainLooper()).idle();
    }

    private void seed(JSONObject intercept) throws Exception {
        SharedPreferenceManager.getInstance(context).saveSdkConfig("key-1", "{\"dataCenter\":\"US\"}");
        SharedPreferenceManager.getInstance(context).saveProject(
                new JSONObject().put("intercepts", new JSONArray().put(intercept)).toString());
    }

    private static JSONObject settings(int delaySeconds) throws Exception {
        return new JSONObject().put("samplingRate", 100).put("allowMultipleResponse", false)
                .put("triggerDelayInSeconds", delaySeconds);
    }

    private static JSONObject intercept() throws Exception {
        return new JSONObject()
                .put("id", 1916)
                .put("type", "NOTIFICATION")
                .put("surveyId", 13724906)
                .put("condition", "OR")
                .put("settings", settings(0))
                .put("rules", new JSONArray())
                .put("events", new JSONArray().put(new JSONObject().put("name", EVENT)))
                .put("notification", new JSONObject().put("title", TITLE).put("message", MESSAGE))
                .put("metaData", new JSONObject().put("visitorStatus", "MATCHED"));
    }

    private static void setStatic(Class<?> c, String name, Object value) throws Exception {
        Field f = c.getDeclaredField(name);
        f.setAccessible(true);
        f.set(null, value);
    }
}
