package com.itmecasey.anvil.forge.dev;

import java.lang.management.ManagementFactory;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.dispatch.multipart.MultiPartModel;
import net.minecraft.client.resources.model.BlockStateModelLoader;
import net.minecraft.client.resources.model.ClientItemInfoLoader;
import net.minecraft.client.resources.model.ModelDiscovery;
import net.minecraft.client.resources.model.ModelManager;
import net.minecraft.client.resources.model.ResolvedModel;
import net.minecraft.client.resources.model.UnbakedModel;
import net.minecraft.client.resources.model.cuboid.ItemModelGenerator;
import net.minecraft.client.resources.model.cuboid.MissingCuboidModel;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.Util;
import net.minecraft.world.level.block.state.BlockState;

/** Repeats the startup steps that Anvil changes, times them and compares each result with the game's own way. */
final class StartupCheck {
    private StartupCheck() {
    }

    private static Object get(Object from, Class<?> type, String name) throws ReflectiveOperationException {
        Field field = type.getDeclaredField(name);
        field.setAccessible(true);
        return field.get(from);
    }

    private static void check(String name, boolean ok) {
        System.out.println("SELFTEST " + (ok ? "PASS " : "FAIL ") + name);
    }

    private static double ms(long since) {
        return Math.round((System.nanoTime() - since) / 1e4) / 100.0;
    }

    static void client() {
        try {
            check("shape caches equal the game's own", ShapeCheck.shapes());
            models();
            // Like F3+T. The pictures taken afterwards show the reloaded models.
            Minecraft.getInstance().reloadResourcePacks().whenCompleteAsync((done, error) -> check("resources reload" + (error == null ? "" : " " + error), error == null),
                    Minecraft.getInstance());
            if (System.getenv("ANVIL_DUMP") != null) {
                ManagementFactory.getPlatformMXBean(com.sun.management.HotSpotDiagnosticMXBean.class).dumpHeap(System.getenv("ANVIL_DUMP"), true);
            }
        } catch (Exception e) {
            e.printStackTrace();
            check("startup threw " + e, false);
        }
    }

    @SuppressWarnings("unchecked")
    private static void models() throws ReflectiveOperationException {
        Minecraft game = Minecraft.getInstance();
        ResourceManager resources = game.getResourceManager();
        Method load = ModelManager.class.getDeclaredMethod("loadBlockModels", ResourceManager.class, java.util.concurrent.Executor.class);
        load.setAccessible(true);
        var all = ((java.util.concurrent.CompletableFuture<Map<Identifier, UnbakedModel>>) load.invoke(null, resources, Util.backgroundExecutor())).join();
        BlockStateModelLoader.LoadedModels states = BlockStateModelLoader.loadBlockStates(resources, Util.backgroundExecutor()).join();
        var items = ClientItemInfoLoader.scheduleLoad(resources, Util.backgroundExecutor()).join();

        // Model dependencies: the game's way asks the model of every state.
        ModelDiscovery plain = new ModelDiscovery(all, MissingCuboidModel.missingModel());
        plain.addSpecialModel(ItemModelGenerator.GENERATED_ITEM_MODEL_ID, new ItemModelGenerator());
        long start = System.nanoTime();
        states.models().values().forEach(plain::addRoot);
        System.out.println("BENCH step model_dependencies_vanilla ms=" + ms(start));
        items.contents().values().forEach(info -> plain.addRoot(info.model()));
        Map<Identifier, ResolvedModel> expected = plain.resolve();
        Method discover = ModelManager.class.getDeclaredMethod("discoverModelDependencies", Map.class, BlockStateModelLoader.LoadedModels.class, ClientItemInfoLoader.LoadedClientInfos.class);
        discover.setAccessible(true);
        start = System.nanoTime();
        Object result = discover.invoke(null, all, states, items);
        System.out.println("BENCH step model_dependencies ms=" + ms(start));
        var actual = (Map<Identifier, ResolvedModel>) get(result, result.getClass(), "models");
        boolean same = expected.keySet().equals(actual.keySet()) && expected.entrySet().stream().allMatch(e -> e.getValue().wrapped() == actual.get(e.getKey()).wrapped()
                || e.getKey().equals(ItemModelGenerator.GENERATED_ITEM_MODEL_ID) || e.getKey().equals(MissingCuboidModel.LOCATION));
        check("model dependencies (" + expected.size() + " models)", same && !expected.isEmpty());

        // Groups: two states of a multipart block are in one group exactly when the same conditions hold.
        start = System.nanoTime();
        Map<BlockState, Object> groups = new java.util.IdentityHashMap<>();
        states.models().forEach((state, model) -> groups.put(state, model.visualEqualityGroup(state)));
        System.out.println("BENCH step model_groups ms=" + ms(start));
        long checked = 0;
        long wrong = 0;
        Map<List<Object>, Object> seen = new HashMap<>();
        Map<Object, List<Object>> back = new HashMap<>();
        start = System.nanoTime();
        for (var entry : states.models().entrySet()) {
            if (!(entry.getValue() instanceof MultiPartModel.Unbaked multipart)) {
                continue;
            }
            var selectors = (List<MultiPartModel.Selector<?>>) get(multipart, MultiPartModel.Unbaked.class, "selectors");
            List<Object> shown = new ArrayList<>();
            shown.add(System.identityHashCode(multipart));
            for (int i = 0; i < selectors.size(); i++) {
                if (((Predicate<BlockState>) selectors.get(i).condition()).test(entry.getKey())) {
                    shown.add(i);
                }
            }
            Object group = groups.get(entry.getKey());
            checked++;
            if (!seen.computeIfAbsent(shown, key -> group).equals(group) || !back.computeIfAbsent(group, key -> shown).equals(shown)) {
                wrong++;
            }
        }
        System.out.println("BENCH step model_groups_vanilla ms=" + ms(start));
        check("multipart groups (" + checked + " states, " + seen.size() + " looks, " + wrong + " wrong)", checked > 0 && wrong == 0);

        // Baked models: the parts of the model a state got are the parts the game selects for that state.
        checked = 0;
        wrong = 0;
        var distinct = new java.util.IdentityHashMap<Object, Object>();
        var models = game.getModelManager().getBlockStateModelSet();
        Method select = null;
        for (BlockState state : states.models().keySet()) {
            if (!(models.get(state) instanceof MultiPartModel model)) {
                continue;
            }
            distinct.put(model, model);
            Object shared = get(model, MultiPartModel.class, "shared");
            if (select == null) {
                select = shared.getClass().getDeclaredMethod("selectModels", BlockState.class);
                select.setAccessible(true);
            }
            checked++;
            // One list object per set of parts.
            if (select.invoke(shared, state) != select.invoke(shared, get(model, MultiPartModel.class, "blockState"))) {
                wrong++;
            }
        }
        check("multipart models (" + checked + " states, " + distinct.size() + " objects, " + wrong + " wrong)", checked > 0 && wrong == 0);
    }
}
