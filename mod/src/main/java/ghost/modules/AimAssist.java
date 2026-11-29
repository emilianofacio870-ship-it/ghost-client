package ghost.modules;

import ghost.core.Module;
import ghost.core.Setting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.glfw.GLFW;

public class AimAssist extends Module {
    private final Setting range = add(Setting.number("Range", 4.5, 2, 8));
    private final Setting fov = add(Setting.number("FOV", 90, 10, 180));
    private final Setting speed = add(Setting.number("Speed", 4, 0.5, 20));
    private final Setting needClick = add(Setting.bool("Require click", true));

    public AimAssist() { super("Aim Assist", Category.COMBAT, "Ayuda a apuntar suavemente (solo entornos autorizados)"); }

    @Override
    public void onTick(MinecraftClient mc) {
        if (mc.currentScreen != null) return;
        if (needClick.on && GLFW.glfwGetMouseButton(mc.getWindow().getHandle(), GLFW.GLFW_MOUSE_BUTTON_LEFT) != GLFW.GLFW_PRESS) return;
        PlayerEntity me = mc.player, best = null;
        double bd = range.num;
        for (PlayerEntity p : mc.world.getPlayers()) {
            if (p == me || !p.isAlive()) continue;
            double d = me.distanceTo(p);
            if (d < bd) { bd = d; best = p; }
        }
        if (best == null) return;
        Vec3d eye = me.getEyePos(), t = best.getPos().add(0, best.getHeight() * 0.7, 0);
        double dx = t.x - eye.x, dy = t.y - eye.y, dz = t.z - eye.z;
        float yaw = (float) (MathHelper.atan2(dz, dx) * 180.0 / Math.PI) - 90f;
        float pitch = (float) -(MathHelper.atan2(dy, Math.sqrt(dx * dx + dz * dz)) * 180.0 / Math.PI);
        float dYaw = MathHelper.wrapDegrees(yaw - me.getYaw()), dPitch = pitch - me.getPitch();
        if (Math.abs(dYaw) > fov.num) return;
        float sp = speed.f();
        me.setYaw(me.getYaw() + MathHelper.clamp(dYaw, -sp, sp));
        me.setPitch(MathHelper.clamp(me.getPitch() + MathHelper.clamp(dPitch, -sp, sp), -90f, 90f));
    }
}
