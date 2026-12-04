package com.questionpro.cxlib;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.LooperMode;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
@LooperMode(LooperMode.Mode.PAUSED)
public class NotificationIntentReaderTest {

    private static final String EXTRA = "event_name";

    private QuestionProCX cx;
    private final ActivityLifecycleCallbacks callbacks = new ActivityLifecycleCallbacks(0);

    @Before
    public void setUp() throws Exception {
        cx = QuestionProCX.getInstance();
        // Not initialised: triggerNotificationEvent only records the pending event, which is what we observe.
        field("isInitialised").setBoolean(null, false);
        field("pendingNotificationEvent").set(cx, null);
    }

    @Test
    public void onActivityCreated_removesExtraBeforeTriggeringOnce() throws Exception {
        Intent intent = new Intent().putExtra(EXTRA, "employee_index").putExtra("other", "keep");
        Activity activity = Robolectric.buildActivity(Activity.class, intent).get();

        callbacks.onActivityCreated(activity, null);

        assertEquals("employee_index", pending());
        assertFalse(intent.hasExtra(EXTRA));
        assertEquals("keep", intent.getStringExtra("other"));

        field("pendingNotificationEvent").set(cx, null);
        callbacks.onActivityCreated(activity, null);
        assertNull(pending());
    }

    @Test
    public void onActivityCreated_ignoresRestoredActivity() throws Exception {
        Intent intent = new Intent().putExtra(EXTRA, "employee_index");
        Activity activity = Robolectric.buildActivity(Activity.class, intent).get();

        callbacks.onActivityCreated(activity, new Bundle());

        assertNull(pending());
        assertTrue(intent.hasExtra(EXTRA));
    }

    @Test
    public void onActivityCreated_ignoresNotificationTapActivity() throws Exception {
        Intent intent = new Intent().putExtra(EXTRA, "employee_index");
        Activity activity = Robolectric.buildActivity(NotificationTapActivity.class, intent).get();

        callbacks.onActivityCreated(activity, null);

        assertNull(pending());
        assertTrue(intent.hasExtra(EXTRA));
    }

    @Test
    public void onActivityCreated_removesExtraBeforeTriggerFires() {
        Intent intent = new Intent().putExtra(EXTRA, "employee_index");
        Activity activity = Robolectric.buildActivity(Activity.class, intent).get();
        QuestionProCX mockCx = Mockito.mock(QuestionProCX.class);
        List<Boolean> extraPresentAtTrigger = new ArrayList<>();

        try (MockedStatic<QuestionProCX> st = Mockito.mockStatic(QuestionProCX.class)) {
            st.when(QuestionProCX::getInstance).thenReturn(mockCx);
            Mockito.doAnswer(i -> {
                extraPresentAtTrigger.add(intent.hasExtra(EXTRA));
                return null;
            }).when(mockCx).triggerNotificationEvent(Mockito.anyString());

            callbacks.onActivityCreated(activity, null);

            Mockito.verify(mockCx, Mockito.times(1)).triggerNotificationEvent("employee_index");
        }
        assertEquals(List.of(false), extraPresentAtTrigger);
    }

    @Test
    public void onActivityCreated_ignoresIntentWithoutEventName() throws Exception {
        Intent intent = new Intent().putExtra("other", "keep");
        Activity activity = Robolectric.buildActivity(Activity.class, intent).get();

        callbacks.onActivityCreated(activity, null);

        assertNull(pending());
        assertEquals("keep", intent.getStringExtra("other"));
    }

    @Test
    public void onActivityCreated_ignoresBlankEventName() throws Exception {
        Intent intent = new Intent().putExtra(EXTRA, "  ");
        Activity activity = Robolectric.buildActivity(Activity.class, intent).get();

        callbacks.onActivityCreated(activity, null);

        assertNull(pending());
        assertTrue(intent.hasExtra(EXTRA));
    }

    @Test
    public void lifecycleReader_ignoresNewIntentOnExistingActivity() throws Exception {
        org.robolectric.android.controller.ActivityController<Activity> controller =
                Robolectric.buildActivity(Activity.class, new Intent()).create();
        Intent fresh = new Intent().putExtra(EXTRA, "employee_index");

        controller.newIntent(fresh).resume();

        assertNull(pending());
        assertTrue(fresh.hasExtra(EXTRA));
    }

    private Object pending() throws Exception {
        return field("pendingNotificationEvent").get(cx);
    }

    private static Field field(String name) throws Exception {
        Field f = QuestionProCX.class.getDeclaredField(name);
        f.setAccessible(true);
        return f;
    }
}
