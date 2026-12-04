package com.questionpro.cxlib;

import org.junit.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.Assert.*;

public class CXPushTest {
    @Test
    public void fromData_returnsNull_whenDataIsNull() {
        assertNull(CXPush.fromData(null));
    }

    @Test
    public void fromData_readsSurveyFields() {
        Map<String, String> data = new HashMap<>();
        data.put("event_name", "employee_index");
        data.put("title", "Survey");
        data.put("body", "Tell us more");
        Map<String, String> original = new HashMap<>(data);

        CXPush push = CXPush.fromData(data);

        assertEquals("event_name", CXPush.EXTRA_EVENT_NAME);
        assertEquals("employee_index", push.getEventName());
        assertEquals("Survey", push.getTitle());
        assertEquals("Tell us more", push.getBody());
        assertEquals(original, data);
    }

    @Test
    public void fromData_leavesOptionalFieldsNull() {
        Map<String, String> data = new HashMap<>();
        data.put("event_name", "employee_index");

        CXPush push = CXPush.fromData(data);

        assertEquals("employee_index", push.getEventName());
        assertNull(push.getTitle());
        assertNull(push.getBody());
    }

    @Test
    public void fromData_returnsNull_whenEventNameMissing() {
        Map<String, String> data = new HashMap<>();
        data.put("title", "Survey");

        assertNull(CXPush.fromData(data));
    }

    @Test
    public void fromData_returnsNull_whenEventNameBlank() {
        Map<String, String> empty = new HashMap<>();
        empty.put("event_name", "");
        Map<String, String> whitespace = new HashMap<>();
        whitespace.put("event_name", " \t\n ");

        assertNull(CXPush.fromData(empty));
        assertNull(CXPush.fromData(whitespace));
    }

    @Test
    public void fromData_trimsEventName() {
        Map<String, String> data = new HashMap<>();
        data.put("event_name", "  employee_index  ");

        assertEquals("employee_index", CXPush.fromData(data).getEventName());
    }

    @Test
    public void fromData_returnsNullForBlankTitleAndBody() {
        Map<String, String> data = new HashMap<>();
        data.put("event_name", "employee_index");
        data.put("title", "   ");
        data.put("body", "");

        CXPush push = CXPush.fromData(data);

        assertNull(push.getTitle());
        assertNull(push.getBody());
    }

    @Test
    public void fromData_preservesNonBlankTitleAndBody() {
        Map<String, String> data = new HashMap<>();
        data.put("event_name", "employee_index");
        data.put("title", "  Survey title  ");
        data.put("body", "  Survey body  ");

        CXPush push = CXPush.fromData(data);

        assertEquals("  Survey title  ", push.getTitle());
        assertEquals("  Survey body  ", push.getBody());
    }
}
