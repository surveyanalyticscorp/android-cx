package com.questionpro.cxlib.model;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.Serializable;
import java.util.ArrayList;

public class Intercept implements Serializable {
    private static final long serialVersionUID = 1L;
    public int id;
    public String type;
    public String condition;
    public int surveyId;
    public int ruleGroupId;

    public InterceptSettings interceptSettings = new InterceptSettings();
    public ArrayList<InterceptRule> interceptRule = new ArrayList<>();
    public ArrayList<InterceptEvent> events = new ArrayList<>();

    public ArrayList<DataMapping> dataMappings = new ArrayList<>();

    public InterceptMetadata interceptMetadata = new InterceptMetadata();
    public WidgetSettings widgetSettings;

    public static Intercept fromJSON(JSONObject interceptJson) throws Exception{
        Intercept intercept=new Intercept();
        intercept.id = interceptJson.optInt("id", 0);
        intercept.surveyId = interceptJson.optInt("surveyId", 0);
        intercept.ruleGroupId = interceptJson.optInt("ruleGroupId", 0);
        intercept.type = interceptJson.optString("type", "");
        intercept.condition = interceptJson.optString("condition", "OR");
        if(interceptJson.has("settings") && !interceptJson.isNull("settings")){
            intercept.interceptSettings = InterceptSettings.fromJSON(interceptJson.getJSONObject("settings"));
        }
        JSONArray interceptRule = interceptJson.optJSONArray("rules");
        if (interceptRule == null) interceptRule = new JSONArray();
        for(int i = 0; i < interceptRule.length(); i++) {
            intercept.interceptRule.add(InterceptRule.fromJSON(interceptRule.getJSONObject(i)));
        }

        JSONArray events = interceptJson.optJSONArray("events");
        if (events != null) {
            for (int i = 0; i < events.length(); i++) {
                intercept.events.add(InterceptEvent.fromJSON(events.getJSONObject(i)));
            }
        }

        if(interceptJson.has("dataMappings") && !interceptJson.isNull("dataMappings")){
            intercept.dataMappings = DataMapping.fromJSON(interceptJson.getJSONArray("dataMappings"));
        }

        if(interceptJson.has("metaData")){
            intercept.interceptMetadata = InterceptMetadata.fromJSON(interceptJson.getJSONObject("metaData"));
        }

        if(interceptJson.has("widgetSettings") && !interceptJson.isNull("widgetSettings")){
            intercept.widgetSettings = WidgetSettings.fromJSON(interceptJson.getJSONObject("widgetSettings"));
        }

        return intercept;
    }
}
