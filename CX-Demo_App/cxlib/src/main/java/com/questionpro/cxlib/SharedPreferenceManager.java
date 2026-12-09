package com.questionpro.cxlib;

import android.content.Context;
import android.content.SharedPreferences;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import com.questionpro.cxlib.model.Intercept;
import com.questionpro.cxlib.util.CXUtils;

import org.json.JSONArray;
import org.json.JSONObject;

import java.lang.reflect.Type;
import java.util.HashMap;
import java.util.Map;

class SharedPreferenceManager {
    protected static final String PREF_NAME="questionpro_cx";
    private static final String PREF_NAME_INTERCEPTS="Intercepts";
    private final String KEY_PROJECTS = "Projects";
    private final String KEY_VISITORS_UUID = "visitors_uuid";
    private final String KEY_LAUNCHED_SURVEYS = "launched_surveys";
    private static final String KEY_SDK_API_KEY = "sdk_api_key";
    private static final String KEY_SDK_PAYLOAD = "sdk_payload";
    private static String interceptProjectStr;
    private static String visitorUUID;
    private final Context context;
    private static SharedPreferenceManager instance;


    private SharedPreferenceManager(Context context){
        this.context = context.getApplicationContext();
    }

    protected static synchronized SharedPreferenceManager getInstance(Context context) {
        if (instance == null) {
            instance = new SharedPreferenceManager(context);
        }
        return instance;
    }

