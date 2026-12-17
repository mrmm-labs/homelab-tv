package dev.homelabtv;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/** Prometheus and Alertmanager JSON into plain objects. */
public final class Parse {
    private Parse() {}

    public static final class Sample {
        public final Map<String, String> labels;
        public final double value;

        Sample(Map<String, String> labels, double value) {
            this.labels = labels;
            this.value = value;
        }
    }

    public static List<Sample> samples(String json) throws JSONException {
        JSONObject root = new JSONObject(json);
        if (!"success".equals(root.optString("status"))) throw new JSONException("Prometheus: " + root.optString("error", "query failed"));
        JSONArray result = root.getJSONObject("data").getJSONArray("result");
        List<Sample> out = new ArrayList<>();
        for (int i = 0; i < result.length(); i++) {
            JSONObject r = result.getJSONObject(i);
            Map<String, String> labels = new HashMap<>();
            JSONObject m = r.optJSONObject("metric");
            for (Iterator<String> it = m == null ? new ArrayList<String>().iterator() : m.keys(); it.hasNext(); ) {
                String k = it.next();
                labels.put(k, m.optString(k));
            }
            double v;
            try {
                v = Double.parseDouble(r.getJSONArray("value").getString(1));
            } catch (NumberFormatException e) {
                continue;
            }
            if (!Double.isNaN(v)) out.add(new Sample(labels, v));
        }
        return out;
    }

    public static List<Alert> alerts(String json, String namespaceLabel) throws JSONException {
        JSONArray arr = new JSONArray(json);
        List<Alert> out = new ArrayList<>();
        for (int i = 0; i < arr.length(); i++) {
            JSONObject a = arr.getJSONObject(i);
            JSONObject l = a.optJSONObject("labels"), n = a.optJSONObject("annotations");
            if (l == null) l = new JSONObject();
            if (n == null) n = new JSONObject();
            String summary = n.optString("summary", n.optString("description", n.optString("message", "")));
            out.add(new Alert(l.optString("alertname", "alert"), l.optString("severity", ""), l.optString(namespaceLabel, ""),
                    a.optString("fingerprint", l.optString("alertname") + l.optString(namespaceLabel)), summary, time(a.optString("startsAt"))));
        }
        return out;
    }

    static long time(String iso) {
        try {
            return Instant.parse(iso).toEpochMilli();
        } catch (RuntimeException e) {
            return System.currentTimeMillis();
        }
    }
}
