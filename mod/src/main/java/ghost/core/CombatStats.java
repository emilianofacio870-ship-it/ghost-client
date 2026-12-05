package ghost.core;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.hit.EntityHitResult;

/** Cuenta golpes, combo y alcance del último golpe. Solo mide: no modifica el juego. */
public class CombatStats {
    public static int combo, hits;
    public static double lastReach = -1;
    public static long lastHitMs;
    private static int targetId = -1;
    private static float lastTargetHp, lastSelfHp = -1;
    private static boolean prevAttack;
    private static long lastClick;

    public static void tick(MinecraftClient mc) {
        if (mc.player == null || mc.world == null) return;
        long now = System.currentTimeMillis();
        boolean atk = mc.options.attackKey.isPressed();
        if (atk && !prevAttack) lastClick = now;
        prevAttack = atk;
        float hp = mc.player.getHealth();
        if (lastSelfHp >= 0 && hp < lastSelfHp - 0.01f) combo = 0;      // te golpearon: el combo se corta
        lastSelfHp = hp;
        if (mc.crosshairTarget instanceof EntityHitResult ehr && ehr.getEntity() instanceof LivingEntity le) {
            int id = le.getId();
            float thp = le.getHealth() + le.getAbsorptionAmount();
            if (id != targetId) { targetId = id; lastTargetHp = thp; }
            if (thp < lastTargetHp - 0.01f && now - lastClick < 500) {
                combo++; hits++; lastHitMs = now;
                lastReach = mc.player.getEyePos().distanceTo(ehr.getPos());
            }
            lastTargetHp = thp;
        }
        if (combo > 0 && now - lastHitMs > 4000) combo = 0;
    }
}