    private SharedPreferences getPrefs() {
        return this.context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    private SharedPreferences getPersistedPrefs() {
        return this.context.getSharedPreferences(PREF_NAME_INTERCEPTS, Context.MODE_PRIVATE);
    }

    private static final String KEY_PROJECT_CACHE_TIME = "project_cache_time";

    void saveProject(String project){
        interceptProjectStr = project;
        getPersistedPrefs().edit()
                .putString(KEY_PROJECTS, project)
                .putLong(KEY_PROJECT_CACHE_TIME, System.currentTimeMillis())
                .apply();
    }

    String getProject(){
        if(CXUtils.isEmpty(interceptProjectStr)){
            interceptProjectStr = getPersistedPrefs().getString(KEY_PROJECTS, "");
        }
        return interceptProjectStr;
    }

    long getProjectCacheAge() {
        long savedTime = getPersistedPrefs().getLong(KEY_PROJECT_CACHE_TIME, 0);
        if (savedTime == 0)
            return Long.MAX_VALUE;
        return System.currentTimeMillis() - savedTime;
    }

    void saveVisitorsUUID(String uuid){
        visitorUUID = uuid;
        getPersistedPrefs().edit().putString(KEY_VISITORS_UUID, uuid).apply();
    }

    String getVisitorsUUID(){
        if(CXUtils.isEmpty(visitorUUID)){
            visitorUUID = getPersistedPrefs().getString(KEY_VISITORS_UUID, "");
        }
        return visitorUUID;
    }

    Intercept getInterceptById(int interceptId) throws Exception{
        JSONArray interceptArray = new JSONObject(getProject()).getJSONArray("intercepts");
        for(int i = 0; i < interceptArray.length(); i++){
            Intercept intercept = Intercept.fromJSON(interceptArray.getJSONObject(i));
            if(intercept.id == interceptId)
                return intercept;
        }
        return null;
    }



    Intercept getNotificationInterceptByEvent(String eventName) throws Exception {
        String project = getProject();
        if (CXUtils.isEmpty(project)) return null;
        JSONArray interceptArray = new JSONObject(project).getJSONArray("intercepts");
        for (int i = 0; i < interceptArray.length(); i++) {
            Intercept intercept = Intercept.fromJSON(interceptArray.getJSONObject(i));
            if (!"NOTIFICATION".equals(intercept.type)) continue;
            for (String name : intercept.events) {
                if (name.trim().equalsIgnoreCase(eventName.trim())) return intercept;
            }
        }
        return null;
    }

    int getInterceptSurveyId(int interceptId) throws Exception{
        JSONArray interceptArray = new JSONObject(getProject()).getJSONArray("intercepts");
        for(int i = 0; i < interceptArray.length(); i++){
            Intercept intercept = Intercept.fromJSON(interceptArray.getJSONObject(i));
            if(intercept.id == interceptId)
                return intercept.surveyId;
        }
        return -1;
    }

    private static final String KEY_ERROR_LOG_QUEUE = "error_log_queue";
    private static final int MAX_ERROR_LOG_QUEUE_SIZE = 20;

    synchronized void enqueueErrorLog(String payload) {
        try {
            JSONArray queue = getErrorLogQueue();
            if (queue.length() >= MAX_ERROR_LOG_QUEUE_SIZE) {
                // drop the oldest entry to make room
                JSONArray trimmed = new JSONArray();
                for (int i = 1; i < queue.length(); i++) trimmed.put(queue.getString(i));
                queue = trimmed;
            }
            queue.put(payload);
            getPrefs().edit().putString(KEY_ERROR_LOG_QUEUE, queue.toString()).apply();
        } catch (Exception e) {
            // silently ignore — queue is best-effort
        }
    }

    synchronized JSONArray drainErrorLogQueue() {
        JSONArray queue = getErrorLogQueue();
        if (queue.length() > 0) {
            getPrefs().edit().remove(KEY_ERROR_LOG_QUEUE).apply();
        }
        return queue;
    }

    private JSONArray getErrorLogQueue() {
        String json = getPrefs().getString(KEY_ERROR_LOG_QUEUE, null);
        if (json != null) {
            try { return new JSONArray(json); } catch (Exception ignored) {}
        }
        return new JSONArray();
    }

    private static final int MAX_VIEW_COUNT = 10_000;
    int updateViewCountForTag(String tag){
        int current = getViewCountForTag(tag);
        if (current >= MAX_VIEW_COUNT) return current;
        int updatedViewCount = current + 1;
        getPersistedPrefs().edit().putInt(tag, updatedViewCount).apply();
        return updatedViewCount;
    }

    void resetViewCountForTag(String tag){
        getPersistedPrefs().edit().putInt(tag, 0).apply();
    }
    private int getViewCountForTag(String tag){
        return getPersistedPrefs().getInt(tag,0);
    }

    void saveCustomDataMappings(HashMap<String, String> customDataMappings){
        HashMap<String, String> existingMappings = getCustomDataMappingsMap();

        existingMappings.putAll(customDataMappings);

        Gson gson = new Gson();
        String json = gson.toJson(existingMappings);
        getPersistedPrefs().edit().putString(CXConstants.CUSTOM_DATA_MAPPINGS, json).apply();
    }

    void clearCustomDataMappings(){
        getPersistedPrefs().edit().remove(CXConstants.CUSTOM_DATA_MAPPINGS).apply();
        getPrefs().edit().remove(CXConstants.CUSTOM_DATA_MAPPINGS).apply();
    }

    private HashMap<String, String> getCustomDataMappingsMap(){
        String json = getCustomDataMappings();
        if (json != null) {
            try {
                Gson gson = new Gson();
                Type type = new TypeToken<HashMap<String, String>>(){}.getType();
                return gson.fromJson(json, type);
            } catch (Exception e) {
                return new HashMap<>();
            }
        }
        return new HashMap<>();
    }

    // Persisted so a notification survey opened from the background or a killed app still maps them.
    // Falls back to the session store, where SDK versions before this one saved them.
    String getCustomDataMappings(){
        String json = getPersistedPrefs().getString(CXConstants.CUSTOM_DATA_MAPPINGS, null);
        return json != null ? json : getPrefs().getString(CXConstants.CUSTOM_DATA_MAPPINGS, null);
    }

    // Persisted — once excluded, never re-send for this visitor+intercept
    void saveVisitorStatusForIntercept(int interceptId, String status) {
        getPersistedPrefs().edit().putString("visitor_status_" + interceptId, status).apply();
    }

    String getVisitorStatusForIntercept(int interceptId) {
        return getPersistedPrefs().getString("visitor_status_" + interceptId, "");
    }

    // Persisted so a notification tap or push can reach the API in a process where init() has not run yet
    void saveSdkConfig(String apiKey, String payload) {
        getPersistedPrefs().edit()
                .putString(KEY_SDK_API_KEY, apiKey)
                .putString(KEY_SDK_PAYLOAD, payload)
                .apply();
    }

    String getSdkApiKey() {
        return getPersistedPrefs().getString(KEY_SDK_API_KEY, null);
    }

    String getSdkPayload() {
        return getPersistedPrefs().getString(KEY_SDK_PAYLOAD, null);
    }

    void resetPreferences(){
        //interceptStr = null;
        getPrefs().edit().clear().apply();
    }


    void saveInterceptIdForLaunchedSurvey(int interceptId, long time){
        SharedPreferences prefs = getPersistedPrefs();
        Map<Integer, Long> myMap = getLaunchedSurveysMap(prefs);

        myMap.put(interceptId, time);
        Gson gson = new Gson();
        String json = gson.toJson(myMap);
        prefs.edit().putString(KEY_LAUNCHED_SURVEYS,json).apply();
    }

    long getLaunchedInterceptTime(int interceptId){
        Map<Integer, Long> myMap = getLaunchedSurveysMap(getPersistedPrefs());
        if (myMap.containsKey(interceptId))
            return myMap.get(interceptId) != null ? myMap.get(interceptId) : 0;
        return 0;
    }

    boolean isSurveyAlreadyLaunched(int interceptId){
        return getLaunchedSurveysMap(getPersistedPrefs()).containsKey(interceptId);
    }

    private Map<Integer, Long> getLaunchedSurveysMap(SharedPreferences prefs){
        String json = prefs.getString(KEY_LAUNCHED_SURVEYS, null);
        if (json != null) {
            try {
                Gson gson = new Gson();
                Type type = new TypeToken<Map<Integer, Long>>(){}.getType();
                return gson.fromJson(json, type);
            } catch (Exception e) {
                return new HashMap<>();
            }
        }
        return new HashMap<>();
    }
}
