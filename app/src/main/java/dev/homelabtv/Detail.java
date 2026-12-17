package dev.homelabtv;

/** Numbers for one app's namespace, fetched when its drill-down opens. A null field means the query returned nothing. */
public final class Detail {
    public Double podsReady, podsTotal, restarts, cpuCores, memoryBytes;
    public String error = "";
}
