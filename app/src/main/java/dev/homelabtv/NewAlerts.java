package dev.homelabtv;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class NewAlerts {
    private NewAlerts() {}

    /** Alerts whose fingerprint was not already seen. An alert that resolves and fires again is new again. */
    public static List<Alert> fresh(Set<String> seen, List<Alert> firing) {
        List<Alert> out = new ArrayList<>();
        for (Alert a : firing) if (!seen.contains(a.fingerprint)) out.add(a);
        return out;
    }

    public static Set<String> fingerprints(List<Alert> alerts) {
        Set<String> s = new HashSet<>();
        for (Alert a : alerts) s.add(a.fingerprint);
        return s;
    }
}
