package dev.homelabtv;

import static org.junit.Assert.*;

import java.util.Arrays;
import org.junit.Test;

public class PolicyTest {
    private static final long MIN = 60_000L;

    private Config cfg() throws Exception {
        return Config.parse("{\"screensaver\":{\"everyMinutes\":5,\"dashboardSeconds\":60}}");
    }

    @Test public void nothingWhenNoScreensaverOrDisabled() throws Exception {
        assertEquals(SaverPolicy.Action.NONE, SaverPolicy.decide(false, false, true, 0, 99 * MIN, cfg()));
        Config off = Config.parse("{\"screensaver\":{\"enabled\":false}}");
        assertEquals(SaverPolicy.Action.NONE, SaverPolicy.decide(true, false, true, 0, 99 * MIN, off));
        assertEquals(SaverPolicy.Action.HIDE, SaverPolicy.decide(true, true, false, 0, 0, off));
    }

    @Test public void coverGoesAwayWhenTheScreensaverEnds() throws Exception {
        assertEquals(SaverPolicy.Action.HIDE, SaverPolicy.decide(false, true, true, 0, 0, cfg()));
    }

    @Test public void dashboardTakesItsTurnEveryNMinutes() throws Exception {
        assertEquals(SaverPolicy.Action.NONE, SaverPolicy.decide(true, false, false, 0, 4 * MIN, cfg()));
        assertEquals(SaverPolicy.Action.SHOW, SaverPolicy.decide(true, false, false, 0, 5 * MIN, cfg()));
    }

    @Test public void redShowsAtOnceAndStays() throws Exception {
        assertEquals(SaverPolicy.Action.SHOW, SaverPolicy.decide(true, false, true, 0, 1_000, cfg()));
        assertEquals(SaverPolicy.Action.NONE, SaverPolicy.decide(true, true, true, 100 * MIN, 0, cfg()));
    }

    @Test public void coverStepsBackAfterItsTimeWhenNotRed() throws Exception {
        assertEquals(SaverPolicy.Action.NONE, SaverPolicy.decide(true, true, false, 59_000, 0, cfg()));
        assertEquals(SaverPolicy.Action.HIDE, SaverPolicy.decide(true, true, false, 60_000, 0, cfg()));
    }

    @Test public void newAlertsAreOnlyThoseNotSeen() {
        Alert a = ClassifierTest.alert("a", "critical", "n"), b = ClassifierTest.alert("b", "critical", "n");
        assertEquals(1, NewAlerts.fresh(NewAlerts.fingerprints(Arrays.asList(a)), Arrays.asList(a, b)).size());
        assertEquals("b", NewAlerts.fresh(NewAlerts.fingerprints(Arrays.asList(a)), Arrays.asList(a, b)).get(0).name);
        assertTrue(NewAlerts.fresh(NewAlerts.fingerprints(Arrays.asList(a, b)), Arrays.asList(a, b)).isEmpty());
        // resolved, then firing again: the seen set is rebuilt from what is firing, so it is new again
        assertEquals(1, NewAlerts.fresh(NewAlerts.fingerprints(Arrays.asList(b)), Arrays.asList(a, b)).size());
    }
}
