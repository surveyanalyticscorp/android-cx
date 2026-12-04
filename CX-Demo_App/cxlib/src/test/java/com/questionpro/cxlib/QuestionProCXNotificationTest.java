package com.questionpro.cxlib;

import android.app.Activity;
import android.app.Application;
import android.content.Intent;
import android.os.Looper;

import androidx.test.core.app.ApplicationProvider;

import com.questionpro.cxlib.model.Intercept;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.LooperMode;

import java.lang.reflect.Field;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
@LooperMode(LooperMode.Mode.PAUSED)
public class QuestionProCXNotificationTest {

    private static final String EVENT = "order-ready";
    private static final int INTERCEPT_ID = 101;

    private Application app;
    private QuestionProCX cx;
    private SharedPreferenceManager prefs;

    @Before
    public void setUp() throws Exception {
        app = ApplicationProvider.getApplicationContext();
        cx = QuestionProCX.getInstance();
        field(SharedPreferenceManager.class, "instance").set(null, null);
        prefs = SharedPreferenceManager.getInstance(app);
        field(QuestionProCX.class, "appContext").set(null, app);
        field(QuestionProCX.class, "pendingNotificationEvent").set(cx, null);
        field(QuestionProCX.class, "isInitialised").setBoolean(null, true);
        field(QuestionProCX.class, "isSessionAlive").setBoolean(null, true);
        ((AtomicInteger) field(QuestionProCX.class, "runningActivities").get(null)).set(0);
    }

    @Test
    public void foregroundMatchLaunchesFirstMatchingNotificationWithoutWaitingForRules() throws Exception {
        saveProject(intercept("NOTIFICATION", "before")
                        .put("events", new JSONArray().put(event("before")).put(event(EVENT))),
                intercept("NOTIFICATION", EVENT).put("id", 102));

        cx.triggerNotificationEvent(EVENT);
        cx.triggerNotificationEvent(EVENT);

        assertLaunch();
        assertNoLaunch();
    }

    @Test
    public void differentTypeOrEventNameDoesNotLaunch() throws Exception {
        saveProject(intercept("PROMPT", EVENT), intercept("NOTIFICATION", "Order-Ready"));

        cx.triggerNotificationEvent(EVENT);

        assertNoLaunch();
    }

    @Test
    public void notInitialisedKeepsLatestEventUntilNetworkFetchSucceeds() throws Exception {
        field(QuestionProCX.class, "isInitialised").setBoolean(null, false);
        field(QuestionProCX.class, "isSessionAlive").setBoolean(null, false);
        saveProject(intercept("NOTIFICATION", "earlier").put("id", 102)
                        .put("rules", new JSONArray().put(new JSONObject()
                                .put("name", "TIME_SPENT").put("key", "").put("value", "0"))),
                intercept("NOTIFICATION", EVENT));

        cx.triggerNotificationEvent("earlier");
        cx.triggerNotificationEvent(EVENT);
        cx.triggerNotificationEvent(null);
        cx.triggerNotificationEvent(" \t ");

        assertEquals(EVENT, field(QuestionProCX.class, "pendingNotificationEvent").get(cx));
        assertNoLaunch();

        field(QuestionProCX.class, "isSessionAlive").setBoolean(null, true);
        cx.onApiCallbackSuccess(null, "SDK is Initialised");

        assertNull(field(QuestionProCX.class, "pendingNotificationEvent").get(cx));
        assertLaunch();
    }

    @Test
    public void surroundingWhitespaceIsTrimmedBeforeMatching() throws Exception {
        field(QuestionProCX.class, "isInitialised").setBoolean(null, false);
        saveProject(intercept("NOTIFICATION", EVENT));

        cx.triggerNotificationEvent("  " + EVENT + "  ");
        assertEquals(EVENT, field(QuestionProCX.class, "pendingNotificationEvent").get(cx));

        field(QuestionProCX.class, "isInitialised").setBoolean(null, true);
        cx.onApiCallbackSuccess(null, "SDK is Initialised");

        assertLaunch();
    }

    @Test
    public void blankOrNullEventIsIgnoredWithoutPendingOrLaunch() throws Exception {
        field(QuestionProCX.class, "isInitialised").setBoolean(null, false);
        saveProject(intercept("NOTIFICATION", EVENT));

        cx.triggerNotificationEvent("   ");
        cx.triggerNotificationEvent(null);

        assertNull(field(QuestionProCX.class, "pendingNotificationEvent").get(cx));
        assertNoLaunch();
    }

