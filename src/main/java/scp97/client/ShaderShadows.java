package scp97.client;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

/** Asks Iris, when installed, whether it is drawing the shadows of a shader pack. */
final class ShaderShadows {
    private static final MethodHandle DRAWING = find();

    private ShaderShadows() {}

    static boolean drawing() {
        if (DRAWING == null) return false;
        try {
            return (boolean) DRAWING.invoke();
        } catch (Throwable e) {
            return true;
        }
    }

    private static MethodHandle find() {
        try {
            Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            MethodHandles.Lookup lookup = MethodHandles.publicLookup();
            Object iris = lookup.findStatic(api, "getInstance", MethodType.methodType(api)).invoke();
            return lookup.findVirtual(api, "isRenderingShadowPass", MethodType.methodType(boolean.class)).bindTo(iris);
        } catch (Throwable e) {
            return null;
        }
    }
}
