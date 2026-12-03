package ghost.modules;

import ghost.core.Compat;
import ghost.core.Module;
import ghost.core.Setting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.Items;
import net.minecraft.util.Hand;

public class AutoFirework extends Module {
    private final Setting interval = num("Interval (ticks)", 40, 10, 200, 1);
    private final Setting maxSpeed = num("Only below speed (blocks/s)", 25, 5, 80, 1);
    private int ticks;

    public AutoFirework() { super("Firework", Category.EXTRAS, "Usa un cohete automáticamente mientras planeas con elytra"); }

    @Override public void onTick(MinecraftClient mc) {
        if (!Compat.gliding(mc.player) || mc.currentScreen != null) { ticks = 0; return; }
        if (++ticks < interval.i()) return;
        if (mc.player.getVelocity().length() * 20 > maxSpeed.num) return;
        ticks = 0;
        if (mc.player.getOffHandStack().isOf(Items.FIREWORK_ROCKET)) { mc.interactionManager.interactItem(mc.player, Hand.OFF_HAND); return; }
        var inv = mc.player.getInventory();
        for (int i = 0; i < 9; i++) {
            if (inv.getStack(i).isOf(Items.FIREWORK_ROCKET)) {
                int prev = inv.selectedSlot;
                inv.selectedSlot = i;
                mc.interactionManager.interactItem(mc.player, Hand.MAIN_HAND);
                inv.selectedSlot = prev;
                return;
            }
        }
    }
}