    @Test
    public void returningFromBackgroundProcessesPendingEventAfterCachedFetch() throws Exception {
        saveProject(intercept("NOTIFICATION", EVENT));
        Activity activity = Robolectric.buildActivity(Activity.class).get();
        ActivityLifecycleCallbacks callbacks = new ActivityLifecycleCallbacks(1);
        callbacks.onActivityStopped(activity);

        cx.triggerNotificationEvent(EVENT);
        cx.onApiCallbackSuccess(null, "SDK is Initialised");
        assertNoLaunch();

        callbacks.onActivityStarted(activity);
        shadowOf(Looper.getMainLooper()).idleFor(500, TimeUnit.MILLISECONDS);

        assertLaunch();
    }

    @Test
    public void emptyInterceptsKeepEventPendingUntilFetchProvidesIntercepts() throws Exception {
        saveProject();
        cx.triggerNotificationEvent(EVENT);
        assertEquals(EVENT, field(QuestionProCX.class, "pendingNotificationEvent").get(cx));
        assertNoLaunch();

        saveProject(intercept("NOTIFICATION", EVENT));
        cx.onApiCallbackSuccess(null, "SDK is Initialised");

        assertLaunch();
    }

    @Test
    public void previouslyLaunchedSingleResponseInterceptDoesNotLaunch() throws Exception {
        saveProject(intercept("NOTIFICATION", EVENT));
        prefs.saveInterceptIdForLaunchedSurvey(INTERCEPT_ID, System.currentTimeMillis());

        cx.triggerNotificationEvent(EVENT);

        assertNoLaunch();
    }

    @Test
    public void alreadyLaunchedInterceptFallsThroughToNextMatchingIntercept() throws Exception {
        saveProject(intercept("NOTIFICATION", EVENT), intercept("NOTIFICATION", EVENT).put("id", 102));
        prefs.saveInterceptIdForLaunchedSurvey(INTERCEPT_ID, System.currentTimeMillis());

        cx.triggerNotificationEvent(EVENT);

        Intent intent = nextStartedActivity();
        assertNotNull(intent);
        Intercept launched = (Intercept) intent.getSerializableExtra("INTERCEPT");
        assertNotNull(launched);
        assertEquals(102, launched.id);
    }

    @Test
    public void malformedInterceptDoesNotStopScan() throws Exception {
        JSONObject malformed = intercept("NOTIFICATION", EVENT).put("events", new JSONArray().put("invalid"));
        saveProject(malformed, intercept("NOTIFICATION", EVENT).put("id", 102));

        cx.triggerNotificationEvent(EVENT);

        Intent intent = nextStartedActivity();
        assertNotNull(intent);
        Intercept launched = (Intercept) intent.getSerializableExtra("INTERCEPT");
        assertNotNull(launched);
        assertEquals(102, launched.id);
    }

    @Test
    public void samplingExclusionFallsThroughToAnotherMatchingIntercept() throws Exception {
        saveProject(intercept("NOTIFICATION", EVENT)
                        .put("metaData", new JSONObject().put("visitorStatus", "EXCLUDED")),
                intercept("NOTIFICATION", EVENT).put("id", 102));

        cx.triggerNotificationEvent(EVENT);

        Intent intent = nextStartedActivity();
        assertNotNull(intent);
        Intercept launched = (Intercept) intent.getSerializableExtra("INTERCEPT");
        assertNotNull(launched);
        assertEquals(102, launched.id);
    }

    private void saveProject(JSONObject... intercepts) throws Exception {
        JSONArray entries = new JSONArray();
        for (JSONObject intercept : intercepts) {
            entries.put(intercept);
        }
        prefs.saveProject(new JSONObject().put("intercepts", entries).toString());
    }

    private static JSONObject intercept(String type, String eventName) throws Exception {
        return new JSONObject()
                .put("id", INTERCEPT_ID)
                .put("type", type)
                .put("events", new JSONArray().put(event(eventName)))
                .put("rules", new JSONArray().put(new JSONObject()
                        .put("name", "VIEW_COUNT").put("key", "checkout").put("value", "42")))
                .put("settings", new JSONObject()
                        .put("samplingRate", 100).put("allowMultipleResponse", false).put("triggerDelayInSeconds", 0));
    }

    private static JSONObject event(String name) throws Exception {
        return new JSONObject().put("name", name);
    }

    private void assertLaunch() {
        Intent intent = nextStartedActivity();
        assertNotNull(intent);
        assertEquals(InteractionActivity.class.getName(), intent.getComponent().getClassName());
        Intercept intercept = (Intercept) intent.getSerializableExtra("INTERCEPT");
        assertNotNull(intercept);
        assertEquals(INTERCEPT_ID, intercept.id);
    }

    private void assertNoLaunch() {
        assertNull(nextStartedActivity());
    }

    private Intent nextStartedActivity() {
        shadowOf(Looper.getMainLooper()).idle();
        return shadowOf(app).getNextStartedActivity();
    }

    private static Field field(Class<?> owner, String name) throws Exception {
        Field field = owner.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }
}
