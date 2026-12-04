package com.questionpro.cxlib;

import android.app.Application;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.content.res.TypedArray;
import android.os.Bundle;

import androidx.test.core.app.ApplicationProvider;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.LooperMode;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
@LooperMode(LooperMode.Mode.PAUSED)
public class NotificationTapActivityTest {

    private static final String EVENT = "employee_index";

    /** Records call order; isTaskRoot is faked because Robolectric activities have no real task. */
    public static class TestTapActivity extends NotificationTapActivity {
        static boolean taskRoot;
        static final List<String> calls = new ArrayList<>();

        @Override public boolean isTaskRoot() { return taskRoot; }
        @Override public void startActivity(Intent intent) { calls.add("start"); super.startActivity(intent); }
        @Override public void finish() { calls.add("finish"); super.finish(); }
    }

    private List<String> run(boolean taskRoot, String extra, Bundle saved) {
        Application app = ApplicationProvider.getApplicationContext();
        Intent launcher = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                .setPackage(app.getPackageName());
        shadowOf(app.getPackageManager()).addResolveInfoForIntent(launcher,
                new android.content.pm.ResolveInfo() {{
                    activityInfo = new ActivityInfo();
                    activityInfo.packageName = app.getPackageName();
                    activityInfo.name = "HostMain";
                }});
        TestTapActivity.taskRoot = taskRoot;
        TestTapActivity.calls.clear();
        Intent intent = new Intent(app, TestTapActivity.class);
        if (extra != null) intent.putExtra("event_name", extra);

        QuestionProCX cx = Mockito.mock(QuestionProCX.class);
        try (MockedStatic<QuestionProCX> st = Mockito.mockStatic(QuestionProCX.class)) {
            st.when(QuestionProCX::getInstance).thenReturn(cx);
            Mockito.doAnswer(i -> TestTapActivity.calls.add("dispatch:" + i.getArgument(0)))
                    .when(cx).triggerNotificationEvent(Mockito.anyString());
            Robolectric.buildActivity(TestTapActivity.class, intent).create(saved);
        }
        return new ArrayList<>(TestTapActivity.calls);
    }

    private static Bundle saved() {
        Bundle b = new Bundle();
        b.putString("k", "v");
        return b;
    }

    @Test
    public void onCreate_dispatchesOnceAndStartsLauncherBeforeFinish_whenTaskRoot() {
        assertEquals(List.of("dispatch:" + EVENT, "start", "finish"), run(true, EVENT, null));
    }

    @Test
    public void onCreate_dispatchesAndFinishesWithoutLauncher_whenNotTaskRoot() {
        assertEquals(List.of("dispatch:" + EVENT, "finish"), run(false, EVENT, null));
    }

    @Test
    public void onCreate_skipsDispatch_whenRestored() {
        assertEquals(List.of("start", "finish"), run(true, EVENT, saved()));
    }

    @Test
    public void onCreate_skipsDispatchAndFinishes_whenExtraMissing() {
        assertEquals(List.of("finish"), run(false, null, null));
    }

    @Test
    public void onCreate_skipsDispatch_whenExtraBlank() {
        assertEquals(List.of("finish"), run(false, "  ", null));
    }

    @Test
    public void manifest_declaresInternalTranslucentTapActivity() throws Exception {
        Application app = ApplicationProvider.getApplicationContext();
        ActivityInfo info = app.getPackageManager().getActivityInfo(
                new android.content.ComponentName(app, NotificationTapActivity.class), PackageManager.GET_META_DATA);
        assertFalse(info.exported);
        assertTrue((info.flags & ActivityInfo.FLAG_EXCLUDE_FROM_RECENTS) != 0);
        assertTrue((info.flags & ActivityInfo.FLAG_NO_HISTORY) != 0);
        assertEquals(R.style.CX_Theme_NotificationTap, info.theme);
        TypedArray ta = app.obtainStyledAttributes(info.theme, new int[]{android.R.attr.windowIsTranslucent});
        assertTrue(ta.getBoolean(0, false));
        ta.recycle();
    }

    @Test
    public void triggerNotificationEvent_hasPackageVisibilityAndKeepsSynchronized() throws Exception {
        Method m = QuestionProCX.class.getDeclaredMethod("triggerNotificationEvent", String.class);
        int mod = m.getModifiers();
        assertFalse(Modifier.isPublic(mod));
        assertFalse(Modifier.isPrivate(mod));
        assertFalse(Modifier.isProtected(mod));
        assertTrue(Modifier.isSynchronized(mod));
    }
}
