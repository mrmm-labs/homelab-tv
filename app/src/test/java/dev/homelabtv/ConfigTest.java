package dev.homelabtv;

import static org.junit.Assert.*;

import org.json.JSONObject;
import org.junit.Test;

public class ConfigTest {
    @Test public void defaultsWhenEmpty() throws Exception {
        Config c = Config.parse("{}");
        assertEquals(60, c.pollSeconds);
        assertEquals("argocd_app_info", c.qApps);
        assertTrue(c.redSeverities.contains("critical"));
        assertTrue(c.ignoreSeverities.contains("info"));
        assertFalse(c.demo);
    }

    @Test public void overridesAndNormalises() throws Exception {
        Config c = Config.parse("{\"prometheus\":{\"url\":\" https://prom.example.lan/ \"},\"alertmanager\":{\"url\":\"http://am.example.lan:9093//\"},"
                + "\"auth\":{\"type\":\"Bearer\",\"token\":\"t\"},\"pollSeconds\":120,"
                + "\"rules\":{\"redSeverities\":[\"Critical\",\"Major\"],\"redHealth\":[\"Degraded\"]}}");
        assertEquals("https://prom.example.lan", c.promUrl);
        assertEquals("http://am.example.lan:9093", c.amUrl);
        assertEquals("bearer", c.authType);
        assertEquals(120, c.pollSeconds);
        assertTrue(c.redSeverities.contains("major"));
        assertFalse(c.redHealth.contains("missing"));
    }

    @Test public void badValuesAreClampedOrIgnored() throws Exception {
        Config c = Config.parse("{\"prometheus\":{\"url\":\"ftp://x\"},\"auth\":{\"type\":\"digest\"},\"pollSeconds\":1,"
                + "\"screensaver\":{\"everyMinutes\":99999,\"dashboardSeconds\":1},"
                + "\"overlay\":{\"seconds\":0},\"groups\":{\"by\":\"nonsense\",\"hide\":[\"(\",\"^ok\"],\"rules\":[{\"match\":\"[\",\"group\":\"x\"},{\"match\":\"^a\",\"group\":\"A\"}]}}");
        assertEquals("", c.promUrl);
        assertEquals("none", c.authType);
        assertEquals(15, c.pollSeconds);
        assertEquals(240, c.ssEveryMinutes);
        assertEquals(10, c.ssDashboardSeconds);
        assertEquals(3, c.overlaySeconds);
        assertEquals("auto", c.groupBy);
        assertEquals(1, c.hide.size());
        assertEquals(1, c.groupRules.size());
    }

    @Test(expected = org.json.JSONException.class) public void invalidJsonThrows() throws Exception {
        Config.parse("{not json");
    }

    @Test public void roundTripKeepsSettingsAndRedacts() throws Exception {
        Config c = Config.parse("{\"prometheus\":{\"url\":\"https://p.example.lan\"},\"auth\":{\"type\":\"basic\",\"user\":\"u\",\"password\":\"secret\"},\"demo\":true}");
        Config d = Config.parse(c.toJson(false).toString());
        assertEquals("secret", d.authPassword);
        assertTrue(d.demo);
        assertEquals("", Config.parse(c.toJson(true).toString()).authPassword);
    }

    @Test public void blankSecretsKeepTheSavedOnes() throws Exception {
        Config old = Config.parse("{\"auth\":{\"type\":\"basic\",\"password\":\"keep\",\"token\":\"tok\"}}");
        JSONObject in = new JSONObject("{\"auth\":{\"type\":\"basic\",\"password\":\"\",\"token\":\"new\"}}");
        Config.keepBlankSecrets(in, old);
        old.apply(in);
        assertEquals("keep", old.authPassword);
        assertEquals("new", old.authToken);
    }

    @Test public void deepMergeKeepsSiblings() throws Exception {
        JSONObject a = new JSONObject("{\"rules\":{\"redHealth\":[\"x\"],\"amberSync\":[\"y\"]},\"pollSeconds\":60}");
        Config.deepMerge(a, new JSONObject("{\"rules\":{\"redHealth\":[\"z\"]}}"));
        assertEquals("z", a.getJSONObject("rules").getJSONArray("redHealth").getString(0));
        assertEquals("y", a.getJSONObject("rules").getJSONArray("amberSync").getString(0));
    }

    @Test public void hideMatchesNameOrNamespace() throws Exception {
        Config c = Config.parse("{\"groups\":{\"hide\":[\"^test-\",\"^kube-system$\"]}}");
        assertTrue(c.hidden("test-app", "x"));
        assertTrue(c.hidden("dns", "kube-system"));
        assertFalse(c.hidden("media", "media"));
    }
}
