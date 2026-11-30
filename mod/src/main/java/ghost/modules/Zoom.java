package ghost.modules;

import ghost.core.Module;
import ghost.core.Setting;
import net.minecraft.client.MinecraftClient;
import org.lwjgl.glfw.GLFW;

public class Zoom extends Module {
    private final Setting fov = num("Zoom FOV", 30, 30, 90, 1);
    private final Setting mode = sel("Mode", 0, "Hold key", "Toggle");
    private final Setting smooth = bool("Smooth transition", true);
    private final Setting speed = num("Transition speed", 0.35, 0.05, 1.0);
    private final Setting lowSens = bool("Reduce sensitivity", true);
    private boolean zoomed;
    private int saved;
    private double savedSens;
    private float cur;

    public Zoom() {
        super("Zoom", Category.VISUALS, "Acerca la imagen (C por defecto)");
        key = GLFW.GLFW_KEY_C;
        holdMode = true;
    }

    @Override public boolean isHold() { return mode.idx == 0; }

    @Override public void onTickAlways(MinecraftClient mc) {
        if (mc.player == null) return;
        if (enabled && !zoomed) {
            saved = mc.options.getFov().getValue(); cur = saved; zoomed = true;
            if (lowSens.on) { savedSens = mc.options.getMouseSensitivity().getValue(); }
        }
        if (!zoomed) return;
        float target = enabled ? fov.i() : saved;
        cur = smooth.on ? cur + (target - cur) * speed.f() : target;
        if (Math.abs(target - cur) < 0.6f) cur = target;
        mc.options.getFov().setValue(Math.round(cur));
        if (lowSens.on) mc.options.getMouseSensitivity().setValue(enabled ? savedSens * Math.max(0.15, fov.num / Math.max(saved, 1)) : savedSens);
        if (!enabled && Math.round(cur) == saved) { zoomed = false; mc.options.getFov().setValue(saved); if (lowSens.on) mc.options.getMouseSensitivity().setValue(savedSens); }
    }
}
