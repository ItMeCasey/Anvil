package com.itmecasey.anvil.forge.dev;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.BundlePacket;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.ClientboundKeepAlivePacket;
import net.minecraft.network.protocol.common.ServerboundKeepAlivePacket;
import net.minecraft.network.protocol.game.ClientboundChunkBatchFinishedPacket;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.network.protocol.game.ServerboundAcceptTeleportationPacket;
import net.minecraft.network.protocol.game.ServerboundChunkBatchReceivedPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ParticleStatus;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ClientDebugInfo;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.ChatVisiblity;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * 20 players in a normal world at night: 8 around a busy hub, 8 in pairs at four bases, 4 walking away from it all. They are real server players whose packets
 * are counted and dropped, so turning packets into bytes, which the game does on its network threads, is not measured.
 */
final class Players {
    private static final int[][] BASES = {{0, 0}, {900, 0}, {-900, 100}, {100, 900}, {0, -900}};
    private static final List<Bot> BOTS = new ArrayList<>();
    private static final Map<String, Integer> SENT = new HashMap<>();

    private Players() {
    }

    private static final class Bot {
        final ConcurrentLinkedQueue<Runnable> answers = new ConcurrentLinkedQueue<>();
        final int number;
        final int[] base;
        ServerPlayer player;

        Bot(int number) {
            this.number = number;
            base = BASES[number < 8 ? 0 : number < 16 ? 1 + (number - 8) / 2 : 1 + (number - 16)];
        }

        void join(MinecraftServer server) {
            var info = new ClientInformation("en_us", 10, ChatVisiblity.FULL, true, 127, HumanoidArm.RIGHT, false, true, ParticleStatus.ALL);
            var profile = new GameProfile(UUID.nameUUIDFromBytes(("bot" + number).getBytes()), "Bot" + number);
            player = new ServerPlayer(server, server.overworld(), profile, info);
            player.snapTo(base[0], 100, base[1], 0, 0);
            var connection = new Connection(PacketFlow.SERVERBOUND);
            new EmbeddedChannel(connection) {
                @Override
                protected void handleOutboundMessage(Object message) {
                    if (message instanceof Packet<?> packet) {
                        receive(packet);
                    }
                }
            };
            server.getPlayerList().placeNewPlayer(connection, player, new CommonListenerCookie(profile, 0, info, false, new ClientDebugInfo()));
            server.getConnection().getConnections().add(connection);
            player.setPermanentlyInvulnerable(true);
            answers.add(() -> player.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket()));
        }

        /** What a client answers, given on the next tick. */
        private void receive(Packet<?> packet) {
            if (packet instanceof BundlePacket<?> bundle) {
                bundle.subPackets().forEach(this::receive);
                return;
            }
            SENT.merge(packet.getClass().getSimpleName(), 1, Integer::sum);
            if (packet instanceof ClientboundKeepAlivePacket alive) {
                answers.add(() -> player.connection.handleKeepAlive(new ServerboundKeepAlivePacket(alive.getId())));
            } else if (packet instanceof ClientboundPlayerPositionPacket position) {
                answers.add(() -> player.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(position.id(), player.getX(), player.getY(), player.getZ(), player.getYRot(), player.getXRot())));
            } else if (packet instanceof ClientboundChunkBatchFinishedPacket) {
                answers.add(() -> player.connection.handleChunkBatchReceived(new ServerboundChunkBatchReceivedPacket(20)));
            }
        }

        void move(int tick) {
            for (Runnable answer; (answer = answers.poll()) != null;) {
                answer.run();
            }
            double x;
            double z;
            if (number < 16) { // Around the base at walking speed.
                double radius = 8 + number % 8 * 2;
                double angle = number + tick * 0.2 / radius;
                x = base[0] + Math.cos(angle) * radius;
                z = base[1] + Math.sin(angle) * radius;
            } else { // Away from the middle, sprinting.
                double way = 40 + tick * 0.28;
                x = base[0] + Integer.signum(base[0] / 500) * way;
                z = base[1] + Integer.signum(base[1] / 500) * way;
            }
            ServerLevel level = player.level();
            double y = level.hasChunk((int) Math.floor(x) >> 4, (int) Math.floor(z) >> 4)
                    ? level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(x), (int) Math.floor(z)) : player.getY();
            player.absSnapTo(x, y, z, (float) Math.toDegrees(Math.atan2(z - player.getZ(), x - player.getX())) - 90, 0);
            level.getChunkSource().move(player);
        }
    }

    static void join(MinecraftServer server) {
        Scene.run(server, "time set midnight", "gamerule minecraft:advance_time false", "difficulty hard", "gamerule minecraft:advance_weather false");
        for (int i = 0; i < 20; i++) {
            BOTS.add(new Bot(i));
            BOTS.getLast().join(server);
        }
    }

    /** One player for a test that moves them itself. */
    static ServerPlayer visitor(MinecraftServer server) {
        Bot bot = new Bot(0);
        bot.join(server);
        return bot.player;
    }

    /** Animals, villagers, armor stands and machines where the players are, once the ground is there. */
    static void build(MinecraftServer server) {
        String[] mobs = {"cow", "sheep", "chicken", "pig", "villager", "armor_stand"};
        for (int[] base : BASES) {
            int count = base == BASES[0] ? 150 : 60;
            for (int i = 0; i < count; i++) {
                Scene.run(server, over(base[0] - 24 + i * 7 % 48, base[1] - 24 + i * 11 % 48) + "summon minecraft:" + mobs[i % 6] + " ~ ~ ~ {PersistenceRequired:1b}");
            }
            for (int i = 0; i < count / 3; i++) {
                int x = base[0] - 20 + i % 10 * 4;
                int z = base[1] - 20 + i / 10 * 4;
                Scene.run(server, over(x, z) + "setblock ~ ~ ~ minecraft:chest", over(x, z) + "setblock ~ ~ ~ minecraft:hopper");
            }
        }
    }

    private static String over(int x, int z) {
        return "execute positioned " + x + " 0 " + z + " positioned over motion_blocking_no_leaves run ";
    }

    static void move(int tick) {
        BOTS.forEach(bot -> bot.move(tick));
    }

    static void measure() {
        SENT.clear();
    }

    static void report(MinecraftServer server, int ticks) {
        System.out.println("BENCH players=" + server.getPlayerList().getPlayerCount() + " chunks=" + server.overworld().getChunkSource().getLoadedChunksCount()
                + " packets_per_tick=" + SENT.values().stream().mapToInt(Integer::intValue).sum() / ticks);
        SENT.entrySet().stream().sorted(Map.Entry.comparingByValue(Comparator.reverseOrder())).limit(15)
                .forEach(sent -> System.out.printf("BENCH packet %s per_tick=%.1f%n", sent.getKey(), (double) sent.getValue() / ticks));
        Map<String, Integer> mobs = new HashMap<>();
        for (var entity : server.overworld().getAllEntities()) {
            mobs.merge(entity.getType().getCategory().getName(), 1, Integer::sum);
        }
        System.out.println("BENCH entities by kind " + mobs);
    }
}
