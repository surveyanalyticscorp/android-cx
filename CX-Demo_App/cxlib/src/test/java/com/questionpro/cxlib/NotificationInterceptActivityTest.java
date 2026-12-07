package com.questionpro.cxlib;

import android.content.Context;
import android.content.Intent;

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

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class NotificationInterceptActivityTest {

    private Context context;

    @Before
    public void setUp() throws Exception {
        context = ApplicationProvider.getApplicationContext();
        setStatic(SharedPreferenceManager.class, "instance", null);
        setStatic(SharedPreferenceManager.class, "interceptProjectStr", null);
        setStatic(QuestionProCX.class, "appContext", context);
        runningActivities().set(0);
        interceptSatisfiedRules().clear();
        context.getSharedPreferences(SharedPreferenceManager.PREF_NAME, Context.MODE_PRIVATE).edit().clear().commit();
        context.getSharedPreferences("Intercepts", Context.MODE_PRIVATE).edit().clear().commit();
    }

    @Test
    public void onCreate_notificationIntercept_usesDialogLayout() throws Exception {
        InteractionActivity activity = Robolectric.buildActivity(InteractionActivity.class, surveyIntent()).create().get();
        assertNotNull(activity.findViewById(R.id.dialogContent));
    }

    @Test
    public void setUpIntercept_notificationInterceptWithMatchingRule_skipsRuleSetup() throws Exception {
        JSONObject intercept = notificationInterceptJson()
                .put("rules", new JSONArray().put(new JSONObject()
                        .put("name", "DAY")
                        .put("value", "Monday,Tuesday,Wednesday,Thursday,Friday,Saturday,Sunday")));
        SharedPreferenceManager.getInstance(context).saveProject(
                new JSONObject().put("intercepts", new JSONArray().put(intercept)).toString());

        Method m = QuestionProCX.class.getDeclaredMethod("setUpIntercept");
        m.setAccessible(true);
        m.invoke(QuestionProCX.getInstance());

        assertFalse(interceptSatisfiedRules().containsKey(1916));
    }

    private Intent surveyIntent() throws Exception {
        Intent intent = new Intent(context, InteractionActivity.class);
        intent.putExtra("INTERCEPT", Intercept.fromJSON(notificationInterceptJson()));
        return intent;
    }

    private JSONObject notificationInterceptJson() throws Exception {
        return new JSONObject()
                .put("id", 1916)
                .put("type", "NOTIFICATION")
                .put("surveyId", 13724906)
                .put("condition", "OR")
                .put("rules", new JSONArray())
                .put("metaData", new JSONObject().put("visitorStatus", "MATCHED"))
                .put("widgetSettings", new JSONObject().put("position", "CENTER_CENTER")
                        .put("widgetWindowHeight", 60).put("widgetWindowWidth", 80));
    }

    private static AtomicInteger runningActivities() throws Exception {
        return (AtomicInteger) getStatic(QuestionProCX.class, "runningActivities");
    }

    @SuppressWarnings("unchecked")
    private static Map<Integer, ?> interceptSatisfiedRules() throws Exception {
        return (Map<Integer, ?>) getStatic(QuestionProCX.class, "interceptSatisfiedRules");
    }

    private static Object getStatic(Class<?> c, String name) throws Exception {
        Field f = c.getDeclaredField(name);
        f.setAccessible(true);
        return f.get(null);
    }

    private static void setStatic(Class<?> c, String name, Object value) throws Exception {
        Field f = c.getDeclaredField(name);
        f.setAccessible(true);
        f.set(null, value);
    }
}
