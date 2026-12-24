package com.itmecasey.anvil.forge.dev;

import net.minecraft.server.MinecraftServer;

/** The fixed test places. Flat world, grass at y=-61. */
final class Scene {
    private Scene() {
    }

    static void run(MinecraftServer server, String command) {
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), command);
    }

    static void run(MinecraftServer server, String... commands) {
        for (String command : commands) {
            run(server, command);
        }
    }

    /** Hoppers, furnaces and crowded animals. */
    static void crowded(MinecraftServer server) {
        // 1024 hoppers over chests (half hold items), 1024 idle hoppers, 1024 furnaces
        run(server, "fill 0 -60 0 31 -60 31 minecraft:chest", "fill 0 -59 0 31 -59 31 minecraft:hopper",
                "fill 0 -59 40 31 -59 71 minecraft:hopper", "fill 40 -60 0 71 -60 31 minecraft:furnace");
        for (int x = 0; x < 32; x += 2) {
            for (int z = 0; z < 32; z++) {
                run(server, "item replace block " + x + " -59 " + z + " container.0 with minecraft:cobblestone 64");
            }
        }
        // 400 animals and villagers in four walled pens
        String[] mobs = {"cow", "sheep", "pig", "villager"};
        for (int pen = 0; pen < 4; pen++) {
            int x = -48 + pen * 14;
            run(server, "fill " + x + " -60 -48 " + (x + 11) + " -59 -37 minecraft:stone_bricks hollow",
                    "fill " + (x + 1) + " -60 -47 " + (x + 10) + " -59 -38 minecraft:air");
            for (int i = 0; i < 100; i++) {
                run(server, "summon minecraft:" + mobs[pen] + " " + (x + 2 + i % 8) + " -60 " + (-46 + i / 16) + " {PersistenceRequired:1b}");
            }
        }
        // work and sleep places away from the pens, boats as solid entities, and a settled pool
        run(server, "fill 80 -60 80 95 -60 83 minecraft:barrel", "fill 80 -60 90 95 -60 90 minecraft:composter", "setblock 88 -60 86 minecraft:bell",
                "fill 80 -60 0 111 -60 31 minecraft:smooth_stone", "fill 88 -59 8 91 -59 11 minecraft:water");
        for (int i = 0; i < 8; i++) {
            run(server, "summon minecraft:oak_boat " + (-46 + i) + " -60 -30");
        }
    }

    /** Machines only, no mobs, so two runs with the same seed must end the same. */
    static void machines(MinecraftServer server) {
        run(server,
                // farms: random ticks
                "fill 0 -61 0 31 -61 31 minecraft:farmland[moisture=7]", "fill 0 -60 0 31 -60 31 minecraft:wheat", "fill 8 -61 0 8 -61 31 minecraft:water",
                "fill 0 -60 34 15 -60 49 minecraft:oak_leaves[distance=7]", "fill 20 -61 34 35 -61 49 minecraft:dirt", "fill 36 -61 34 40 -61 49 minecraft:mycelium",
                // a chain of hoppers into a chest, fed from a double chest
                "setblock 40 -57 0 minecraft:chest[type=left,facing=north]", "setblock 41 -57 0 minecraft:chest[type=right,facing=north]",
                "setblock 40 -58 0 minecraft:hopper[facing=down]", "setblock 40 -59 0 minecraft:hopper[facing=east]", "setblock 41 -59 0 minecraft:chest",
                "item replace block 41 -57 0 container.3 with minecraft:diamond 20", "item replace block 40 -57 0 container.3 with minecraft:stone 9",
                // furnace fed and emptied by hoppers
                "setblock 44 -58 0 minecraft:furnace", "setblock 44 -57 0 minecraft:hopper[facing=down]", "setblock 45 -58 0 minecraft:hopper[facing=west]",
                "setblock 44 -59 0 minecraft:hopper[facing=down]", "setblock 44 -60 0 minecraft:barrel",
                "item replace block 44 -57 0 container.0 with minecraft:raw_iron 12", "item replace block 45 -58 0 container.0 with minecraft:coal 3",
                // composter between hoppers, brewing stand, sorter that never matches
                "setblock 48 -58 0 minecraft:composter", "setblock 48 -57 0 minecraft:hopper[facing=down]", "setblock 48 -59 0 minecraft:hopper[facing=down]", "setblock 48 -60 0 minecraft:chest",
                "item replace block 48 -57 0 container.0 with minecraft:wheat_seeds 64",
                "setblock 52 -58 0 minecraft:brewing_stand", "setblock 52 -57 0 minecraft:hopper[facing=down]", "setblock 53 -58 0 minecraft:hopper[facing=west]",
                "item replace block 52 -57 0 container.0 with minecraft:nether_wart 3", "item replace block 53 -58 0 container.0 with minecraft:blaze_powder 2",
                "setblock 56 -58 0 minecraft:chest", "setblock 56 -59 0 minecraft:hopper[facing=down]", "setblock 56 -60 0 minecraft:chest",
                "item replace block 56 -58 0 container.0 with minecraft:dirt 16",
                // an open hopper, a full target, a hopper on a chunk border, a crafter and a dropper
                "setblock 60 -59 0 minecraft:hopper[facing=down]", "setblock 60 -60 0 minecraft:chest",
                "setblock 63 -59 4 minecraft:hopper[facing=east]", "setblock 64 -59 4 minecraft:barrel", "item replace block 63 -59 4 container.2 with minecraft:apple 5",
                "setblock 68 -59 0 minecraft:hopper[facing=down]", "setblock 68 -60 0 minecraft:dispenser",
                "setblock 72 -58 0 minecraft:hopper[facing=down]", "setblock 72 -59 0 minecraft:crafter", "setblock 72 -60 0 minecraft:stone",
                "setblock 76 -58 0 minecraft:jukebox", "setblock 76 -59 0 minecraft:hopper[facing=down]", "setblock 76 -60 0 minecraft:chest",
                // a repeater loop that powers a hopper, and sand
                "fill 80 -61 0 86 -61 6 minecraft:stone", "setblock 80 -60 0 minecraft:repeater[facing=west,delay=4]", "setblock 81 -60 0 minecraft:redstone_wire",
                "setblock 81 -60 1 minecraft:redstone_wire", "setblock 80 -60 1 minecraft:repeater[facing=east,delay=4]", "setblock 79 -61 0 minecraft:stone", "setblock 79 -61 1 minecraft:stone",
                "setblock 79 -60 0 minecraft:redstone_wire", "setblock 79 -60 1 minecraft:redstone_wire", "setblock 82 -60 0 minecraft:hopper[facing=down]",
                // stairs of stone for water and lava
                "fill 0 -60 60 40 -58 100 minecraft:stone", "fill 4 -59 64 12 -58 72 minecraft:air", "fill 16 -58 62 30 -58 98 minecraft:air", "fill 20 -60 70 20 -58 90 minecraft:air",
                "fill 34 -58 64 34 -58 96 minecraft:oak_fence");
        for (int i = 0; i < 9; i++) {
            run(server, "item replace block 68 -60 0 container." + i + " with minecraft:arrow 64");
        }
        run(server, "item replace block 68 -59 0 container.0 with minecraft:arrow 10");
    }

    /** Changes made while the machines run; each one has to wake a sleeping hopper. */
    static void machineStep(MinecraftServer server, int tick) {
        switch (tick) {
            case 20 -> run(server, "setblock 80 -60 1 minecraft:redstone_block", "fill 6 -57 66 8 -57 68 minecraft:water", "setblock 26 -57 80 minecraft:water", "setblock 26 -57 64 minecraft:lava", "fill 34 -57 64 34 -57 96 minecraft:water");
            case 24 -> run(server, "setblock 80 -60 1 minecraft:repeater[facing=east,delay=4]");
            case 100 -> run(server, "summon minecraft:item 60.5 -57.9 0.5 {Item:{id:\"minecraft:gold_ingot\",count:7},Motion:[0.0d,0.0d,0.0d]}");
            case 200 -> run(server, "item replace block 72 -58 0 container.1 with minecraft:oak_log 5", "item replace block 56 -60 0 container.0 with minecraft:stick 3");
            case 300 -> run(server, "item replace block 41 -57 0 container.8 with minecraft:emerald 11");
            case 400 -> run(server, "item replace block 68 -60 0 container.4 with minecraft:air");
            case 500 -> run(server, "summon minecraft:chest_minecart 60.5 -58.0 0.5 {NoGravity:1b,Items:[{Slot:0b,id:\"minecraft:lapis_lazuli\",count:9}]}");
            case 600 -> run(server, "fill 6 -57 66 8 -57 68 minecraft:air", "setblock 26 -57 80 minecraft:air", "item replace block 76 -58 0 container.0 with minecraft:music_disc_cat");
            case 700 -> run(server, "setblock 60 -60 0 minecraft:barrel", "item replace block 44 -57 0 container.0 with minecraft:raw_gold 5", "item replace block 45 -58 0 container.0 with minecraft:coal 2");
            case 800 -> run(server, "data merge block 48 -57 0 {Items:[{Slot:0b,id:\"minecraft:pumpkin_pie\",count:20}]}", "setblock 60 -58 0 minecraft:chest", "item replace block 60 -58 0 container.1 with minecraft:bread 6");
            // a chain of explosions through mixed blocks, one of them in water
            case 850 -> run(server, "fill 90 -60 60 108 -53 78 minecraft:stone", "fill 92 -58 62 96 -56 66 minecraft:barrel", "fill 100 -58 62 104 -56 76 minecraft:oak_stairs",
                    "fill 92 -57 70 96 -57 74 minecraft:water", "fill 98 -60 60 98 -53 78 minecraft:obsidian", "fill 105 -56 70 107 -54 76 minecraft:tnt");
            case 900 -> run(server, "summon minecraft:tnt 94.5 -52.5 64.5 {fuse:1}", "summon minecraft:tnt 94.5 -56.0 72.5 {fuse:3}", "summon minecraft:tnt 103.5 -53.0 71.5 {fuse:5}");
            default -> {
            }
        }
    }
}
