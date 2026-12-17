package dev.homelabtv;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/** Assigns apps to groups and orders them: worst group first, worst app first. */
public final class Grouper {
    private Grouper() {}

    public static Map<String, List<App>> group(List<App> apps, Config c) {
        Set<String> projects = new HashSet<>();
        for (App a : apps) projects.add(a.project);
        String by = c.groupBy;
        if (by.equals("auto")) by = projects.size() >= 3 ? "project" : "namespace";
        Map<String, Integer> prefixCount = new HashMap<>();
        for (App a : apps) prefixCount.merge(prefix(a), 1, Integer::sum);
        for (App a : apps) {
            a.group = ruled(a, c);
            if (a.group.isEmpty()) {
                if (by.equals("project")) a.group = a.project.isEmpty() ? "other" : a.project;
                else if (by.equals("namespace")) a.group = prefixCount.get(prefix(a)) > 1 ? prefix(a) : "other";
                else a.group = "apps";
            }
        }
        List<App> sorted = new ArrayList<>(apps);
        sorted.sort((x, y) -> y.level != x.level ? y.level.compareTo(x.level) : x.name.compareToIgnoreCase(y.name));
        Map<String, List<App>> byGroup = new LinkedHashMap<>();
        for (App a : sorted) byGroup.computeIfAbsent(a.group, k -> new ArrayList<>()).add(a);
        List<String> names = new ArrayList<>(byGroup.keySet());
        names.sort((x, y) -> {
            Level lx = byGroup.get(x).get(0).level, ly = byGroup.get(y).get(0).level;
            if (lx != ly) return ly.compareTo(lx);
            if (x.equals("other") != y.equals("other")) return x.equals("other") ? 1 : -1;
            return x.compareToIgnoreCase(y);
        });
        Map<String, List<App>> out = new LinkedHashMap<>();
        for (String n : names) out.put(n, byGroup.get(n));
        return out;
    }

    private static String ruled(App a, Config c) {
        for (String[] r : c.groupRules) {
            Pattern p = Pattern.compile(r[0]);
            if (p.matcher(a.name).find() || p.matcher(a.namespace).find()) return r[1];
        }
        return "";
    }

    private static String prefix(App a) {
        String ns = a.namespace.isEmpty() ? a.name : a.namespace;
        int i = ns.indexOf('-');
        return i > 0 ? ns.substring(0, i) : ns;
    }
}
