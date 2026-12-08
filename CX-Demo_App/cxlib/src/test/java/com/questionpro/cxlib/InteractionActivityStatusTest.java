package com.questionpro.cxlib;

import android.content.Context;
import android.content.Intent;
import android.webkit.WebView;
import android.webkit.WebViewClient;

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

import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class InteractionActivityStatusTest {

    private static final String SURVEY = "https://www.questionpro.com/t/abc";

    private InteractionActivity activity;
    private WebView webView;
    private WebViewClient client;

    @Before
    public void setUp() throws Exception {
        Context context = ApplicationProvider.getApplicationContext();
        Field f = SharedPreferenceManager.class.getDeclaredField("instance");
        f.setAccessible(true);
        f.set(null, null);
        Intent intent = new Intent(context, InteractionActivity.class).putExtra("INTERCEPT",
                Intercept.fromJSON(new JSONObject().put("id", 1916).put("type", "PROMPT")
                        .put("surveyId", 13724906).put("condition", "OR").put("rules", new JSONArray())));
        activity = Robolectric.buildActivity(InteractionActivity.class, intent).create().get();
        webView = (WebView) get("webView");
        client = shadowOf(webView).getWebViewClient();
        set("surveyHost", "www.questionpro.com");
    }

    @Test
    public void onPageFinished_surveyPage_marksLaunched() throws Exception {
        client.onPageFinished(webView, SURVEY);
        assertTrue((Boolean) get("launchedSent"));
    }

    @Test
    public void onPageFinished_otherHost_notLaunched() throws Exception {
        client.onPageFinished(webView, "https://example.com/page");
        assertFalse((Boolean) get("launchedSent"));
    }

    @Test
    public void onPageFinished_completionPage_notLaunchedButCompleted() throws Exception {
        client.onPageFinished(webView, SURVEY + "#autoClose");
        assertFalse((Boolean) get("launchedSent"));
        assertTrue((Boolean) get("surveyCompleted"));
    }

    @Test
    public void onPageFinished_afterLoadError_notLaunched() throws Exception {
        client.onReceivedError(webView, -2, "fail", SURVEY);
        client.onPageFinished(webView, SURVEY);
        assertFalse((Boolean) get("launchedSent"));
    }

    @Test
    public void doUpdateVisitedHistory_exitSurveyUrl_marksCompleted() throws Exception {
        client.doUpdateVisitedHistory(webView, "https://www.questionpro.com/exitsurvey", false);
        assertTrue((Boolean) get("surveyCompleted"));
    }

    @Test
    public void doUpdateVisitedHistory_completionOnOtherHost_notCompleted() throws Exception {
        client.doUpdateVisitedHistory(webView, "https://example.com/exitsurvey", false);
        assertFalse((Boolean) get("surveyCompleted"));
    }

    @Test
    public void doUpdateVisitedHistory_aboutBlank_notCompleted() throws Exception {
        client.doUpdateVisitedHistory(webView, "about:blank", false);
        assertFalse((Boolean) get("surveyCompleted"));
    }

    @Test
    public void doUpdateVisitedHistory_beforeSurveyUrlKnown_notCompleted() throws Exception {
        set("surveyHost", null);
        client.doUpdateVisitedHistory(webView, SURVEY + "#autoClose", false);
        assertFalse((Boolean) get("surveyCompleted"));
    }

    @Test
    public void markCompleted_afterLoadError_notCompleted() throws Exception {
        client.onReceivedError(webView, -2, "fail", SURVEY);
        client.doUpdateVisitedHistory(webView, SURVEY + "#autoClose", false);
        assertFalse((Boolean) get("surveyCompleted"));
    }

    private Object get(String name) throws Exception {
        Field f = InteractionActivity.class.getDeclaredField(name);
        f.setAccessible(true);
        return f.get(activity);
    }

    private void set(String name, Object value) throws Exception {
        Field f = InteractionActivity.class.getDeclaredField(name);
        f.setAccessible(true);
        f.set(activity, value);
    }
}
