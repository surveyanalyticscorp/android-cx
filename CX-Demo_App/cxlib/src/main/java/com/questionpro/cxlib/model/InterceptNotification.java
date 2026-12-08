package com.questionpro.cxlib.model;

import org.json.JSONObject;

import java.io.Serializable;

public class InterceptNotification implements Serializable {
    private static final long serialVersionUID = 1L;

    public String title;
    public String message;

    public static InterceptNotification fromJSON(JSONObject json) {
        InterceptNotification notification = new InterceptNotification();
        notification.title = json.optString("title", "");
        notification.message = json.optString("message", "");
        return notification;
    }
}
