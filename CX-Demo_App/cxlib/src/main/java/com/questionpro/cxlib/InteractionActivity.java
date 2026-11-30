package com.questionpro.cxlib;

import android.annotation.SuppressLint;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.util.DisplayMetrics;
import android.util.Log;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.widget.ImageViewCompat;
import androidx.fragment.app.FragmentActivity;

import com.questionpro.cxlib.enums.VisitorStatus;
import com.questionpro.cxlib.interaction.MyWebChromeClient;
import com.questionpro.cxlib.interfaces.IQuestionProInitCallback;
import com.questionpro.cxlib.model.Intercept;
import com.questionpro.cxlib.model.WidgetSettings;
import com.questionpro.cxlib.util.CXUtils;

import org.json.JSONObject;

import java.io.Serializable;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class InteractionActivity extends FragmentActivity implements
        MyWebChromeClient.ProgressListener,
        IInteractionCallback {
    private final String LOG_TAG="InteractionActivity";
    private static final String OUTCOME_TAG = "CXSurveyOutcome";
    private ProgressBar progressBar;
    private ProgressBar loadingSpinner;

    private WebView webView;
    private Intercept intercept;
    private volatile String surveyHost;
    private volatile boolean firstPageFinished;
    private boolean launchedSent;
    private volatile boolean surveyStarted;
    private volatile boolean surveyCompleted;
    private volatile boolean pageLoadErrorExit;
    private volatile String closeReason = "unknown";
    private volatile String launchSkipReason;

    //private SharedPreferenceManager preferenceManager;
    protected static InteractionActivity currentActivity = null;


    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        //preferenceManager = new SharedPreferenceManager(this);

        /*if(CXGlobalInfo.getConfigType().equals(ConfigType.INTERCEPT.name())) {
            initIntercept();
        }else{
            initSurveys();
        }*/
        initIntercept();
    }

    private void initIntercept(){
        Serializable surveyIdSerializable = getIntent().getSerializableExtra("INTERCEPT");
        if (surveyIdSerializable != null) {
            intercept = (Intercept) surveyIdSerializable;
            CXGlobalInfo.updateCXPayloadWithSurveyId(intercept.surveyId);
            if(intercept.type.equals(InterceptType.PROMPT.name())) {
                setContentView(R.layout.cx_webview_dialog);
            } else {
                setContentView(R.layout.cx_webview_fullscreen);
            }
            setupWebview();
            applyWidgetSettings();
            getInterceptSurveyDetails();
        }else{
            launchSkipReason = "missing intercept data";
            setContentView(R.layout.cx_webview_dialog);
            new CXApiHandler(this).logError("Intercept data missing — activity launched without INTERCEPT extra.", 500, "/launchSurvey", null, "ActivityLaunchException");
            showErrorDialog(getString(R.string.cx_error_survey_id_null));
        }
    }

    private void setupWebview(){
        ImageButton closeButton = (ImageButton)findViewById(R.id.closeButton);
        closeButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                closeReason = "close_button";
                finish();
            }
        });

        //CXUtils.lockOrientation(this);
        progressBar = (ProgressBar) findViewById(R.id.progressBar);
        loadingSpinner = (ProgressBar) findViewById(R.id.loadingSpinner);
        webView = (WebView) findViewById(R.id.surveyWebView);

        webView.setWebViewClient(new CXWebViewClient());
        webView.setWebChromeClient(new MyWebChromeClient(InteractionActivity.this));
        webView.setVerticalScrollBarEnabled(false);
        webView.setHorizontalScrollBarEnabled(false);
        webView.getSettings().setJavaScriptEnabled(true);
        webView.getSettings().setLoadWithOverviewMode(true);
        webView.getSettings().setUseWideViewPort(true);
        webView.clearHistory();
        String defaultUA = webView.getSettings().getUserAgentString();
        webView.getSettings().setUserAgentString(defaultUA + " AndroidWebView");
        webView.setLayerType(View.LAYER_TYPE_HARDWARE, null);
        webView.setBackgroundColor(Color.WHITE);

        /*int density = (int)getResources().getDisplayMetrics().density;
        webView.getSettings().setTextZoom(100 * density);*/
        webView.getSettings().setTextZoom(90);
    }

    private void applyWidgetSettings() {
        if (intercept == null || intercept.widgetSettings == null) {
            applyDefaultPromptSize();
            return;
        }
        WidgetSettings ws = intercept.widgetSettings;

        // --- TopBar: applies to both PROMPT and FULL_SCREEN ---
        View topBarContainer = findViewById(R.id.topBarContainer);
        if (topBarContainer != null && !CXUtils.isEmpty(ws.backgroundColor)) {
            try { topBarContainer.setBackgroundColor(Color.parseColor(ws.backgroundColor)); }
            catch (IllegalArgumentException e) { Log.w(LOG_TAG, "Invalid backgroundColor: " + ws.backgroundColor); }
        }

        TextView widgetTitleText = findViewById(R.id.widgetTitleText);
        ImageButton closeButton = findViewById(R.id.closeButton);

        if (!CXUtils.isEmpty(ws.widgetTitle)) {
            if (widgetTitleText != null) {
                widgetTitleText.setVisibility(View.VISIBLE);
                widgetTitleText.setText(ws.widgetTitle);
            }
        }

        if (!CXUtils.isEmpty(ws.textColor)) {
            try {
                int textColor = Color.parseColor(ws.textColor);
                if (widgetTitleText != null) widgetTitleText.setTextColor(textColor);
            } catch (IllegalArgumentException e) { Log.w(LOG_TAG, "Invalid textColor: " + ws.textColor); }
        }

        if (!CXUtils.isEmpty(ws.iconColor)) {
            try {
                int iconColor = Color.parseColor(ws.iconColor);
                if (closeButton != null) ImageViewCompat.setImageTintList(closeButton, android.content.res.ColorStateList.valueOf(iconColor));
            } catch (IllegalArgumentException e) { Log.w(LOG_TAG, "Invalid textColor: " + ws.textColor); }
        }

        // --- Size & position: PROMPT only ---
        if (InterceptType.PROMPT.name().equals(intercept.type)) {
            applyPromptPositionAndSize(ws);
            applyRoundedCorners();
        }
    }

    private void applyRoundedCorners() {
        LinearLayout dialogContent = findViewById(R.id.dialogContent);
        if (dialogContent == null) return;

        float radius = getResources().getDimension(R.dimen.cx_prompt_corner_radius);
        dialogContent.setOutlineProvider(new android.view.ViewOutlineProvider() {
            @Override
            public void getOutline(android.view.View view, android.graphics.Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), radius);
            }
        });
        dialogContent.setClipToOutline(true);
    }

    private void applyDefaultPromptSize() {
        if (intercept == null || !InterceptType.PROMPT.name().equals(intercept.type))
            return;

        LinearLayout dialogContent = findViewById(R.id.dialogContent);
        if (dialogContent == null)
            return;

        DisplayMetrics dm = new DisplayMetrics();
        getWindowManager().getDefaultDisplay().getMetrics(dm);
        int height = (int) (dm.heightPixels * 0.7);
        int width = (int) (dm.widthPixels * 0.9);
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(width, height);
        params.gravity = Gravity.CENTER;
        dialogContent.setLayoutParams(params);
        applyRoundedCorners();
    }

    private void applyPromptPositionAndSize(WidgetSettings ws) {
        LinearLayout dialogContent = findViewById(R.id.dialogContent);
        if (dialogContent == null) return;

        DisplayMetrics dm = new DisplayMetrics();
        getWindowManager().getDefaultDisplay().getMetrics(dm);

        int width  = (ws.widgetWindowWidth  > 0 && ws.widgetWindowWidth  <= 100)
                ? (int) (dm.widthPixels  * ws.widgetWindowWidth  / 100.0)
                : FrameLayout.LayoutParams.MATCH_PARENT;
        int height = (ws.widgetWindowHeight > 0 && ws.widgetWindowHeight <= 100)
                ? (int) (dm.heightPixels * ws.widgetWindowHeight / 100.0)
                : FrameLayout.LayoutParams.WRAP_CONTENT;

        int verticalGravity;
        switch (ws.verticalPosition == null ? "" : ws.verticalPosition) {
            case "TOP":
                verticalGravity = Gravity.TOP;
                break;
            case "BOTTOM":
                verticalGravity = Gravity.BOTTOM;
                break;
            default:
                verticalGravity = Gravity.CENTER_VERTICAL;
                break; // CENTER
        }

        int horizontalGravity;
        switch (ws.horizontalPosition == null ? "" : ws.horizontalPosition) {
            case "LEFT":
                horizontalGravity = Gravity.START;
                break;
            case "RIGHT":
                horizontalGravity = Gravity.END;
                break;
            default:
                horizontalGravity = Gravity.CENTER_HORIZONTAL;
                break; // CENTER
        }

        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(width, height);
        params.gravity = verticalGravity | horizontalGravity;

        // InteractionActivity uses Theme.Translucent.NoTitleBar, so its window draws
        // behind the system status bar (top) and navigation bar (bottom). For TOP and
        // BOTTOM positions we defer layout until WindowInsets are available, then add
        // the exact system-bar margin so the dialog content is never clipped behind them.
        final String vPos = ws.verticalPosition == null ? "" : ws.verticalPosition;
        if ("TOP".equals(vPos) || "BOTTOM".equals(vPos)) {
            ViewCompat.setOnApplyWindowInsetsListener(dialogContent, (view, insets) -> {
                Insets sysBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
                if ("TOP".equals(vPos)) {
                    params.topMargin = sysBars.top + 10;
                } else {
                    params.bottomMargin = sysBars.bottom + 10;
                }
                view.setLayoutParams(params);
                ViewCompat.setOnApplyWindowInsetsListener(view, null); // one-shot
                return insets;
            });
            ViewCompat.requestApplyInsets(dialogContent);
        }

        dialogContent.setLayoutParams(params);
    }

    private void getInterceptSurveyDetails(){
        try {
            loadingSpinner.setVisibility(View.VISIBLE);
            new CXApiHandler(this, this).getInterceptSurvey(intercept);
        }catch (Exception e){
            String msg = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
            launchSkipReason = "eligibility check failed: " + msg;
            Log.e(LOG_TAG, "Failed to fetch intercept survey details", e);
            new CXApiHandler(this).logError(msg, 500, CXConstants.PATH_INTERCEPT_SURVEY, e, "Exception");
            notifyError(msg);
            finish();
        }
    }

    private void getSurveyDetails(long surveyId){
        try {
            loadingSpinner.setVisibility(View.VISIBLE);
            new CXApiHandler(this, this).getSurvey(surveyId);
        }catch (Exception e){
            String msg = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
            Log.e(LOG_TAG, "Failed to fetch survey details", e);
            new CXApiHandler(this).logError(msg, 500, CXConstants.PATH_SURVEY, e, "Exception");
            notifyError(msg);
            finish();
        }
    }

    @Override
    public void onSurveyUrlReady(Intercept responseIntercept, String surveyUrl) {
        CXUtils.printLog("Datta", "Survey url: " + surveyUrl);
        if (CXUtils.isEmpty(surveyUrl)) {
            launchSkipReason = "empty survey URL";
            notifyError("Survey URL is empty.");
            finish();
            return;
        }
        launchSurvey(surveyUrl);
    }

    @Override
    public void onSurveyUrlFailed(JSONObject response) {
        String reason = extractReason(response);
        launchSkipReason = "eligibility rejected: " + reason;
        Log.e(LOG_TAG, "Survey load failed: " + reason);
        notifyError(reason);
        finish();
    }

    private void notifyError(String reason) {
        IQuestionProInitCallback initCallback = QuestionProCX.getInstance().getInitCallback();
        if (initCallback != null && intercept != null) {
            initCallback.onError(intercept.id, reason);
        }
    }

    private String extractReason(JSONObject response) {
        try {
            if (response != null) {
                // "error" can be a nested object {"message":"..."} or a plain string
                if (response.has("error")) {
                    Object error = response.get("error");
                    if (error instanceof JSONObject) {
                        String msg = ((JSONObject) error).optString("message", "");
                        if (!msg.isEmpty()) return msg;
                    } else {
                        String msg = error.toString();
                        if (!msg.isEmpty()) return msg;
                    }
                }
                if (response.has("message")) {
                    return response.getString("message");
                }
            }
        } catch (Exception e) {
            Log.e(LOG_TAG, "Failed to parse error response", e);
        }
        return getString(R.string.cx_error_survey_load_failed);
    }

    private void launchSurvey(String url){
        if (!CXUtils.isNetworkConnectionPresent(this)) {
            launchSkipReason = "no network";
            String msg = "No internet connection. Unable to load the survey.";
            new CXApiHandler(this).logError(msg, 0, "/launchSurvey", null, "NetworkError");
            notifyError(msg);
            finish();
            return;
        }
        SharedPreferenceManager.getInstance(this).saveInterceptIdForLaunchedSurvey(
                intercept.id, CXUtils.getCurrentLocalTimeInMillis());

        surveyHost = Uri.parse(url).getHost();
        webView.loadUrl(url);
    }

    private void showErrorDialog(String errorMsg){
        AlertDialog.Builder builder = new AlertDialog.Builder(InteractionActivity.this, AlertDialog.THEME_HOLO_LIGHT);
        builder.setMessage(errorMsg);
        builder.setCancelable(false);
        builder.setPositiveButton(R.string.cx_dialog_ok, new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface dialog, int which) {
                InteractionActivity.this.finish();
            }
        });
        AlertDialog alertDialog = builder.create();
        alertDialog.show();

    }

    @Override
    public void onUpdateProgress(int progressValue) {
        try {
            if (progressBar != null) {
                progressBar.setProgress(progressValue);
                if (progressValue >= 40) {
                    loadingSpinner.setVisibility(View.GONE);
                }
                if (progressValue == 100) {
                    progressBar.setVisibility(View.GONE);
                }
            }
        }catch (Exception e){e.printStackTrace();}
    }

    @Override
    protected void onStart() {
        super.onStart();
        currentActivity = this;
        QuestionProCX.getInstance().onStart(this);
    }

    @Override
    protected void onStop() {
        super.onStop();
        QuestionProCX.getInstance().onStop(this);
        if (currentActivity == this) {
            currentActivity = null;
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        boolean changingConfigurations = isChangingConfigurations();
        assert !launchedSent || firstPageFinished;
        if (!launchedSent) {
            String skipReason = launchSkipReason;
            if (skipReason == null) {
                skipReason = changingConfigurations ? "activity recreated before survey page loaded"
                        : "closed by user before survey page loaded";
            }
            logOutcome("no LAUNCHED: " + skipReason);
        }
        if (changingConfigurations) return;
        boolean started = surveyStarted;
        boolean completed = surveyCompleted;
        String reason = closeReason;
        logOutcome("SESSION_END started=" + started + " completed=" + completed + " reason=" + reason);
        if (!completed) {
            logOutcome("CANCELLED reason=" + reason + " started=" + started);
        }
    }

    static void logOutcome(String msg) {
        if (BuildConfig.DEBUG) {
            Log.d(OUTCOME_TAG, msg);
        }
    }

    private static boolean isCompletionUrl(String url) {
        return url != null && !"about:blank".equals(url)
                && (url.contains("#autoClose") || url.contains("exitsurvey"));
    }

    private boolean isSurveyHost(Uri uri) {
        String host = surveyHost;
        return host != null && host.equals(uri.getHost());
    }

    private synchronized void markSurveyStarted(String source, String url) {
        if (firstPageFinished && !surveyStarted && !surveyCompleted) {
            surveyStarted = true;
            logOutcome("STARTED via " + source + " " + url);
        }
    }

    private synchronized void markSurveyCompleted(String url, boolean viaHistory) {
        assert !surveyCompleted || surveyStarted;
        if (!pageLoadErrorExit && !surveyCompleted && isCompletionUrl(url)
                && isSurveyHost(Uri.parse(url))) {
            if (!surveyStarted) {
                surveyStarted = true;
                logOutcome("STARTED implied by completion");
            }
            surveyCompleted = true;
            logOutcome("COMPLETED trigger: " + url + (viaHistory ? " via history" : ""));
            if (intercept != null) new CXApiHandler(InteractionActivity.this).submitFeedback(intercept, VisitorStatus.COMPLETED.name());
        }
    }

    private static final ScheduledExecutorService worker = Executors.newSingleThreadScheduledExecutor();
    private void runTimer(String url) {
        Runnable task = new Runnable() {
            public void run() {
                if (!isFinishing()) {
                    launchSkipReason = "auto-closed on non-survey page " + url;
                }
                closeReason = "auto_close";
                finish();
            }
        };
        worker.schedule(task, 3, TimeUnit.SECONDS);
    }
    private class CXWebViewClient extends WebViewClient {

        private boolean pageLoadError = false;

        @Override
        public void onPageStarted(WebView view, String url, Bitmap favicon) {
            logOutcome("PAGE_STARTED " + url);
            if (url != null && !isCompletionUrl(url) && isSurveyHost(Uri.parse(url))) {
                markSurveyStarted("page load", url);
            }
            pageLoadError = false;
            progressBar.setVisibility(View.VISIBLE);
        }

        @Override
        public boolean shouldOverrideKeyEvent(WebView view, KeyEvent event) {
            if (event.getAction() == KeyEvent.ACTION_DOWN) {
                switch (event.getKeyCode()) {
                    case KeyEvent.KEYCODE_BACK:
                        if (view.canGoBack()) {
                            view.goBack();
                        } else {
                            closeReason = "back";
                            finish();
                        }
                        return false;
                }
            }
            return super.shouldOverrideKeyEvent(view, event);
        }

        @Override
        public void onPageFinished(WebView view, String url) {
            logOutcome("PAGE_FINISHED " + url);
            firstPageFinished = true;
            progressBar.setVisibility(View.GONE);
            if (pageLoadError) return;
            if (!launchedSent && intercept != null && !pageLoadErrorExit && !isFinishing()
                    && !isDestroyed() && url != null && isSurveyHost(Uri.parse(url))
                    && !isCompletionUrl(url)) {
                launchedSent = true;
                logOutcome("LAUNCHED trigger: first survey page loaded " + url);
                new CXApiHandler(InteractionActivity.this).submitFeedback(intercept, VisitorStatus.LAUNCHED.name());
            }
            markSurveyCompleted(url, false);
            if(intercept != null && intercept.interceptSettings != null && intercept.interceptSettings.autoCloseOnCompletion) {
                if (url.contains("#autoClose") || !url.contains("questionpro") || url.contains("exitsurvey")) {
                    runTimer(url);
                }
            }
        }

        @Override
        public void doUpdateVisitedHistory(WebView view, String url, boolean isReload) {
            super.doUpdateVisitedHistory(view, url, isReload);
            logOutcome("HISTORY " + url + " reload=" + isReload);
            markSurveyCompleted(url, true);
        }

        @Override
        public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
            if (BuildConfig.DEBUG) {
                String method = request.getMethod();
                Uri url = request.getUrl();
                if (!"GET".equals(method) && isSurveyHost(url)) {
                    logOutcome("REQUEST " + method + " " + url + " mainFrame=" + request.isForMainFrame());
                    String path = url.getPath();
                    if ("POST".equals(method) && path != null && path.contains("TakeSurvey")) {
                        markSurveyStarted("POST", url.toString());
                    }
                }
            }
            return super.shouldInterceptRequest(view, request);
        }

        @Override
        public void onReceivedError(WebView view, int errorCode, String description, String failingUrl) {
            pageLoadError = true;
            pageLoadErrorExit = true;
            launchSkipReason = "page load error " + failingUrl + " (code " + errorCode + ")";
            progressBar.setVisibility(View.GONE);
            String msg = "Survey failed to load: " + description + " (code " + errorCode + ")";
            Log.e(LOG_TAG, msg);
            new CXApiHandler(InteractionActivity.this).logError(msg, errorCode, failingUrl, null, "WebViewError");
            notifyError(msg);
            closeReason = "error";
            finish();
        }

        @Override
        public void onReceivedHttpError(WebView view, WebResourceRequest request,
                                        WebResourceResponse errorResponse) {
            // only handle errors on the main frame URL, not sub-resources
            if (!request.isForMainFrame()) return;
            pageLoadError = true;
            pageLoadErrorExit = true;
            progressBar.setVisibility(View.GONE);
            int statusCode = errorResponse.getStatusCode();
            launchSkipReason = "page load error " + request.getUrl() + " (HTTP " + statusCode + ")";
            String msg = "Survey page returned HTTP " + statusCode;
            Log.e(LOG_TAG, msg);
            new CXApiHandler(InteractionActivity.this).logError(msg, statusCode, request.getUrl().toString(), null, "WebViewHttpError");
            notifyError(msg);
            closeReason = "error";
            finish();
        }
    }

    @Override
    public void onBackPressed() {
        if(intercept != null && intercept.type.equals(InterceptType.EMBED.name())){
            closeReason = "back";
            super.onBackPressed();
        }
    }
}
