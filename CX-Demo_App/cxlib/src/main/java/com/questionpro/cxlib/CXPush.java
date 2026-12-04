package com.questionpro.cxlib;

import java.util.Map;

public final class CXPush {
    public static final String EXTRA_EVENT_NAME = "event_name";

    private final String eventName;
    private final String title;
    private final String body;

    private CXPush(String eventName, String title, String body) {
        this.eventName = eventName;
        this.title = title;
        this.body = body;
    }

    public String getEventName() {
        return eventName;
    }

    public String getTitle() {
        return title;
    }

    public String getBody() {
        return body;
    }

    static CXPush fromData(Map<String, String> data) {
        if (data == null) {
            return null;
        }
        String eventName = data.get(EXTRA_EVENT_NAME);
        if (eventName == null || eventName.trim().isEmpty()) {
            return null;
        }
        return new CXPush(eventName.trim(), nonBlank(data.get("title")), nonBlank(data.get("body")));
    }

    private static String nonBlank(String value) {
        return value == null || value.trim().isEmpty() ? null : value;
    }
}
