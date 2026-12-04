package com.questionpro.cxlib.model;

import org.json.JSONObject;

import java.io.Serializable;

public class InterceptEvent implements Serializable {
    public String name;

    public static InterceptEvent fromJSON(JSONObject o) {
        InterceptEvent event = new InterceptEvent();
        event.name = o.optString("name", "");
        return event;
    }
}
