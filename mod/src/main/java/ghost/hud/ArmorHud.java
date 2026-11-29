package ghost.hud;

import ghost.core.HudModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;

public class ArmorHud extends HudModule {
    private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    public ArmorHud() { super("Armor Status", "Armadura y durabilidad"); }

    @Override
    protected void draw(DrawContext ctx, MinecraftClient mc) {
        w = 56; h = 72;
        int y = 0;
        for (EquipmentSlot slot : SLOTS) {
            ItemStack s = mc.player.getEquippedStack(slot);
            if (!s.isEmpty()) {
                ctx.drawItem(s, 0, y);
                if (s.isDamageable()) ctx.drawTextWithShadow(mc.textRenderer, String.valueOf(s.getMaxDamage() - s.getDamage()), 20, y + 4, color.color);
            }
            y += 18;
        }
    }
}
