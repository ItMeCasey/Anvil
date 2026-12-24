package com.itmecasey.anvil.logic;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.Arrays;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.DataLayer;
import net.minecraft.world.level.chunk.ImposterProtoChunk;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.LightChunk;
import net.minecraft.world.level.chunk.LightChunkGetter;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.lighting.LightEngine;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/** The game's flood of light, step for step in the same order. A step to the next block stays in its section or follows a link to the next one, instead of finding the section again by its position. */
public final class LightSpread {
    private static final int DIRECTIONS = 0x3F0;
    private static final int FROM_EMPTY_SHAPE = 0x400;
    private static final int FROM_EMISSION = 0x800;
    private static final Direction[] SIDES = Direction.values();
    /** For each block of a section: the sections around it that a change there touches, one bit each. */
    private static final int[] TOUCHED = new int[4096];

    static {
        for (int at = 0; at < 4096; at++) {
            for (int bit = 0; bit < 27; bit++) {
                if (reaches(at & 15, bit % 3) && reaches(at >> 8, bit / 3 % 3) && reaches(at >> 4 & 15, bit / 9)) {
                    TOUCHED[at] |= 1 << bit;
                }
            }
        }
    }

    private final LightChunkGetter source;
    private final Storage storage;
    private final boolean sky;
    private final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
    private final Queue decreases = new Queue();
    private final Queue increases = new Queue();
    private Long2ObjectOpenHashMap<Section> byNode = new Long2ObjectOpenHashMap<>();
    private Section[] sections = new Section[64];
    private int count;
    private final VoxelShape[] shapeFrom = new VoxelShape[256];
    private final VoxelShape[] shapeTo = new VoxelShape[256];
    private final boolean[] shapeBlocks = new boolean[256];

    public LightSpread(LightChunkGetter source, Storage storage, boolean sky) {
        this.source = source;
        this.storage = storage;
        this.sky = sky;
    }

    private static boolean reaches(int at, int side) {
        return side == 1 || side == 0 && at == 0 || side == 2 && at == 15;
    }

    /** On the game's light storage. */
    public interface Storage {
        @Nullable DataLayer anvil$layer(long section);

        /** The layer to change: a copy, the first time a section changes in an update. */
        DataLayer anvil$changed(long section);

        LongSet anvil$touched();

        boolean anvil$lightOn(long section);

        /** The lowest section with sky light. */
        int anvil$bottom();
    }

    private static final class Section {
        final int index;
        final long node;
        final int y;
        final Section[] next = new Section[6];
        @Nullable DataLayer light;
        boolean changed;
        int touched;
        /** Where its blocks are: the section itself, or the chunk when that is not one of the game's own, or neither when there is no chunk. */
        boolean found;
        @Nullable LevelChunkSection blocks;
        @Nullable LightChunk chunk;
        boolean air;

        Section(int index, long node, @Nullable DataLayer light) {
            this.index = index;
            this.node = node;
            this.y = SectionPos.y(node);
            this.light = light;
        }
    }

    /** One long per step: section, block in it, and the game's level, directions and flags. */
    private static final class Queue {
        private long[] entries = new long[1024];
        private int head;
        private int tail;

        void add(Section section, int at, int data) {
            entries[tail] = (long) section.index << 24 | (long) at << 12 | data;
            tail = tail + 1 & entries.length - 1;
            if (tail == head) {
                int length = entries.length;
                long[] larger = new long[length * 2];
                System.arraycopy(entries, head, larger, 0, length - head);
                System.arraycopy(entries, 0, larger, length - head, head);
                entries = larger;
                head = 0;
                tail = length;
            }
        }

        boolean isEmpty() {
            return head == tail;
        }

        long next() {
            long entry = entries[head];
            head = head + 1 & entries.length - 1;
            return entry;
        }
    }

    private Section section(long node) {
        Section section = byNode.get(node);
        if (section == null) {
            section = new Section(count, node, storage.anvil$layer(node));
            byNode.put(node, section);
            if (count == sections.length) {
                sections = Arrays.copyOf(sections, count * 2);
            }
            sections[count++] = section;
        }
        return section;
    }

    private Section next(Section from, int side) {
        Section next = from.next[side];
        if (next == null) {
            next = section(SectionPos.offset(from.node, SIDES[side]));
            from.next[side] = next;
            next.next[side ^ 1] = from;
        }
        return next;
    }

    private static boolean leaves(int at, int side) {
        return switch (side) {
            case 0 -> (at & 0xF00) == 0;
            case 1 -> (at & 0xF00) == 0xF00;
            case 2 -> (at & 0xF0) == 0;
            case 3 -> (at & 0xF0) == 0xF0;
            case 4 -> (at & 0xF) == 0;
            default -> (at & 0xF) == 0xF;
        };
    }

