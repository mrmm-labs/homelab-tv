package dev.homelabtv;

import java.util.ArrayList;
import java.util.List;

public final class App {
    public final String name, namespace, project, health, sync;
    public String group = "";
    public Level level = Level.GREEN;
    public final List<Alert> alerts = new ArrayList<>();

    public App(String name, String namespace, String project, String health, String sync) {
        this.name = name;
        this.namespace = namespace;
        this.project = project;
        this.health = health;
        this.sync = sync;
    }
}
