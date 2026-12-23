package com.itmecasey.anvil.culling;

/** Always on in play. The benchmark flips these between frames to compare both ways within one run. */
public final class DrawBatching {
    public static boolean gui = true;
    public static boolean particles = true;

    private DrawBatching() {
    }
}
