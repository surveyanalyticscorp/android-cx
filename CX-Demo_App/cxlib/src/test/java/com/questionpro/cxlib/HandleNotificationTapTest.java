package com.questionpro.cxlib;

import android.app.Activity;
import android.content.Intent;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mockito;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.LooperMode;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
@LooperMode(LooperMode.Mode.PAUSED)
public class HandleNotificationTapTest {

    private static final String EXTRA = CXPush.EXTRA_EVENT_NAME;
    private static final String PADDED = "  employee_index\t";
    private static final String TRIMMED = "employee_index";

    private QuestionProCX cx;
    private boolean wasInitialised;

    @Before
    public void setUp() throws Exception {
        cx = QuestionProCX.getInstance();
        wasInitialised = field("isInitialised").getBoolean(null);
        // Not initialised: the trigger only records the pending event, which is what we observe.
        field("isInitialised").setBoolean(null, false);
        field("pendingNotificationEvent").set(cx, null);
    }

    @After
    public void tearDown() throws Exception {
        field("pendingNotificationEvent").set(cx, null);
        field("isInitialised").setBoolean(null, wasInitialised);
    }

    @Test
    public void map_returnsFalseForNull() throws Exception {
        assertFalse(cx.handleNotificationTap((Map<String, String>) null));
        assertNull(pending());
    }

    @Test
    public void map_returnsFalseForMissingOrNullName() throws Exception {
        Map<String, String> noName = new HashMap<>();
        noName.put("title", "t");
        Map<String, String> nullName = new HashMap<>();
        nullName.put(EXTRA, null);

        assertFalse(cx.handleNotificationTap(noName));
        assertFalse(cx.handleNotificationTap(nullName));
        assertNull(pending());
    }

    @Test
    public void map_returnsFalseForBlankName() throws Exception {
        for (String blank : new String[]{"", " \t "}) {
            Map<String, String> data = new HashMap<>();
            data.put(EXTRA, blank);
            assertFalse(cx.handleNotificationTap(data));
        }
        assertNull(pending());
    }

    @Test
    public void map_handsOffTrimmedName() throws Exception {
        Map<String, String> data = new HashMap<>();
        data.put(EXTRA, PADDED);

        assertTrue(cx.handleNotificationTap(data));

        assertEquals(TRIMMED, pending());
        assertEquals(PADDED, data.get(EXTRA));
    }

    @Test
    public void intent_returnsFalseForNull() throws Exception {
        assertFalse(cx.handleNotificationTap((Intent) null));
        assertNull(pending());
    }

    @Test
    public void intent_returnsFalseForMissingOrNonStringName() throws Exception {
        Intent unrelated = new Intent().putExtra("other", "x");
        Intent numeric = new Intent().putExtra(EXTRA, 7);

        assertFalse(cx.handleNotificationTap(unrelated));
        assertFalse(cx.handleNotificationTap(numeric));
        assertNull(pending());
    }

    @Test
    public void intent_returnsFalseForBlankName() throws Exception {
        for (String blank : new String[]{"", " \t "}) {
            Intent intent = new Intent().putExtra(EXTRA, blank);
            assertFalse(cx.handleNotificationTap(intent));
            assertEquals(blank, intent.getStringExtra(EXTRA));
        }
        assertNull(pending());
    }

    @Test
    public void intent_removesExtraBeforeTriggerAndHandsOffTrimmedName() throws Exception {
        Intent intent = new Intent().putExtra(EXTRA, PADDED).putExtra("other", "keep");
        QuestionProCX spy = Mockito.spy(cx);
        List<Boolean> extraPresentAtTrigger = new ArrayList<>();
        Mockito.doAnswer(i -> {
            extraPresentAtTrigger.add(intent.hasExtra(EXTRA));
            return i.callRealMethod();
        }).when(spy).triggerNotificationEvent(Mockito.anyString());

        assertTrue(spy.handleNotificationTap(intent));

        assertEquals(List.of(false), extraPresentAtTrigger);
        Mockito.verify(spy, Mockito.times(1)).triggerNotificationEvent(PADDED);
        assertEquals(TRIMMED, field("pendingNotificationEvent").get(spy));
        assertEquals("keep", intent.getStringExtra("other"));
    }

    @Test
    public void intent_returnsFalseAfterExtraWasConsumed() throws Exception {
        Intent intent = new Intent().putExtra(EXTRA, PADDED);
        QuestionProCX spy = Mockito.spy(cx);

        assertTrue(spy.handleNotificationTap(intent));
        assertEquals(TRIMMED, field("pendingNotificationEvent").get(spy));
        field("pendingNotificationEvent").set(spy, null);
        assertFalse(spy.handleNotificationTap(intent));
        assertNull(field("pendingNotificationEvent").get(spy));
        Mockito.verify(spy, Mockito.times(1)).triggerNotificationEvent(Mockito.anyString());

        // Cold start: the lifecycle reader consumes the extra first.
        Intent fresh = new Intent().putExtra(EXTRA, PADDED);
        Activity activity = Robolectric.buildActivity(Activity.class, fresh).get();
        new ActivityLifecycleCallbacks(0).onActivityCreated(activity, null);
        assertEquals(TRIMMED, pending());
        field("pendingNotificationEvent").set(cx, null);

        QuestionProCX spy2 = Mockito.spy(cx);
        assertFalse(spy2.handleNotificationTap(fresh));
        assertNull(pending());
        Mockito.verify(spy2, Mockito.never()).triggerNotificationEvent(Mockito.anyString());
    }

    @Test
    public void overloads_acceptTapsOnWorkerThreadBeforeInit() throws Exception {
        Map<String, String> data = new HashMap<>();
        data.put(EXTRA, PADDED);
        Intent intent = new Intent().putExtra(EXTRA, PADDED);

        assertTrue(onWorker(() -> cx.handleNotificationTap(data)));
        assertEquals(TRIMMED, pending());
        field("pendingNotificationEvent").set(cx, null);

        assertTrue(onWorker(() -> cx.handleNotificationTap(intent)));
        assertFalse(intent.hasExtra(EXTRA));
        assertEquals(TRIMMED, pending());
    }

    private static boolean onWorker(java.util.function.BooleanSupplier call) throws Exception {
        AtomicReference<Boolean> result = new AtomicReference<>();
        AtomicReference<Throwable> failure = new AtomicReference<>();
        Thread t = new Thread(() -> {
            try {
                result.set(call.getAsBoolean());
            } catch (Throwable e) {
                failure.set(e);
            }
        });
        t.start();
        t.join(5000);
        assertFalse("worker did not finish", t.isAlive());
        if (failure.get() != null) throw new AssertionError(failure.get());
        return result.get();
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
