package ghost.core;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.hit.EntityHitResult;

/** Cuenta golpes, combo y alcance del último golpe. Solo mide: no modifica el juego. */
public class CombatStats {
    public static int combo, hits;
    public static double lastReach = -1;
    public static long lastHitMs;
    private static int targetId = -1, lastTargetHurt, lastSelfHurt;
    private static boolean prevAttack;
    private static long lastClick;

    public static void tick(MinecraftClient mc) {
        if (mc.player == null || mc.world == null) return;
        long now = System.currentTimeMillis();
        boolean atk = mc.options.attackKey.isPressed();
        if (atk && !prevAttack) lastClick = now;
        prevAttack = atk;
        int hs = mc.player.hurtTime;
        if (hs > 0 && lastSelfHurt == 0) combo = 0;           // te golpearon: el combo se corta
        lastSelfHurt = hs;
        if (mc.crosshairTarget instanceof EntityHitResult ehr && ehr.getEntity() instanceof LivingEntity le) {
            int id = le.getId();
            if (id != targetId) { targetId = id; lastTargetHurt = le.hurtTime; }
            if (le.hurtTime > 0 && lastTargetHurt == 0 && now - lastClick < 400) {
                combo++; hits++; lastHitMs = now;
                lastReach = mc.player.getEyePos().distanceTo(ehr.getPos());
            }
            lastTargetHurt = le.hurtTime;
        }
        if (combo > 0 && now - lastHitMs > 4000) combo = 0;
    }
}
