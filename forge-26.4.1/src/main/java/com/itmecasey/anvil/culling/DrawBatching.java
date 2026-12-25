package com.itmecasey.anvil.culling;

/** Always on in play. The benchmark flips these between frames to compare both ways within one run. */
public final class DrawBatching {
    public static boolean gui = true;
    public static boolean particles = true;
    public static boolean vertices = true;
    public static boolean terrain = true;
    public static boolean sorting = true;
    public static boolean hashes = true;

    private DrawBatching() {
    }
}
