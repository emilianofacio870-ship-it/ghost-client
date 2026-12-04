package ghost.modules;

import ghost.core.Module;
import ghost.core.Setting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

/** Evita tirar objetos sin querer: hay que mantener Ctrl para soltar. */
public class DropPrevention extends Module {
    private final Setting onlyTools = bool("Only protect tools, weapons and armor", false);

    public DropPrevention() { super("Drop Prevention", Category.EXTRAS, "Mantén Ctrl para poder tirar objetos"); }

    /** Se llama al inicio de cada tick, antes de que el juego procese las teclas. */
    public void beforeTick(MinecraftClient mc) {
        if (!enabled || mc.player == null) return;
        long h = mc.getWindow().getHandle();
        boolean ctrl = InputUtil.isKeyPressed(h, GLFW.GLFW_KEY_LEFT_CONTROL) || InputUtil.isKeyPressed(h, GLFW.GLFW_KEY_RIGHT_CONTROL);
        if (ctrl || (onlyTools.on && !mc.player.getMainHandStack().isDamageable())) return;
        while (mc.options.dropKey.wasPressed()) { /* se descartan las pulsaciones */ }
    }
}
