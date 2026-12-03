package ghost.core;

import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Items;

/** Utilidades que evitan métodos que cambian de nombre entre versiones 1.21.x. */
public class Compat {
    /** Aproxima "planeando con elytra" sin usar isGliding()/isFallFlying() (cambian entre versiones). */
    public static boolean gliding(PlayerEntity p) {
        return !p.isOnGround() && !p.isTouchingWater() && p.getEquippedStack(EquipmentSlot.CHEST).isOf(Items.ELYTRA)
            && p.getVelocity().lengthSquared() > 0.09;
    }
}
