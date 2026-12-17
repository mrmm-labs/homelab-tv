package dev.homelabtv;

public final class Alert {
    public final String name, severity, namespace, fingerprint, summary;
    public final long startsAt;

    public Alert(String name, String severity, String namespace, String fingerprint, String summary, long startsAt) {
        this.name = name;
        this.severity = severity;
        this.namespace = namespace;
        this.fingerprint = fingerprint;
        this.summary = summary;
        this.startsAt = startsAt;
    }
}