    /** The block on that side, in this section or at the other end of the next one. */
    private static int step(int at, int side) {
        return switch (side) {
            case 0 -> at - 0x100 & 0xFFF;
            case 1 -> at + 0x100 & 0xFFF;
            case 2 -> at & 0xF0F | at - 0x10 & 0xF0;
            case 3 -> at & 0xF0F | at + 0x10 & 0xF0;
            case 4 -> at & 0xFF0 | at - 1 & 0xF;
            default -> at & 0xFF0 | at + 1 & 0xF;
        };
    }

    private static int get(Section section, int at) {
        return section.light.get(at & 15, at >> 8, at >> 4 & 15);
    }

    private void set(Section section, int at, int level) {
        if (!section.changed) {
            section.changed = true;
            section.light = storage.anvil$changed(section.node);
        }
        section.light.set(at & 15, at >> 8, at >> 4 & 15, level);
        section.touched |= TOUCHED[at];
    }

    private BlockPos at(Section section, int at) {
        return pos.set(SectionPos.sectionToBlockCoord(SectionPos.x(section.node), at & 15), SectionPos.sectionToBlockCoord(section.y, at >> 8),
                SectionPos.sectionToBlockCoord(SectionPos.z(section.node), at >> 4 & 15));
    }

    private BlockState state(Section section, int at) {
        if (!section.found) {
            find(section);
        }
        LevelChunkSection blocks = section.blocks;
        if (blocks != null) {
            return blocks.hasOnlyAir() ? Blocks.AIR.defaultBlockState() : blocks.getBlockState(at & 15, at >> 8, at >> 4 & 15);
        }
        if (section.air) {
            return Blocks.AIR.defaultBlockState();
        }
        return section.chunk == null ? Blocks.BEDROCK.defaultBlockState() : section.chunk.getBlockState(at(section, at));
    }

    private void find(Section section) {
        section.found = true;
        LightChunk chunk = source.getChunkForLighting(SectionPos.x(section.node), SectionPos.z(section.node));
        section.chunk = chunk;
        LightChunk real = chunk instanceof ImposterProtoChunk imposter ? imposter.getWrapped() : chunk;
        // A mod's chunk may answer for blocks that are not in its sections.
        if (real != null && (real.getClass() == ProtoChunk.class || real.getClass() == LevelChunk.class && !((LevelChunk) real).getLevel().isDebug())) {
            ChunkAccess access = (ChunkAccess) real;
            int index = access.getSectionIndexFromSectionY(section.y);
            LevelChunkSection[] all = access.getSections();
            if (index >= 0 && index < all.length) {
                section.blocks = all[index];
            } else {
                section.air = true;
            }
        }
    }

    private static boolean emptyShape(BlockState state) {
        return !state.canOcclude() || !state.useShapeForLightOcclusion();
    }

    private boolean blocked(BlockState from, BlockState to, int side) {
        VoxelShape a = LightEngine.getOcclusionShape(from, SIDES[side]);
        VoxelShape b = LightEngine.getOcclusionShape(to, SIDES[side ^ 1]);
        int slot = System.identityHashCode(a) * 31 + System.identityHashCode(b) & 255;
        if (shapeFrom[slot] != a || shapeTo[slot] != b) {
            shapeBlocks[slot] = Shapes.faceShapeOccludes(a, b);
            shapeFrom[slot] = a;
            shapeTo[slot] = b;
        }
        return shapeBlocks[slot];
    }

    /** Takes over what the game queued, then runs the decreases. The increases have to follow. */
    public int decrease(LongArrayFIFOQueue queuedDecreases, LongArrayFIFOQueue queuedIncreases) {
        take(queuedDecreases, decreases);
        take(queuedIncreases, increases);
        int steps = 0;
        for (; !decreases.isEmpty(); steps++) {
            long entry = decreases.next();
            decrease(sections[(int) (entry >>> 24)], (int) (entry >> 12) & 0xFFF, (int) entry & 0xFFF);
        }
        return steps;
    }

    private void take(LongArrayFIFOQueue queued, Queue into) {
        while (!queued.isEmpty()) {
            long node = queued.dequeueLong();
            int at = BlockPos.getX(node) & 15 | (BlockPos.getZ(node) & 15) << 4 | (BlockPos.getY(node) & 15) << 8;
            into.add(section(SectionPos.blockToSection(node)), at, (int) queued.dequeueLong());
        }
    }

    public int increase() {
        int steps = 0;
        for (; !increases.isEmpty(); steps++) {
            long entry = increases.next();
            Section from = sections[(int) (entry >>> 24)];
            int at = (int) (entry >> 12) & 0xFFF;
            int data = (int) entry & 0xFFF;
            int level = get(from, at);
            int target = data & 15;
            if ((data & FROM_EMISSION) != 0 && level < target) {
                set(from, at, target);
                level = target;
            }
            if (level == target) {
                increase(from, at, data, level);
            }
        }
        finish();
        return steps;
    }

