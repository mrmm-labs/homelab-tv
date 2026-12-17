package dev.homelabtv;

/**
 * When the dashboard covers a running screensaver and when it steps back. Pure, so it is unit-tested.
 * The dashboard takes a turn every ssEveryMinutes for ssDashboardSeconds, and stays up while something is red.
 */
public final class SaverPolicy {
    public enum Action { NONE, SHOW, HIDE }

    private SaverPolicy() {}

    /**
     * @param dreaming     a screensaver is on screen now
     * @param covered      the dashboard is covering it
     * @param red          something is red and the config says to stay on the dashboard for that
     * @param coveredMs    how long the cover has been up
     * @param sinceCoverMs how long since the cover was last up (or since the screensaver started)
     */
    public static Action decide(boolean dreaming, boolean covered, boolean red, long coveredMs, long sinceCoverMs, Config c) {
        if (!dreaming || !c.ssEnabled) return covered ? Action.HIDE : Action.NONE;
        if (covered) return !red && coveredMs >= c.ssDashboardSeconds * 1000L ? Action.HIDE : Action.NONE;
        return red || sinceCoverMs >= c.ssEveryMinutes * 60_000L ? Action.SHOW : Action.NONE;
    }
}
