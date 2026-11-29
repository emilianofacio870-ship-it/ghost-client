package ghost.modules;

import ghost.core.Module;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;

public class ItemEsp extends Module {
    public ItemEsp() { super("Item ESP", Category.VISUALS, "Resalta items en el suelo (glow)"); }

    @Override public void onTick(MinecraftClient mc) {
        for (Entity e : mc.world.getEntities()) if (e instanceof ItemEntity) e.setGlowing(true);
    }
    @Override public void onDisable() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world != null) for (Entity e : mc.world.getEntities()) if (e instanceof ItemEntity) e.setGlowing(false);
    }
}
