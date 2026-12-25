package com.itmecasey.anvil.forge.dev;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.util.function.Function;
import net.minecraft.world.level.levelgen.SurfaceRules;

/** Surface rules as another mod would add them: Anvil's plan does not know their class. */
final class ForeignRules {
    private ForeignRules() {
    }

    /** The game's rules behind a class of our own, so everything below it runs as the game wrote it. */
    static SurfaceRules.RuleSource wrap(SurfaceRules.RuleSource rules) {
        return source(context -> ((Function<Object, Object>) (Object) rules).apply(context));
    }

    /** A rule that never places a block, but asks for a biome and a depth through the game's own context. */
    static SurfaceRules.RuleSource never() {
        SurfaceRules.RuleSource inner = SurfaceRules.ifTrue(SurfaceRules.ON_FLOOR, SurfaceRules.ifTrue(SurfaceRules.temperature(),
                SurfaceRules.ifTrue(SurfaceRules.not(SurfaceRules.temperature()), SurfaceRules.bandlands())));
        return wrap(inner);
    }

    private static SurfaceRules.RuleSource source(Function<Object, Object> apply) {
        return (SurfaceRules.RuleSource) Proxy.newProxyInstance(ForeignRules.class.getClassLoader(), new Class<?>[] {SurfaceRules.RuleSource.class}, (proxy, method, args) -> switch (method.getName()) {
            case "apply" -> apply.apply(args[0]);
            case "equals" -> proxy == args[0];
            case "hashCode" -> System.identityHashCode(proxy);
            default -> throw new InvocationTargetException(null, method.getName());
        });
    }
}
