package com.questionpro.cxlib;

import android.app.Activity;
import android.app.Application;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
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
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class SurveyLaunchGateTest {

    public static class SplashActivity extends Activity {}
    public static class HomeActivity extends Activity {}

    private Application app;

    @Before
    public void setUp() throws Exception {
        app = ApplicationProvider.getApplicationContext();
        setStatic(SurveyLaunchGate.class, "instance", null);
        setStatic(SharedPreferenceManager.class, "instance", null);
        setStatic(SharedPreferenceManager.class, "interceptProjectStr", null);
        setStatic(QuestionProCX.class, "appContext", app);
        setStatic(QuestionProCX.class, "isSessionAlive", false);
        runningActivities().set(0);
        app.getSharedPreferences("Intercepts", Context.MODE_PRIVATE).edit().clear().commit();
        SurveyLaunchGate.get().register(app);
    }

    @Test
    public void request_screenResumed_launchesAfterSettle() throws Exception {
        Activity home = resume(HomeActivity.class).get();
        SurveyLaunchGate.get().request(intercept("NOTIFICATION"));

        idle(SurveyLaunchGate.SETTLE_MS - 1);
        assertNull(shadowOf(home).peekNextStartedActivity());
        idle(1);
        assertSurveyStartedFrom(home);
    }

    @Test
    public void request_beforeAnyScreenResumed_launchesWhenScreenSettles() throws Exception {
        SurveyLaunchGate.get().request(intercept("NOTIFICATION"));
        Activity home = resume(HomeActivity.class).get();

        idle(SurveyLaunchGate.SETTLE_MS);
        assertSurveyStartedFrom(home);
    }

    @Test
    public void request_screenSettledLongAgo_launchesImmediately() throws Exception {
        Activity home = resume(HomeActivity.class).get();
        idle(10_000);
        SurveyLaunchGate.get().request(intercept("NOTIFICATION"));

        idle(0);
        assertSurveyStartedFrom(home);
    }

    @Test
    public void request_launcherScreen_waitsLauncherSettle() throws Exception {
        registerLauncher(SplashActivity.class);
        Activity splash = resume(SplashActivity.class).get();
        SurveyLaunchGate.get().request(intercept("NOTIFICATION"));

        idle(SurveyLaunchGate.LAUNCHER_SETTLE_MS - 1);
        assertNull(shadowOf(splash).peekNextStartedActivity());
        idle(1);
        assertSurveyStartedFrom(splash);
    }

    @Test
    public void request_splashHandsOffToHome_launchesOnHomeOnly() throws Exception {
        registerLauncher(SplashActivity.class);
        ActivityController<SplashActivity> splash = resume(SplashActivity.class);
        SurveyLaunchGate.get().request(intercept("NOTIFICATION"));
        idle(3000);
        // Robolectric keeps one started-activity queue per app, so timing shows which screen launched it
        assertNull(shadowOf(splash.get()).peekNextStartedActivity());

        splash.pause();
        Activity home = resume(HomeActivity.class).get();
        idle(SurveyLaunchGate.SETTLE_MS - 1);
        assertNull(shadowOf(home).peekNextStartedActivity());
        idle(1);
        assertSurveyStartedFrom(home);
    }

    @Test
    public void request_surveyAlreadyRunning_doesNotLaunch() throws Exception {
        runningActivities().set(1);
        Activity home = resume(HomeActivity.class).get();
        SurveyLaunchGate.get().request(intercept("NOTIFICATION"));

        idle(SurveyLaunchGate.SETTLE_MS);
        assertNull(shadowOf(home).peekNextStartedActivity());
    }

    @Test
    public void request_ruleInterceptWithoutSession_doesNotLaunch() throws Exception {
        Activity home = resume(HomeActivity.class).get();
        SurveyLaunchGate.get().request(intercept("PROMPT"));

        idle(SurveyLaunchGate.SETTLE_MS);
        assertNull(shadowOf(home).peekNextStartedActivity());
    }

    @Test
    public void request_launched_incrementsRunningActivities() throws Exception {
        resume(HomeActivity.class);
        SurveyLaunchGate.get().request(intercept("NOTIFICATION"));

        idle(SurveyLaunchGate.SETTLE_MS);
        assertEquals(1, runningActivities().get());
    }

    @Test
    public void launchFeedbackSurvey_ruleIntercept_goesThroughGate() throws Exception {
        setStatic(QuestionProCX.class, "isSessionAlive", true);
        registerLauncher(SplashActivity.class);
        Activity splash = resume(SplashActivity.class).get();

        Method m = QuestionProCX.class.getDeclaredMethod("launchFeedbackSurvey", Intercept.class);
        m.setAccessible(true);
        m.invoke(QuestionProCX.getInstance(), intercept("PROMPT"));

        idle(SurveyLaunchGate.SETTLE_MS);
        assertNull(shadowOf(splash).peekNextStartedActivity());
        idle(SurveyLaunchGate.LAUNCHER_SETTLE_MS);
        assertSurveyStartedFrom(splash);
    }

    @Test
    public void tapActivity_withIntercept_queuesSurveyOpensAppAndFinishes() throws Exception {
        registerLauncher(SplashActivity.class);
        Intent tap = new Intent(app, NotificationTapActivity.class)
                .putExtra("INTERCEPT", intercept("NOTIFICATION"));
        NotificationTapActivity trampoline = Robolectric.buildActivity(NotificationTapActivity.class, tap).create().get();

        assertTrue(trampoline.isFinishing());
        Intent opened = shadowOf(trampoline).getNextStartedActivity();
        assertEquals(SplashActivity.class.getName(), opened.getComponent().getClassName());

        Activity home = resume(HomeActivity.class).get();
        idle(SurveyLaunchGate.SETTLE_MS);
        assertSurveyStartedFrom(home);
    }

    @Test
    public void tapActivity_withoutIntercept_justFinishes() {
        NotificationTapActivity trampoline = Robolectric.buildActivity(NotificationTapActivity.class,
                new Intent(app, NotificationTapActivity.class)).create().get();
        assertTrue(trampoline.isFinishing());
    }

    private void assertSurveyStartedFrom(Activity activity) {
        Intent started = shadowOf(activity).getNextStartedActivity();
        assertNotNull("survey not launched", started);
        assertEquals(InteractionActivity.class.getName(), started.getComponent().getClassName());
        assertEquals(1916, ((Intercept) started.getSerializableExtra("INTERCEPT")).id);
    }

    private <T extends Activity> ActivityController<T> resume(Class<T> type) {
        return Robolectric.buildActivity(type).create().start().resume();
    }

    private void registerLauncher(Class<? extends Activity> type) {
        ComponentName component = new ComponentName(app, type);
        shadowOf(app.getPackageManager()).addActivityIfNotPresent(component);
        IntentFilter filter = new IntentFilter(Intent.ACTION_MAIN);
        filter.addCategory(Intent.CATEGORY_LAUNCHER);
        try {
            shadowOf(app.getPackageManager()).addIntentFilterForActivity(component, filter);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private static void idle(long ms) {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms));
    }

    private static Intercept intercept(String type) throws Exception {
        return Intercept.fromJSON(new JSONObject()
                .put("id", 1916)
                .put("type", type)
                .put("surveyId", 13724906)
                .put("condition", "OR")
                .put("settings", new JSONObject().put("samplingRate", 100).put("triggerDelayInSeconds", 0))
                .put("rules", new JSONArray())
                .put("metaData", new JSONObject().put("visitorStatus", "MATCHED")));
    }

    private static AtomicInteger runningActivities() throws Exception {
        Field f = QuestionProCX.class.getDeclaredField("runningActivities");
        f.setAccessible(true);
        return (AtomicInteger) f.get(null);
    }

    private static void setStatic(Class<?> c, String name, Object value) throws Exception {
        Field f = c.getDeclaredField(name);
        f.setAccessible(true);
        f.set(null, value);
    }
}
