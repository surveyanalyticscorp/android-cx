package com.questionpro.cxlib;

import android.content.Context;
import android.content.Intent;
import android.os.Looper;
import android.webkit.WebView;

import androidx.test.core.app.ApplicationProvider;

import com.questionpro.cxlib.dataconnect.CXHttpResponse;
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
public class SurveyAvailabilityTest {

    private static final String URL = "https://www.questionpro.com/t/abc";

    private Context context;
    private String successUrl;
    private JSONObject failure;

    @Before
    public void setUp() throws Exception {
        context = ApplicationProvider.getApplicationContext();
        Field f = SharedPreferenceManager.class.getDeclaredField("instance");
        f.setAccessible(true);
        f.set(null, null);
        successUrl = null;
        failure = null;
    }

    @Test
    public void surveyResponse_emptyJsonOn200_reportsUnavailable() throws Exception {
        handle(200, "{}");
        assertNull(successUrl);
        assertTrue(CXApiHandler.isSurveyUnavailable(failure));
    }

    @Test
    public void surveyResponse_urlOn200_reportsUrl() throws Exception {
        handle(200, "{\"surveyURL\":\"" + URL + "\"}");
        assertEquals(URL, successUrl);
    }

    @Test
    public void surveyResponse_serverError_isNotUnavailable() throws Exception {
        handle(500, "");
        assertNotNull(failure);
        assertFalse(CXApiHandler.isSurveyUnavailable(failure));
    }

    @Test
    public void surveyResponse_rejectedWithMessage_isNotUnavailable() throws Exception {
        handle(400, "{\"error\":\"bad\"}");
        assertNotNull(failure);
        assertFalse(CXApiHandler.isSurveyUnavailable(failure));
    }

    @Test
    public void isSurveyUnavailable_null_false() {
        assertFalse(CXApiHandler.isSurveyUnavailable(null));
    }

    @Test
    public void interactionActivity_withSurveyUrl_loadsItWithoutFetching() throws Exception {
        Intent intent = new Intent(context, InteractionActivity.class)
                .putExtra("INTERCEPT", intercept())
                .putExtra("SURVEY_URL", URL);
        InteractionActivity activity = Robolectric.buildActivity(InteractionActivity.class, intent).create().get();
        Field f = InteractionActivity.class.getDeclaredField("webView");
        f.setAccessible(true);
        assertEquals(URL, shadowOf((WebView) f.get(activity)).getLastLoadedUrl());
    }

    private void handle(int code, String content) throws Exception {
        CXHttpResponse response = new CXHttpResponse();
        response.setCode(code);
        response.setContent(content);
        new CXApiHandler(context, new IQuestionProApiCallback() {
            @Override public void OnApiCallbackFailed(JSONObject error) { failure = error; }
            @Override public void onApiCallbackSuccess(Intercept intercept, String surveyUrl) { successUrl = surveyUrl; }
        }).handleInterceptSurveyResponse(intercept(), response);
        shadowOf(Looper.getMainLooper()).idle();
    }

    private static Intercept intercept() throws Exception {
        return Intercept.fromJSON(new JSONObject().put("id", 1916).put("type", "PROMPT")
                .put("surveyId", 13724906).put("condition", "OR").put("rules", new JSONArray()));
    }
}