    private void finish() {
        LongSet touched = storage.anvil$touched();
        for (int i = 0; i < count; i++) {
            Section section = sections[i];
            for (int bits = section.touched; bits != 0; bits &= bits - 1) {
                int bit = Integer.numberOfTrailingZeros(bits);
                touched.add(SectionPos.offset(section.node, bit % 3 - 1, bit / 3 % 3 - 1, bit / 9 - 1));
            }
        }
        // Nothing of the world is kept until the next update.
        if (count > 256) {
            byNode = new Long2ObjectOpenHashMap<>();
            sections = new Section[64];
        } else {
            byNode.clear();
            Arrays.fill(sections, 0, count, null);
        }
        count = 0;
    }

    private void increase(Section from, int at, int data, int level) {
        BlockState fromState = null;
        boolean fromEmpty = (data & FROM_EMPTY_SHAPE) != 0;
        int emptyBelow = sky ? emptySectionsBelow(from, at) : 0;
        for (int side = 0; side < 6; side++) {
            if ((data & 16 << side) == 0) {
                continue;
            }
            Section to = leaves(at, side) ? next(from, side) : from;
            if (to.light == null) {
                continue;
            }
            int there = step(at, side);
            int old = get(to, there);
            if (level - 1 <= old) {
                continue;
            }
            BlockState state = state(to, there);
            int now = level - Math.max(1, state.getLightDampening());
            if (now <= old) {
                continue;
            }
            boolean toEmpty = emptyShape(state);
            if (!fromEmpty && fromState == null) {
                fromState = state(from, at);
                fromEmpty = emptyShape(fromState);
            }
            if (!(fromEmpty && toEmpty) && blocked(fromState == null ? Blocks.AIR.defaultBlockState() : fromState, state, side)) {
                continue;
            }
            set(to, there, now);
            if (now > 1) {
                increases.add(to, there, DIRECTIONS & ~(16 << (side ^ 1)) | (toEmpty ? FROM_EMPTY_SHAPE : 0) | now);
            }
            if (emptyBelow != 0 && side >= 2 && to != from) {
                belowEmpty(to, there, side, now, true, emptyBelow);
            }
        }
    }

    private void decrease(Section from, int at, int data) {
        int fromLevel = data & 15;
        int emptyBelow = sky ? emptySectionsBelow(from, at) : 0;
        for (int side = 0; side < 6; side++) {
            if ((data & 16 << side) == 0) {
                continue;
            }
            Section to = leaves(at, side) ? next(from, side) : from;
            if (to.light == null) {
                continue;
            }
            int there = step(at, side);
            int level = get(to, there);
            if (level == 0) {
                continue;
            }
            int back = 16 << (side ^ 1);
            if (level > fromLevel - 1) {
                increases.add(to, there, back | level);
            } else if (sky) {
                set(to, there, 0);
                decreases.add(to, there, DIRECTIONS & ~back | level);
                if (emptyBelow != 0 && side >= 2 && to != from) {
                    belowEmpty(to, there, side, level, false, emptyBelow);
                }
            } else {
                BlockState state = state(to, there);
                int emission = state.getLightEmission(source.getLevel(), at(to, there));
                if (emission > 0 && !storage.anvil$lightOn(to.node)) {
                    emission = 0;
                }
                set(to, there, 0);
                if (emission < level) {
                    decreases.add(to, there, DIRECTIONS & ~back | level);
                }
                if (emission > 0) {
                    increases.add(to, there, DIRECTIONS | FROM_EMISSION | (emptyShape(state) ? FROM_EMPTY_SHAPE : 0) | emission & 15);
                }
            }
        }
    }

    /** Sky light beside sections without light data falls straight past them. */
    private int emptySectionsBelow(Section from, int at) {
        int x = at & 15;
        int z = at >> 4 & 15;
        if (at >> 8 != 0 || x != 0 && x != 15 && z != 0 && z != 15) {
            return 0;
        }
        int empty = 0;
        int bottom = storage.anvil$bottom();
        for (Section below = next(from, 0); below.light == null && below.y >= bottom; below = next(below, 0)) {
            empty++;
        }
        return empty;
    }

    private void belowEmpty(Section to, int at, int side, int level, boolean increase, int emptyBelow) {
        Section below = to;
        for (int i = 0; i < emptyBelow; i++) {
            below = next(below, 0);
            if (below.light == null) {
                continue;
            }
            for (int y = 15; y >= 0; y--) {
                int there = at & 0xFF | y << 8;
                int data = DIRECTIONS & ~(16 << (side ^ 1)) | level;
                if (increase) {
                    set(below, there, level);
                    if (level > 1) {
                        increases.add(below, there, data | FROM_EMPTY_SHAPE);
                    }
                } else {
                    set(below, there, 0);
                    decreases.add(below, there, data);
                }
            }
        }
    }
}
