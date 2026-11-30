package ghost.modules;

import ghost.core.Module;
import ghost.core.Setting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;

public class ItemEsp extends Module {
    private final Setting range = num("Max distance", 32, 4, 128, 1);

    public ItemEsp() { super("Item ESP", Category.VISUALS, "Resalta items en el suelo (solo entornos privados)"); }

    @Override public void onTick(MinecraftClient mc) {
        for (Entity e : mc.world.getEntities()) if (e instanceof ItemEntity) e.setGlowing(e.distanceTo(mc.player) <= range.num);
    }
    @Override public void onDisable() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world != null) for (Entity e : mc.world.getEntities()) if (e instanceof ItemEntity) e.setGlowing(false);
    }
}
