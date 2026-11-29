package ghost.modules;

import ghost.core.Module;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;

public class PlayerEsp extends Module {
    public PlayerEsp() { super("Player ESP", Category.VISUALS, "Resalta jugadores a través de paredes (glow)"); }

    @Override public void onTick(MinecraftClient mc) {
        for (PlayerEntity p : mc.world.getPlayers()) if (p != mc.player) p.setGlowing(true);
    }
    @Override public void onDisable() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world != null) for (PlayerEntity p : mc.world.getPlayers()) p.setGlowing(false);
    }
}
