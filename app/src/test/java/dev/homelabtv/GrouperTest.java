package dev.homelabtv;

import static org.junit.Assert.*;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.junit.Test;

public class GrouperTest {
    private static App app(String name, String ns, String project, Level level) {
        App a = new App(name, ns, project, "Healthy", "Synced");
        a.level = level;
        return a;
    }

    @Test public void projectGroupsWhenThereAreSeveral() throws Exception {
        List<App> apps = new ArrayList<>(Arrays.asList(app("a", "a", "p1", Level.GREEN), app("b", "b", "p2", Level.GREEN), app("c", "c", "p3", Level.GREEN)));
        assertEquals(3, Grouper.group(apps, new Config()).size());
    }

    @Test public void namespacePrefixWhenOneProject() throws Exception {
        List<App> apps = new ArrayList<>(Arrays.asList(app("a1", "media-a", "default", Level.GREEN), app("a2", "media-b", "default", Level.GREEN), app("z", "lonely", "default", Level.GREEN)));
        Map<String, List<App>> g = Grouper.group(apps, new Config());
        assertEquals(2, g.size());
        assertEquals(2, g.get("media").size());
        assertEquals(1, g.get("other").size());
    }

    @Test public void worstGroupAndWorstAppFirst() throws Exception {
        List<App> apps = new ArrayList<>(Arrays.asList(app("ok", "x", "p1", Level.GREEN), app("amber", "y", "p2", Level.AMBER),
                app("red", "z", "p3", Level.RED), app("alsoRedA", "z", "p3", Level.RED), app("fine", "z", "p3", Level.GREEN)));
        Map<String, List<App>> g = Grouper.group(apps, new Config());
        assertEquals(Arrays.asList("p3", "p2", "p1"), new ArrayList<>(g.keySet()));
        assertEquals("alsoRedA", g.get("p3").get(0).name);
        assertEquals("fine", g.get("p3").get(2).name);
    }

    @Test public void groupRulesBeatAutomaticGrouping() throws Exception {
        Config c = Config.parse("{\"groups\":{\"by\":\"project\",\"rules\":[{\"match\":\"^arr-\",\"group\":\"Media\"}]}}");
        List<App> apps = new ArrayList<>(Arrays.asList(app("arr-sonarr", "arr", "default", Level.GREEN), app("dns", "dns", "default", Level.GREEN)));
        Map<String, List<App>> g = Grouper.group(apps, c);
        assertEquals(1, g.get("Media").size());
        assertEquals(1, g.get("default").size());
    }

    @Test public void groupByNone() throws Exception {
        Config c = Config.parse("{\"groups\":{\"by\":\"none\"}}");
        assertEquals(1, Grouper.group(new ArrayList<>(Arrays.asList(app("a", "a", "p1", Level.GREEN), app("b", "b", "p2", Level.GREEN))), c).size());
    }
}
