package ghost.modules;

import ghost.core.Module;
import ghost.core.Setting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.Items;
import net.minecraft.screen.slot.SlotActionType;

public class AutoTotem extends Module {
    private final Setting delay = add(Setting.number("Delay (ticks)", 2, 0, 10));
    private int wait;

    public AutoTotem() { super("Auto Totem", Category.COMBAT, "Coloca un tótem en la mano secundaria"); }

    @Override
    public void onTick(MinecraftClient mc) {
        if (mc.currentScreen != null || mc.player.getOffHandStack().isOf(Items.TOTEM_OF_UNDYING)) { wait = 0; return; }
        if (wait++ < delay.i()) return;
        for (int i = 0; i < 36; i++) {
            if (mc.player.getInventory().getStack(i).isOf(Items.TOTEM_OF_UNDYING)) {
                int slot = i < 9 ? i + 36 : i;
                mc.interactionManager.clickSlot(mc.player.playerScreenHandler.syncId, slot, 40, SlotActionType.SWAP, mc.player);
                wait = 0;
                return;
            }
        }
    }
}
