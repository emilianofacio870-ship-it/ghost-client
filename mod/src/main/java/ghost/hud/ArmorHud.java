package ghost.hud;

import ghost.core.HudModule;
import ghost.core.Setting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;

public class ArmorHud extends HudModule {
    private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private final Setting orient = sel("Orientation", 0, "Vertical", "Horizontal");
    private final Setting dur = sel("Durability", 0, "Number", "Percent", "None");
    private final Setting colorByDur = bool("Color by durability", true);
    private final Setting hand = bool("Include held item", false);

    public ArmorHud() { super("Armor Status", "Armadura y durabilidad"); }

    @Override
    protected void draw(DrawContext ctx, MinecraftClient mc) {
        boolean vert = orient.idx == 0;
        int n = hand.on ? 5 : 4, i = 0;
        w = vert ? 60 : n * (dur.idx == 2 ? 20 : 44) + 2;
        h = vert ? n * 18 + 2 : 22;
        box(ctx, w, h);
        for (int k = 0; k < n; k++) {
            ItemStack s = k < 4 ? mc.player.getEquippedStack(SLOTS[k]) : mc.player.getMainHandStack();
            int x = vert ? 2 : 2 + k * (dur.idx == 2 ? 20 : 44), y = vert ? 2 + k * 18 : 3;
            if (s.isEmpty()) continue;
            ctx.drawItem(s, x, y);
            if (s.isDamageable() && dur.idx != 2) {
                int left = s.getMaxDamage() - s.getDamage();
                float frac = left / (float) s.getMaxDamage();
                String t = dur.idx == 0 ? String.valueOf(left) : Math.round(frac * 100) + "%";
                int col = colorByDur.on ? (frac > 0.6f ? 0xFF4ADE80 : frac > 0.3f ? 0xFFFACC15 : 0xFFF87171) : color.color;
                text(ctx, mc, t, x + 19, y + 4, col);
            }
        }
    }
}
