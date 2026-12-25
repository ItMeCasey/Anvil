package com.itmecasey.anvil.forge.dev;

import java.util.Arrays;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeHolder;

/** ANVIL_BENCH=recipes: 1024 furnaces that are empty, that smelt, and that burn under an item without a recipe; then a player at a crafting table. */
final class Recipes {
    static final List<String> STAGES = List.of("furnaces_empty", "furnaces_smelting", "furnaces_stuck");

    private Recipes() {
    }

    static void furnaces(MinecraftServer server, int stage) {
        String items = stage == 0 ? "" : ",Items:[{Slot:0b,id:\"minecraft:" + (stage == 1 ? "raw_iron" : "diamond") + "\",count:64}]";
        Scene.run(server, "fill 0 -60 0 31 -60 31 minecraft:air", "fill 0 -60 0 31 -60 31 minecraft:furnace[lit=true]{lit_time_remaining:30000,lit_total_time:30000,cooking_total_time:200" + items + "}");
    }

    static void crafting(MinecraftServer server) {
        var counts = new java.util.TreeMap<String, Integer>();
        for (RecipeHolder<?> recipe : server.getRecipeManager().getRecipes()) {
            counts.merge(recipe.value().getType().toString(), 1, Integer::sum);
        }
        System.out.println("BENCH recipes " + counts);
        var level = server.overworld();
        int cooking = 0;
        for (BlockPos pos : BlockPos.betweenClosed(0, -60, 0, 31, -60, 31)) {
            cooking += level.getBlockEntity(pos) instanceof net.minecraft.world.level.block.entity.FurnaceBlockEntity furnace && furnace.getItem(0).is(Items.DIAMOND) && level.getBlockState(pos).getValue(net.minecraft.world.level.block.FurnaceBlock.LIT) ? 1 : 0;
        }
        System.out.println("BENCH stuck_and_lit=" + cooking);
        ServerPlayer player = Players.visitor(server);
        CraftingMenu menu = new CraftingMenu(1, player.getInventory(), ContainerLevelAccess.create(level, new BlockPos(0, 100, 0)));
        time("shift_click 64 crafting tables", menu, player, 64, () -> fill(menu, 64, Items.OAK_PLANKS, Items.OAK_PLANKS, null, Items.OAK_PLANKS, Items.OAK_PLANKS));
        time("shift_click 64 pickaxes", menu, player, 64, () -> fill(menu, 64, Items.DIAMOND, Items.DIAMOND, Items.DIAMOND, null, Items.STICK, null, null, Items.STICK));
        time("no recipe, one item put in", menu, player, 0, () -> fill(menu, 1, Items.DIRT, Items.DIAMOND, Items.STICK));
    }

    private static Supplier<ItemStack> fill(CraftingMenu menu, int count, Item... items) {
        for (int i = 0; i < 9; i++) {
            menu.getSlot(1 + i).set(ItemStack.EMPTY);
        }
        for (int i = 0; i < items.length; i++) {
            if (items[i] != null) {
                menu.getSlot(1 + i).set(new ItemStack(items[i], count));
            }
        }
        return () -> menu.getSlot(0).getItem();
    }

    private static void time(String name, CraftingMenu menu, ServerPlayer player, int crafts, Supplier<Supplier<ItemStack>> prepare) {
        long[] times = new long[40];
        int made = 0;
        for (int round = -20; round < times.length; round++) {
            player.getInventory().clearContent();
            ItemStack kind = prepare.get().get().copy();
            long start = System.nanoTime();
            if (crafts == 0) {
                menu.getSlot(9).set(new ItemStack(Items.DIRT));
            } else { // What a shift click on the result does.
                made = 0;
                for (ItemStack moved = menu.quickMoveStack(player, 0); !moved.isEmpty() && ItemStack.isSameItem(menu.getSlot(0).getItem(), moved); moved = menu.quickMoveStack(player, 0)) {
                    made++;
                }
                made++;
            }
            if (round >= 0) {
                times[round] = System.nanoTime() - start;
            }
            if (round == 0) {
                System.out.println("BENCH crafting " + name + ": result " + kind + ", crafted " + made + " times");
            }
        }
        Arrays.sort(times);
        System.out.printf("BENCH crafting %s ms=%.3f%n", name, times[times.length / 2] / 1e6);
    }
}
