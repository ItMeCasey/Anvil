package com.itmecasey.anvil.memory;

import java.util.concurrent.ConcurrentHashMap;

/** Shares equal identifier strings. Namespaces are always shared; paths only while resources load, then that table is dropped. */
public final class Names {
    private static final int MAX_NAMESPACES = 4096;
    private static final ConcurrentHashMap<String, String> NAMESPACES = new ConcurrentHashMap<>();
    private static volatile ConcurrentHashMap<String, String> paths = new ConcurrentHashMap<>();
    private static int reloads;

    private Names() {
    }

    public static String namespace(String name) {
        String shared = NAMESPACES.get(name);
        if (shared != null) {
            return shared;
        }
        // Names can arrive from the network, so the table has a limit.
        if (NAMESPACES.size() < MAX_NAMESPACES) {
            NAMESPACES.putIfAbsent(name, name);
        }
        return name;
    }

    public static String path(String path) {
        ConcurrentHashMap<String, String> table = paths;
        if (table == null) {
            return path;
        }
        String shared = table.putIfAbsent(path, path);
        return shared == null ? path : shared;
    }

    public static synchronized void reloadStarted() {
        if (reloads++ == 0 && paths == null) {
            paths = new ConcurrentHashMap<>();
        }
    }

    public static synchronized void reloadFinished() {
        if (--reloads == 0) {
            paths = null;
        }
    }
}
