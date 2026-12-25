package com.itmecasey.anvil.config;

import java.util.HashMap;
import java.util.Map;

/** What the config file says above each section and switch. */
public final class About {
    /** Lines about a switch: what it does, where it works, and when to turn it off. */
    public static final Map<String, String[]> SWITCHES = new HashMap<>();
    public static final Map<String, String> SECTIONS = Map.of(
            "memory", "Memory: keep less of the same data in memory.",
            "logic", "Logic: the work of every game tick, such as mobs, redstone, hoppers, explosions and light.",
            "culling", "Drawing: what the client does for every frame.",
            "network", "Network and saving.",
            "startup", "Startup: loading the game and opening a world.",
            "worldgen", "World generation: making new chunks. Existing seeds give the same world.");

    static {
        SWITCHES.put("memory.state_tables", new String[] {
                "Stores the links between the states of a block (a door that is open or closed, a fence joined to its",
                "neighbors) in a much smaller form. Saves the most memory with mods whose blocks have thousands of states.",
                "Works on: client and server.",
                "Turn off if you use FerriteCore, which does the same."});
        SWITCHES.put("memory.face_cache", new String[] {
                "Blocks with the same solid sides share one list of those sides instead of keeping a copy each.",
                "Works on: client and server.",
                "Turn off if a mod's blocks attach torches, rails or fences to the wrong sides."});
        SWITCHES.put("memory.quads", new String[] {
                "Block models that contain identical surfaces share them instead of storing each one again.",
                "Works on: client.",
                "Turn off if a mod's block or item models look wrong."});
        SWITCHES.put("memory.identifiers", new String[] {
                "Names such as \"minecraft:stone\" are kept once in memory instead of thousands of times.",
                "Works on: client and server."});
        SWITCHES.put("memory.unbaked_models", new String[] {
                "Throws away the raw model files once the finished models are built from them.",
                "Works on: client.",
                "Turn off if the game stops with an error that names this switch, which means that another mod builds models",
                "again later."});
        SWITCHES.put("logic.entity_lookup", new String[] {
                "A moving mob, item or player only checks the entities that can really block it, such as boats and shulkers,",
                "instead of everything nearby. Helps most with crowds.",
                "Works on: client and server.",
                "Turn off if you can walk through another mod's solid entity."});
        SWITCHES.put("logic.block_collision", new String[] {
                "Checks what a moving entity bumps into with fewer block lookups, and skips air early.",
                "Works on: client and server.",
                "Turn off if you use another mod that changes collisions, or entities fall through blocks."});
        SWITCHES.put("logic.poi_search", new String[] {
                "Remembers which parts of a chunk hold beds, job blocks, bells and portals, so villagers and portals find them",
                "faster.",
                "Works on: server.",
                "Turn off if a mod's villager job blocks are not found."});
        SWITCHES.put("logic.hopper_sleep", new String[] {
                "A hopper with nothing to do rests until something it can reach changes. Speed and order of item transfer stay",
                "the same. Hoppers beside another mod's container never rest.",
                "Works on: server.",
                "Turn off if a hopper stops moving items beside a block that another mod changes."});
        SWITCHES.put("logic.scheduled_ticks", new String[] {
                "Delayed block updates (repeaters, flowing water, falling sand) skip chunks where nothing is due yet.",
                "Works on: server.",
                "Turn off if you use another mod that changes delayed block updates."});
        SWITCHES.put("logic.random_ticks", new String[] {
                "Picks the same random blocks for crop growth, leaf decay and the like, with less work for blocks that do",
                "nothing.",
                "Works on: server.",
                "Turn off if a mod that changes random ticks or crop speed stops working."});
        SWITCHES.put("logic.fluid_spread", new String[] {
                "Flowing water and lava stop looking for a way down once a shorter one is known.",
                "Works on: server."});
        SWITCHES.put("logic.path_types", new String[] {
                "Remembers which blocks are dangerous or awkward to walk next to, so mobs find their way with fewer block",
                "lookups.",
                "Works on: server.",
                "Turn off if mobs walk into a mod's harmful blocks."});
        SWITCHES.put("logic.brain", new String[] {
                "Goes through the behaviors of villagers, piglins, axolotls and other mobs of that kind faster, in the same",
                "order.",
                "Works on: server.",
                "Turn off if a mod that adds behaviors to villagers or other mobs stops working."});
        SWITCHES.put("logic.line_of_sight", new String[] {
                "A quicker answer to \"can this mob see that one\", which skips air.",
                "Works on: client and server.",
                "Turn off if a mod that changes what mobs can see stops working."});
        SWITCHES.put("logic.nearest_target", new String[] {
                "A mob that looks for the nearest target skips everything farther away than the best one found so far.",
                "Works on: server."});
        SWITCHES.put("logic.explosions", new String[] {
                "Looks up each block once per explosion, and shares the result between entities of one kind in the same spot.",
                "Damage and broken blocks stay the same.",
                "Works on: server.",
                "Turn off if you use another mod that changes explosions."});
        SWITCHES.put("logic.light_spread", new String[] {
                "Spreads light in the same order as the game, with far fewer chunk lookups.",
                "Works on: client and server.",
                "Turn off if you use another mod that changes the light engine."});
        SWITCHES.put("logic.light_storage", new String[] {
                "After a light change, copies only the chunks that changed instead of the list of all of them.",
                "Works on: client and server.",
                "Turn off if you use another mod that changes the light engine."});
        SWITCHES.put("logic.light_sources", new String[] {
                "Finds where the sky ends in a new chunk faster.",
                "Works on: client and server."});
        SWITCHES.put("logic.cube_shapes", new String[] {
                "Uses simple arithmetic for collisions with full blocks such as stone, instead of the general code for odd",
                "shapes.",
                "Works on: client and server.",
                "Turn off if you use another mod that changes collisions."});
        SWITCHES.put("logic.block_effects", new String[] {
                "Skips the search for fire, cobwebs, portals and similar blocks when an entity moved through nothing but air.",
                "Works on: client and server.",
                "Turn off if a mod gives air an effect on entities."});
        SWITCHES.put("logic.wall_check", new String[] {
                "A quicker check for whether an entity's head is stuck inside a block. The game does this for every mob, every",
                "tick.",
                "Works on: client and server.",
                "Turn off if a mod changes when entities suffocate and that stops working."});
        SWITCHES.put("logic.chunk_lookup", new String[] {
                "Remembers up to 1024 recently used chunks instead of 4, because nearly every block the server reads first has",
                "to find its chunk. Helps redstone and dropped items most.",
                "Works on: server.",
                "Turn off if a mod replaces how the server finds chunks."});
        SWITCHES.put("logic.entity_tracking", new String[] {
                "Works out which players should see which mobs with less effort, and settles mobs that are far from everyone",
                "first. Helps with many mobs and many players.",
                "Works on: server.",
                "Turn off if a mod that shows mobs from farther away stops working."});
        SWITCHES.put("logic.redstone_wire", new String[] {
                "Works out the power of redstone dust with fewer block lookups. Signals, order and timing stay the same.",
                "Works on: server.",
                "Turn off if you use another mod that changes redstone dust, such as Alternate Current."});
        SWITCHES.put("logic.resting_items", new String[] {
                "A dropped item that lies still stops checking the blocks around it until one of them changes. Helps with many",
                "items on the ground.",
                "Works on: client and server.",
                "Turn off if items hang in the air or sink after another mod changes blocks under them."});
        SWITCHES.put("logic.resting_orbs", new String[] {
                "The same as resting_items, for experience orbs.",
                "Works on: client and server.",
                "Turn off if experience orbs hang in the air or sink after another mod changes blocks under them."});
        SWITCHES.put("culling.entities", new String[] {
                "Does not draw mobs and other entities that are completely hidden behind solid blocks. Players, and named,",
                "glowing and leashed mobs are always drawn. Steps aside while a shader pack is on.",
                "Works on: client.",
                "Turn off if a large entity of another mod vanishes when only part of it is hidden."});
        SWITCHES.put("culling.block_entities", new String[] {
                "The same for chests, signs, heads and other blocks that are drawn like entities. Steps aside while a shader",
                "pack is on.",
                "Works on: client.",
                "Turn off if a large machine of another mod vanishes when only part of it is hidden."});
        SWITCHES.put("culling.gui_batching", new String[] {
                "Draws menus and the inventory with fewer calls to the graphics card.",
                "Works on: client.",
                "Turn off if a mod's screen shows the wrong pictures."});
        SWITCHES.put("culling.particle_batching", new String[] {
                "Draws particles with less work for each one. Steps aside while a shader pack is on.",
                "Works on: client.",
                "Turn off if particles look wrong."});
        SWITCHES.put("culling.vertex_writing", new String[] {
                "Hands the shapes of mobs, text and other models to the graphics card faster. The biggest help with many mobs",
                "in view.",
                "Works on: client.",
                "Turn off if you use a mod that replaces the renderer, such as Sodium or Embeddium, or the game stops with an",
                "error that names this switch."});
        SWITCHES.put("culling.terrain_blocks", new String[] {
                "Reads each block once while the picture of a piece of terrain is built.",
                "Works on: client.",
                "Turn off if you use a mod that replaces the terrain renderer."});
        SWITCHES.put("culling.terrain_light", new String[] {
                "Remembers more of the light around the terrain that is being built.",
                "Works on: client.",
                "Turn off if block shading looks wrong, or you use a mod that replaces the terrain renderer."});
        SWITCHES.put("culling.visibility_graph", new String[] {
                "Works out faster which pieces of terrain can be seen through each other, such as caves.",
                "Works on: client.",
                "Turn off if terrain is missing until you move, or you use a mod that replaces the terrain renderer."});
        SWITCHES.put("culling.quad_sorting", new String[] {
                "Sorts see-through blocks such as water and stained glass faster.",
                "Works on: client.",
                "Turn off if water or glass looks wrong, or you use a mod that replaces the terrain renderer."});
        SWITCHES.put("culling.terrain_draws", new String[] {
                "Remembers where each piece of terrain lies on the graphics card instead of looking it up every frame.",
                "Works on: client.",
                "Turn off if you use a mod that replaces the terrain renderer."});
        SWITCHES.put("culling.biome_colors", new String[] {
                "Blends the colors of grass, leaves and water between biomes with fewer lookups.",
                "Works on: client.",
                "Turn off if a mod that changes biomes while you play shows old colors."});
        SWITCHES.put("culling.quad_hashes", new String[] {
                "Remembers a number the game works out again for every block face it adds to a piece of terrain.",
                "Works on: client.",
                "Turn off if you use a mod that replaces the terrain renderer."});
        SWITCHES.put("network.compression", new String[] {
                "Compresses data sent between server and players without an extra copy.",
                "Works on: client and server.",
                "Turn off if you use another mod that changes network compression."});
        SWITCHES.put("network.poi_saving", new String[] {
                "Prepares beds, job blocks and portals for saving on a background thread, so autosaves interrupt the game less.",
                "Works on: server.",
                "Turn off if a mod that stores extra data with them loses it."});
        SWITCHES.put("startup.model_dependencies", new String[] {
                "Asks each block model once which other models it needs, instead of once for every state of the block.",
                "Works on: client."});
        SWITCHES.put("startup.multipart_models", new String[] {
                "Loads blocks made of parts (fences, walls, cables, pipes) faster, and lets states that look the same share a",
                "model.",
                "Works on: client.",
                "Turn off if a mod's fences, cables or pipes look wrong."});
        SWITCHES.put("startup.shape_cache", new String[] {
                "Block states with the same shape share the facts worked out from it, which shortens startup and opening a",
                "world.",
                "Works on: client and server.",
                "Turn off if a mod's blocks have the wrong collision or shading."});
        SWITCHES.put("worldgen.noise", new String[] {
                "Works out the random noise that terrain is made from faster. The terrain stays the same.",
                "Works on: server.",
                "Turn off if you use another mod that changes noise, such as C2ME."});
        SWITCHES.put("worldgen.end_islands", new String[] {
                "Remembers where the islands of the End are instead of working them out again for every point.",
                "Works on: server.",
                "Turn off if a mod that changes the shape of the End stops working."});
        SWITCHES.put("worldgen.terrain_fill", new String[] {
                "Fills whole pieces of stone or air at once where nothing else can be. The terrain stays the same.",
                "Works on: server.",
                "Turn off if you use another mod that changes how terrain is filled."});
        SWITCHES.put("worldgen.function_hashes", new String[] {
                "Remembers an internal number of each part of the terrain formula that the game otherwise works out again and",
                "again.",
                "Works on: server."});
        SWITCHES.put("worldgen.surface_rules", new String[] {
                "Decides faster what the top of the ground is made of (grass, sand, snow, badlands), and asks each question",
                "once.",
                "Works on: server.",
                "Turn off if a mod that changes the game's own surface rules stops working."});
        SWITCHES.put("worldgen.biome_search", new String[] {
                "Finds the biome for a place with less work.",
                "Works on: server.",
                "Turn off if you use a mod that replaces the biome search, such as TerraBlender."});
        SWITCHES.put("worldgen.block_writes", new String[] {
                "Places blocks in a new chunk with less bookkeeping for each one.",
                "Works on: server."});
        SWITCHES.put("worldgen.chunk_lookup", new String[] {
                "A chunk being made remembers its neighbors instead of finding them again for every block.",
                "Works on: server.",
                "Turn off if a mod that changes world generation reads the wrong chunks."});
    }

    private About() {
    }
}
