package dev.homelabtv;

import static org.junit.Assert.*;

import java.util.List;
import org.json.JSONException;
import org.junit.Test;

public class ParseTest {
    @Test public void promVector() throws Exception {
        List<Parse.Sample> s = Parse.samples("{\"status\":\"success\",\"data\":{\"resultType\":\"vector\",\"result\":["
                + "{\"metric\":{\"namespace\":\"a\"},\"value\":[1.0,\"2.5\"]},{\"metric\":{},\"value\":[1.0,\"NaN\"]},{\"metric\":{},\"value\":[1.0,\"7\"]}]}}");
        assertEquals(2, s.size());
        assertEquals("a", s.get(0).labels.get("namespace"));
        assertEquals(2.5, s.get(0).value, 0);
        assertEquals(7, s.get(1).value, 0);
    }

    @Test(expected = JSONException.class) public void promErrorStatus() throws Exception {
        Parse.samples("{\"status\":\"error\",\"error\":\"bad query\"}");
    }

    @Test public void alertmanagerAlerts() throws Exception {
        List<Alert> a = Parse.alerts("[{\"fingerprint\":\"f1\",\"startsAt\":\"2026-12-04T06:27:40.539Z\","
                + "\"labels\":{\"alertname\":\"Down\",\"severity\":\"critical\",\"namespace\":\"media\"},\"annotations\":{\"summary\":\"it is down\"}},"
                + "{\"labels\":{\"alertname\":\"Bare\"}}]", "namespace");
        assertEquals(2, a.size());
        assertEquals("Down", a.get(0).name);
        assertEquals("critical", a.get(0).severity);
        assertEquals("media", a.get(0).namespace);
        assertEquals("f1", a.get(0).fingerprint);
        assertEquals("it is down", a.get(0).summary);
        assertEquals(1796365660539L, a.get(0).startsAt);
        assertEquals("", a.get(1).severity);
        assertEquals("", a.get(1).namespace);
    }

    @Test public void customNamespaceLabel() throws Exception {
        List<Alert> a = Parse.alerts("[{\"fingerprint\":\"f\",\"labels\":{\"alertname\":\"X\",\"kubernetes_namespace\":\"ns\"}}]", "kubernetes_namespace");
        assertEquals("ns", a.get(0).namespace);
    }
}
