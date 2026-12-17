package dev.homelabtv;

import static org.junit.Assert.*;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.Test;

public class ClassifierTest {
    private final Config c = new Config();

    static Alert alert(String name, String sev, String ns) {
        return new Alert(name, sev, ns, name + ns, "", 0);
    }

    @Test public void healthySyncedIsGreen() {
        assertEquals(Level.GREEN, Classifier.appLevel("Healthy", "Synced", Collections.emptyList(), c));
    }

    @Test public void degradedAndMissingAreRed() {
        assertEquals(Level.RED, Classifier.appLevel("Degraded", "Synced", Collections.emptyList(), c));
        assertEquals(Level.RED, Classifier.appLevel("missing", "Synced", Collections.emptyList(), c));
    }

    @Test public void progressingAndOutOfSyncAreAmber() {
        assertEquals(Level.AMBER, Classifier.appLevel("Progressing", "Synced", Collections.emptyList(), c));
        assertEquals(Level.AMBER, Classifier.appLevel("Healthy", "OutOfSync", Collections.emptyList(), c));
    }

    @Test public void criticalAlertIsRedEvenWhenHealthy() {
        assertEquals(Level.RED, Classifier.appLevel("Healthy", "Synced", Arrays.asList(alert("a", "critical", "n")), c));
    }

    @Test public void warningAlertIsAmber() {
        assertEquals(Level.AMBER, Classifier.appLevel("Healthy", "Synced", Arrays.asList(alert("a", "warning", "n")), c));
    }

    @Test public void infoAndNoneAreIgnored() {
        List<Alert> noise = Arrays.asList(alert("Watchdog", "none", "n"), alert("Inhibitor", "info", "n"), alert("X", "INFO", "n"));
        assertEquals(Level.GREEN, Classifier.appLevel("Healthy", "Synced", noise, c));
        assertTrue(Classifier.relevant(noise, c).isEmpty());
    }

    @Test public void worstSignalWins() {
        List<Alert> mixed = Arrays.asList(alert("a", "warning", "n"), alert("b", "critical", "n"));
        assertEquals(Level.RED, Classifier.appLevel("Progressing", "Synced", mixed, c));
    }

    @Test public void unknownSeverityCountsAsAmber() {
        assertEquals(Level.AMBER, Classifier.alertLevel(alert("a", "page", "n"), c));
        assertEquals(Level.AMBER, Classifier.alertLevel(alert("a", "", "n"), c));
    }

    @Test public void thresholdsAreConfigurable() throws Exception {
        Config custom = Config.parse("{\"rules\":{\"redSeverities\":[\"critical\",\"warning\"],\"ignoreSeverities\":[\"info\",\"none\",\"low\"],"
                + "\"redHealth\":[\"Degraded\"],\"amberHealth\":[\"Progressing\",\"Suspended\"],\"amberSync\":[]}}");
        assertEquals(Level.RED, Classifier.appLevel("Healthy", "Synced", Arrays.asList(alert("a", "warning", "n")), custom));
        assertEquals(Level.GREEN, Classifier.appLevel("Healthy", "Synced", Arrays.asList(alert("a", "low", "n")), custom));
        assertEquals(Level.GREEN, Classifier.appLevel("Healthy", "OutOfSync", Collections.emptyList(), custom));
        assertEquals(Level.AMBER, Classifier.appLevel("Suspended", "Synced", Collections.emptyList(), custom));
        assertEquals(Level.GREEN, Classifier.appLevel("Missing", "Synced", Collections.emptyList(), custom));
    }

    @Test public void relevantSortsWorstFirstAndCounts() {
        List<Alert> all = new ArrayList<>(Arrays.asList(alert("w", "warning", "n"), alert("i", "info", "n"), alert("c", "critical", "n")));
        List<Alert> rel = Classifier.relevant(all, c);
        assertEquals(2, rel.size());
        assertEquals("c", rel.get(0).name);
        assertEquals(1, Classifier.count(all, c, Level.RED));
        assertEquals(1, Classifier.count(all, c, Level.AMBER));
    }

    @Test public void snapshotCountsAndPill() {
        List<App> apps = new ArrayList<>(Arrays.asList(new App("a", "a", "p", "Healthy", "Synced"), new App("b", "b", "p", "Healthy", "Synced")));
        Snapshot ok = Snapshot.build(apps, new ArrayList<>(), c);
        assertEquals("2/2 apps healthy", ok.pill());
        assertEquals(Level.GREEN, ok.overall);
        List<App> apps2 = new ArrayList<>(Arrays.asList(new App("a", "a", "p", "Healthy", "Synced"), new App("b", "b", "p", "Degraded", "Synced")));
        Snapshot down = Snapshot.build(apps2, new ArrayList<>(), c);
        assertEquals("1 app down", down.pill());
        Snapshot crit = Snapshot.build(new ArrayList<>(Arrays.asList(new App("a", "a", "p", "Healthy", "Synced"))),
                new ArrayList<>(Arrays.asList(alert("x", "critical", "a"), alert("y", "critical", "zzz"))), c);
        assertEquals("2 critical", crit.pill());
        assertEquals(Level.RED, crit.overall);
        assertEquals(1, crit.apps.get(0).alerts.size());
    }
}
