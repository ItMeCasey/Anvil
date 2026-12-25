package com.itmecasey.anvil.culling;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Whether a shader pack is drawing the world. Then a mob behind a wall can still throw a shadow, and vertices can carry more than the game's own format,
 * so everything is drawn the game's way. A shader mod that is there but does not answer counts as drawing.
 */
public final class Shaders {
    private static final Logger LOG = LoggerFactory.getLogger("anvil");
    private static final List<MethodHandle> QUESTIONS = new ArrayList<>();
    private static boolean noAnswer;

    static {
        ask("net.irisshaders.iris.api.v0.IrisApi", "isShaderPackInUse", true); // Iris and its ports
        ask("dev.opal.client.OpalHooks", "chainActive", false); // Opal
        ask("net.optifine.Config", "isShaders", false); // OptiFine
    }

    private Shaders() {
    }

    private static void ask(String owner, String question, boolean ofInstance) {
        Class<?> type;
        try {
            type = Class.forName(owner, false, Minecraft.class.getClassLoader());
        } catch (ClassNotFoundException | LinkageError e) {
            return; // Not installed.
        }
        try {
            MethodHandles.Lookup lookup = MethodHandles.publicLookup();
            MethodType answer = MethodType.methodType(boolean.class);
            QUESTIONS.add(ofInstance ? MethodHandles.filterReturnValue(lookup.findStatic(type, "getInstance", MethodType.methodType(type)), lookup.findVirtual(type, question, answer))
                    : lookup.findStatic(type, question, answer));
        } catch (ReflectiveOperationException | LinkageError e) {
            doesNotAnswer(owner, e);
        }
    }

    private static void doesNotAnswer(String owner, Throwable reason) {
        noAnswer = true;
        LOG.warn("Cannot tell whether {} draws with a shader pack; hidden mobs are drawn as in the game", owner, reason);
    }

    public static boolean active() {
        if (noAnswer) {
            return true;
        }
        for (int i = 0; i < QUESTIONS.size(); i++) {
            try {
                if ((boolean) QUESTIONS.get(i).invokeExact()) {
                    return true;
                }
            } catch (Throwable e) {
                doesNotAnswer(QUESTIONS.get(i).toString(), e);
                return true;
            }
        }
        return false;
    }
}
