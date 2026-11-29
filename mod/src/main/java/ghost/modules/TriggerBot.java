package ghost.modules;

import ghost.core.Module;
import ghost.core.Setting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;

public class TriggerBot extends Module {
    private final Setting playersOnly = add(Setting.bool("Players only", true));
    private final Setting cooldown = add(Setting.number("Cooldown", 0.95, 0.5, 1.0));

    public TriggerBot() { super("Triggerbot", Category.COMBAT, "Ataca al apuntar a una entidad (solo entornos autorizados)"); }

    @Override
    public void onTick(MinecraftClient mc) {
        if (mc.currentScreen != null || mc.crosshairTarget == null || mc.crosshairTarget.getType() != HitResult.Type.ENTITY) return;
        if (mc.player.getAttackCooldownProgress(0f) < cooldown.f()) return;
        Entity t = ((EntityHitResult) mc.crosshairTarget).getEntity();
        if (!(t instanceof LivingEntity le) || !le.isAlive()) return;
        if (playersOnly.on && !(t instanceof PlayerEntity)) return;
        mc.interactionManager.attackEntity(mc.player, t);
        mc.player.swingHand(Hand.MAIN_HAND);
    }
}
