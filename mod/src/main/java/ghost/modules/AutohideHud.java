package ghost.modules;

import ghost.core.Module;
import ghost.core.Setting;
import net.minecraft.client.MinecraftClient;

/** Oculta el HUD tras unos segundos sin actividad y lo vuelve a mostrar al moverte, atacar o recibir daño. */
public class AutohideHud extends Module {
    private static AutohideHud inst;
    private static long last = System.currentTimeMillis();
    private final Setting delay = num("Hide after (seconds)", 5, 1, 60, 1);

    public AutohideHud() { super("Autohide HUD", Category.HUD, "Oculta el HUD cuando no haces nada"); inst = this; }

    public static boolean hiding() { return inst != null && inst.enabled && System.currentTimeMillis() - last > inst.delay.i() * 1000L; }

    private float lastHp = -1;

    @Override public void onTickAlways(MinecraftClient mc) {
        if (mc.player == null) return;
        var o = mc.options;
        float hp = mc.player.getHealth();
        boolean hurt = lastHp >= 0 && hp < lastHp;            // recibiste daño
        lastHp = hp;
        if (mc.currentScreen != null || o.forwardKey.isPressed() || o.backKey.isPressed() || o.leftKey.isPressed() || o.rightKey.isPressed()
            || o.jumpKey.isPressed() || o.attackKey.isPressed() || o.useKey.isPressed() || hurt) last = System.currentTimeMillis();
    }
}
