package dev.homelabtv;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/** Everything the user can configure. Plain JVM code: parsing is unit-tested without a device. */
public final class Config {
    public static final String FILE = "config.json";

    public String promUrl = "";
    public String amUrl = "";
    public String authType = "none"; // none | basic | bearer
    public String authUser = "";
    public String authPassword = "";
    public String authToken = "";
    public int pollSeconds = 60;
    public boolean demo = false;

    public String qApps = "argocd_app_info";
    public String qAppsFallback = "sum by (namespace) (kube_deployment_spec_replicas) - sum by (namespace) (kube_deployment_status_replicas_available)";
    public String qNodesTotal = "count(node_uname_info)";
    public String qNodesUp = "count(node_uname_info and on(instance) (up == 1))";
    public String qTargetsDown = "count(up == 0)";
    public String qPodsReady = "sum by (namespace) (kube_pod_status_ready{condition=\"true\"})";
    public String qPodsTotal = "count by (namespace) (kube_pod_status_ready{condition=\"true\"})";
    public String qRestarts = "sum by (namespace) (increase(kube_pod_container_status_restarts_total[24h]))";
    public String qCpu = "sum by (namespace) (rate(container_cpu_usage_seconds_total{container!=\"\"}[5m]))";
    public String qMemory = "sum by (namespace) (container_memory_working_set_bytes{container!=\"\"})";
    public String alertsPath = "/api/v2/alerts?active=true&silenced=false&inhibited=false";
    public String alertNamespaceLabel = "namespace";

    public Set<String> redSeverities = set("critical");
    public Set<String> ignoreSeverities = set("info", "none");
    public Set<String> redHealth = set("degraded", "missing");
    public Set<String> amberHealth = set("progressing");
    public Set<String> amberSync = set("outofsync");

    public String groupBy = "auto"; // auto | project | namespace | none
    public List<String> hide = new ArrayList<>();
    /** Pairs {regex on app name or namespace, group name}, first match wins. */
    public List<String[]> groupRules = new ArrayList<>();

    public boolean ssEnabled = true;
    public int ssEveryMinutes = 5;
    public int ssDashboardSeconds = 60;
    public boolean ssWhileRed = true;

    public boolean overlayEnabled = true;
    public int overlaySeconds = 10;

    public static Config parse(String json) throws JSONException {
        Config c = new Config();
        c.apply(new JSONObject(json));
        return c;
    }

    /** Overlay the keys present in o onto this config; absent keys keep their value. Bad values are clamped or ignored. */
    public void apply(JSONObject o) {
        JSONObject p = o.optJSONObject("prometheus");
        if (p != null) promUrl = url(p.optString("url", promUrl));
        JSONObject am = o.optJSONObject("alertmanager");
        if (am != null) amUrl = url(am.optString("url", amUrl));
        JSONObject a = o.optJSONObject("auth");
        if (a != null) {
            String t = a.optString("type", authType).toLowerCase(Locale.ROOT);
            authType = t.equals("basic") || t.equals("bearer") ? t : "none";
            authUser = a.optString("user", authUser);
            authPassword = a.optString("password", authPassword);
            authToken = a.optString("token", authToken);
        }
        pollSeconds = clamp(o.optInt("pollSeconds", pollSeconds), 15, 3600);
        demo = o.optBoolean("demo", demo);
        JSONObject q = o.optJSONObject("queries");
        if (q != null) {
            qApps = q.optString("apps", qApps);
            qAppsFallback = q.optString("appsFallback", qAppsFallback);
            qNodesTotal = q.optString("nodesTotal", qNodesTotal);
            qNodesUp = q.optString("nodesUp", qNodesUp);
            qTargetsDown = q.optString("targetsDown", qTargetsDown);
            qPodsReady = q.optString("podsReady", qPodsReady);
            qPodsTotal = q.optString("podsTotal", qPodsTotal);
            qRestarts = q.optString("restarts24h", qRestarts);
            qCpu = q.optString("cpu", qCpu);
            qMemory = q.optString("memory", qMemory);
        }
        JSONObject al = o.optJSONObject("alerts");
        if (al != null) {
            String path = al.optString("path", alertsPath);
            alertsPath = path.startsWith("/") ? path : alertsPath;
            alertNamespaceLabel = al.optString("namespaceLabel", alertNamespaceLabel);
        }
        JSONObject r = o.optJSONObject("rules");
        if (r != null) {
            redSeverities = lower(r.optJSONArray("redSeverities"), redSeverities);
            ignoreSeverities = lower(r.optJSONArray("ignoreSeverities"), ignoreSeverities);
            redHealth = lower(r.optJSONArray("redHealth"), redHealth);
            amberHealth = lower(r.optJSONArray("amberHealth"), amberHealth);
            amberSync = lower(r.optJSONArray("amberSync"), amberSync);
        }
        JSONObject g = o.optJSONObject("groups");
        if (g != null) {
            String by = g.optString("by", groupBy).toLowerCase(Locale.ROOT);
            groupBy = Arrays.asList("auto", "project", "namespace", "none").contains(by) ? by : "auto";
            if (g.has("hide")) hide = regexes(g.optJSONArray("hide"));
            if (g.has("rules")) {
                groupRules = new ArrayList<>();
                JSONArray rules = g.optJSONArray("rules");
                for (int i = 0; rules != null && i < rules.length(); i++) {
                    JSONObject e = rules.optJSONObject(i);
                    if (e == null) continue;
                    String m = e.optString("match", ""), name = e.optString("group", "");
                    if (valid(m) && !name.isEmpty()) groupRules.add(new String[] {m, name});
                }
            }
        }
        JSONObject s = o.optJSONObject("screensaver");
        if (s != null) {
            ssEnabled = s.optBoolean("enabled", ssEnabled);
            ssEveryMinutes = clamp(s.optInt("everyMinutes", ssEveryMinutes), 1, 240);
            ssDashboardSeconds = clamp(s.optInt("dashboardSeconds", ssDashboardSeconds), 10, 3600);
            ssWhileRed = s.optBoolean("whileRed", ssWhileRed);
        }
        JSONObject ov = o.optJSONObject("overlay");
        if (ov != null) {
            overlayEnabled = ov.optBoolean("enabled", overlayEnabled);
            overlaySeconds = clamp(ov.optInt("seconds", overlaySeconds), 3, 60);
        }
    }

