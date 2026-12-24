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

    /** Clocks, wires, lamps, pistons and comparators. */
    static void redstone(MinecraftServer server) {
        for (int i = 0; i < 6; i++) { // floors of lamps under wire
            int x = i * 20;
            run(server, "fill " + x + " -61 0 " + (x + 14) + " -61 14 minecraft:redstone_lamp", "fill " + x + " -60 0 " + (x + 14) + " -60 14 minecraft:redstone_wire");
        }
        for (int i = 0; i < 48; i++) { // a line with a repeater and a row of pistons that push stone
            int z = 24 + i * 2;
            run(server, "fill 0 -61 " + z + " 24 -61 " + z + " minecraft:stone", "fill 1 -60 " + z + " 24 -60 " + z + " minecraft:redstone_wire",
                    "setblock 12 -60 " + z + " minecraft:repeater[facing=west]");
            for (int x = 3; x < 24; x += 4) {
                if (x != 11) {
                    run(server, "setblock " + x + " -60 " + (z + 1) + " minecraft:sticky_piston[facing=up]", "setblock " + x + " -59 " + (z + 1) + " minecraft:stone");
                }
            }
        }
        for (int i = 0; i < 128; i++) { // two hoppers that hand an item back and forth, watched by a comparator
            int x = 40 + i % 16 * 5;
            int z = 24 + i / 16 * 5;
            run(server, "setblock " + x + " -60 " + z + " minecraft:hopper[facing=east]", "setblock " + (x + 1) + " -60 " + z + " minecraft:hopper[facing=west]",
                    "setblock " + x + " -60 " + (z + 1) + " minecraft:comparator[facing=north]", "fill " + x + " -60 " + (z + 2) + " " + x + " -60 " + (z + 3) + " minecraft:redstone_wire",
                    "item replace block " + x + " -60 " + z + " container.0 with minecraft:cobblestone 5");
        }
    }

    /** The clock of the wires: a third of the lines and floors change every other tick. */
    static void pulse(MinecraftServer server, int tick) {
        if (tick % 4 != 0) {
            return;
        }
        var level = server.overworld();
        for (int i = tick / 4 % 3; i < 54; i += 3) {
            var at = i < 6 ? new net.minecraft.core.BlockPos(i * 20 - 1, -60, 7) : new net.minecraft.core.BlockPos(0, -60, 24 + (i - 6) * 2);
            boolean on = level.getBlockState(at).is(net.minecraft.world.level.block.Blocks.REDSTONE_BLOCK);
            level.setBlockAndUpdate(at, (on ? net.minecraft.world.level.block.Blocks.AIR : net.minecraft.world.level.block.Blocks.REDSTONE_BLOCK).defaultBlockState());
        }
    }

    /** 1500 dropped items, in heaps and in running water, and 500 experience orbs. */
    static void drops(MinecraftServer server) {
        String[] items = {"rotten_flesh", "bone", "arrow", "string", "gunpowder", "iron_ingot", "oak_log", "wheat", "carrot", "potato", "leather", "feather", "beef", "porkchop", "egg", "sugar"};
        run(server, "fill -60 -61 0 -20 -61 60 minecraft:smooth_stone");
        for (int lane = 0; lane < 8; lane++) { // streams of eight blocks that end in a hollow
            int z = 64 + lane * 3;
            run(server, "fill -60 -60 " + (z - 1) + " -50 -59 " + (z + 1) + " minecraft:stone", "fill -59 -59 " + z + " -51 -59 " + z + " minecraft:air", "setblock -59 -59 " + z + " minecraft:water");
        }
        for (int i = 0; i < 1500; i++) {
            boolean stream = i % 3 == 0;
            double x = stream ? -58.5 + i / 3 % 7 : -58 + i % 10 * 4 + i % 7 * 0.1;
            double z = stream ? 64.5 + i / 21 % 8 * 3 : 2 + i / 10 % 14 * 4 + i % 5 * 0.1;
            // Half are full stacks, which never merge, and half are parts that do.
            run(server, "summon minecraft:item " + x + (stream ? " -58.5 " : " -59.5 ") + z + " {Item:{id:\"minecraft:" + items[(i / 7 + i) % 16] + "\",count:" + (i % 2 == 0 ? 16 : 7)
                    + ",components:{\"minecraft:max_stack_size\":16}},Age:-32768s,PickupDelay:32767s}");
        }
        for (int i = 0; i < 500; i++) {
            run(server, "summon minecraft:experience_orb " + (-58 + i % 25 * 1.5) + " -59.5 " + (2 + i / 25 * 2.8) + " {Value:" + (1 + i) + "s}");
        }
    }

    /** Wires over lamps, and items and orbs on every kind of ground, for the comparison of two worlds. */
    static void loose(MinecraftServer server) {
        run(server, "fill 44 -61 12 56 -61 24 minecraft:redstone_lamp", "fill 44 -60 12 56 -60 24 minecraft:redstone_wire", "fill 60 -61 12 100 -61 26 minecraft:stone");
        for (int z = 13; z <= 25; z += 3) {
            run(server, "fill 60 -60 " + z + " 100 -60 " + z + " minecraft:redstone_wire", "setblock 72 -60 " + z + " minecraft:repeater[facing=west]", "setblock 80 -60 " + z + " minecraft:stone",
                    "setblock 81 -60 " + z + " minecraft:redstone_wire", "setblock 80 -59 " + z + " minecraft:redstone_wire", "setblock 76 -60 " + (z + 1) + " minecraft:sticky_piston[facing=up]",
                    "setblock 76 -59 " + (z + 1) + " minecraft:slime_block", "setblock 90 -60 " + (z + 1) + " minecraft:redstone_torch");
        }
        String[] ground = {"smooth_stone", "ice", "smooth_stone_slab", "soul_sand", "slime_block", "honey_block", "powder_snow", "oak_trapdoor", "scaffolding", "hopper", "mud"};
        for (int i = 0; i < ground.length; i++) {
            run(server, "fill " + (44 + i * 4) + " -61 32 " + (47 + i * 4) + " -61 58 minecraft:stone", "fill " + (44 + i * 4) + " -60 32 " + (47 + i * 4) + " -60 58 minecraft:" + ground[i]);
        }
        run(server, "fill 44 -59 54 88 -58 58 minecraft:stone", "fill 45 -59 56 87 -58 56 minecraft:air", "setblock 45 -59 56 minecraft:water", "setblock 87 -59 56 minecraft:lava");
    }

    private static void drop(MinecraftServer server, int from) {
        String[] items = {"stick", "bone", "netherite_ingot", "string"};
        for (int i = from; i < from + 88; i++) {
            String at = " " + (44.3 + i * 7 % 44) + " " + (-58.0 + i % 3) + " " + (32.4 + i * 5 % 21 + i % 4 * 0.1) + " ";
            String motion = "Motion:[" + (i % 5 - 2) * 0.05 + "d,0.1d," + (i % 7 - 3) * 0.04 + "d]";
            run(server, "summon minecraft:item" + at + "{Item:{id:\"minecraft:" + items[i / 3 % 4] + "\",count:" + (1 + i % 9) + "}," + motion + "}", "summon minecraft:experience_orb" + at + "{Value:" + (1 + i % 40) + "s," + motion + "}");
        }
        for (int i = 0; i < 12; i++) {
            run(server, "summon minecraft:item " + (47.5 + i * 3) + " -57.5 56.5 {Item:{id:\"minecraft:" + items[i % 4] + "\",count:5}}", "summon minecraft:experience_orb " + (48.5 + i * 3) + " -57.5 56.5 {Value:7s}");
        }
    }

    /** The ground of things that lie still goes, comes back, moves and fills. */
    static void looseStep(MinecraftServer server, int tick) {
        if (tick % 6 == 0 && tick < 700) {
            var level = server.overworld();
            var at = tick / 6 % 6 == 5 ? new net.minecraft.core.BlockPos(43, -60, 18) : new net.minecraft.core.BlockPos(59, -60, 13 + tick / 6 % 6 * 3);
            boolean on = level.getBlockState(at).is(net.minecraft.world.level.block.Blocks.REDSTONE_BLOCK);
            level.setBlockAndUpdate(at, (on ? net.minecraft.world.level.block.Blocks.AIR : net.minecraft.world.level.block.Blocks.REDSTONE_BLOCK).defaultBlockState());
        }
        switch (tick) {
            case 10, 420 -> drop(server, tick);
            case 160 -> run(server, "fill 44 -60 36 88 -60 38 minecraft:air");
            case 220 -> run(server, "fill 44 -60 36 88 -60 37 minecraft:stone", "fill 50 -59 44 70 -59 46 minecraft:stone_slab");
            case 280 -> run(server, "fill 44 -60 48 88 -60 48 minecraft:oak_trapdoor[open=true]", "fill 60 -59 40 62 -59 42 minecraft:water");
            case 340 -> run(server, "fill 44 -60 48 88 -60 48 minecraft:oak_trapdoor[open=false]", "fill 60 -59 40 62 -59 42 minecraft:air", "fill 50 -59 44 70 -59 46 minecraft:air");
            case 520 -> run(server, "clone 44 -61 32 88 -60 34 44 -61 40");
            case 640 -> run(server, "fill 44 -61 32 88 -60 52 minecraft:air");
            default -> {
            }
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
