package com.itmecasey.anvil.logic;

import net.minecraft.world.phys.Vec3;

/** One step of an entity in this tick. The game's record for it is private. */
public interface Moved {
    Vec3 from();

    Vec3 to();
}