    /** Settings the screens and the phone page edit, as JSON. Secrets are blanked when redact is set. */
    public JSONObject toJson(boolean redact) {
        try {
            JSONObject o = new JSONObject();
            o.put("prometheus", new JSONObject().put("url", promUrl));
            o.put("alertmanager", new JSONObject().put("url", amUrl));
            o.put("auth", new JSONObject().put("type", authType).put("user", authUser)
                    .put("password", redact ? "" : authPassword).put("token", redact ? "" : authToken));
            o.put("pollSeconds", pollSeconds);
            o.put("demo", demo);
            o.put("queries", new JSONObject().put("apps", qApps).put("appsFallback", qAppsFallback)
                    .put("nodesTotal", qNodesTotal).put("nodesUp", qNodesUp).put("targetsDown", qTargetsDown)
                    .put("podsReady", qPodsReady).put("podsTotal", qPodsTotal).put("restarts24h", qRestarts)
                    .put("cpu", qCpu).put("memory", qMemory));
            o.put("alerts", new JSONObject().put("path", alertsPath).put("namespaceLabel", alertNamespaceLabel));
            o.put("rules", new JSONObject().put("redSeverities", new JSONArray(redSeverities))
                    .put("ignoreSeverities", new JSONArray(ignoreSeverities)).put("redHealth", new JSONArray(redHealth))
                    .put("amberHealth", new JSONArray(amberHealth)).put("amberSync", new JSONArray(amberSync)));
            JSONArray rules = new JSONArray();
            for (String[] gr : groupRules) rules.put(new JSONObject().put("match", gr[0]).put("group", gr[1]));
            o.put("groups", new JSONObject().put("by", groupBy).put("hide", new JSONArray(hide)).put("rules", rules));
            o.put("screensaver", new JSONObject().put("enabled", ssEnabled)
                    .put("everyMinutes", ssEveryMinutes).put("dashboardSeconds", ssDashboardSeconds).put("whileRed", ssWhileRed));
            o.put("overlay", new JSONObject().put("enabled", overlayEnabled).put("seconds", overlaySeconds));
            return o;
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    public boolean hidden(String name, String namespace) {
        for (String re : hide) {
            Pattern p = Pattern.compile(re);
            if (p.matcher(name).find() || p.matcher(namespace).find()) return true;
        }
        return false;
    }

    /** Merge secrets from the saved config: the phone page and the screens never echo them, so blank means unchanged. */
    public static void keepBlankSecrets(JSONObject incoming, Config old) {
        JSONObject a = incoming.optJSONObject("auth");
        if (a == null) return;
        try {
            if (a.optString("password", "").isEmpty()) a.put("password", old.authPassword);
            if (a.optString("token", "").isEmpty()) a.put("token", old.authToken);
        } catch (JSONException ignored) {
        }
    }

    private static String url(String u) {
        u = u.trim();
        while (u.endsWith("/")) u = u.substring(0, u.length() - 1);
        return u.isEmpty() || u.startsWith("http://") || u.startsWith("https://") ? u : "";
    }

    private static int clamp(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    private static boolean valid(String re) {
        try {
            Pattern.compile(re);
            return !re.isEmpty();
        } catch (RuntimeException e) {
            return false;
        }
    }

    private static List<String> regexes(JSONArray a) {
        List<String> out = new ArrayList<>();
        for (int i = 0; a != null && i < a.length(); i++) if (valid(a.optString(i, ""))) out.add(a.optString(i));
        return out;
    }

    private static Set<String> lower(JSONArray a, Set<String> keep) {
        if (a == null) return keep;
        Set<String> s = new LinkedHashSet<>();
        for (int i = 0; i < a.length(); i++) s.add(a.optString(i, "").toLowerCase(Locale.ROOT));
        return s;
    }

    private static Set<String> set(String... v) {
        return new LinkedHashSet<>(Arrays.asList(v));
    }

    /** Deep-merge b into a (objects merge, everything else replaces). Used by the phone page's advanced box. */
    public static void deepMerge(JSONObject a, JSONObject b) throws JSONException {
        for (Iterator<String> it = b.keys(); it.hasNext(); ) {
            String k = it.next();
            Object v = b.get(k);
            if (v instanceof JSONObject && a.optJSONObject(k) != null) deepMerge(a.getJSONObject(k), (JSONObject) v);
            else a.put(k, v);
        }
    }
}
