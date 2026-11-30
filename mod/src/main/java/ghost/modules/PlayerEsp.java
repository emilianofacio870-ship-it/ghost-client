package ghost.modules;

import ghost.core.Module;
import ghost.core.Setting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;

public class PlayerEsp extends Module {
    private final Setting range = num("Max distance", 64, 8, 200, 1);
    private final Setting invisible = bool("Include invisible players", true);

    public PlayerEsp() { super("Player ESP", Category.VISUALS, "Resalta jugadores a través de paredes (solo entornos privados)"); }

    @Override public void onTick(MinecraftClient mc) {
        for (PlayerEntity p : mc.world.getPlayers()) {
            if (p == mc.player) continue;
            boolean ok = p.distanceTo(mc.player) <= range.num && (invisible.on || !p.isInvisible());
            p.setGlowing(ok);
        }
    }
    @Override public void onDisable() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world != null) for (PlayerEntity p : mc.world.getPlayers()) p.setGlowing(false);
    }
}
