package ghost.modules;

import ghost.core.Module;
import net.minecraft.client.MinecraftClient;

public class Hitboxes extends Module {
    public Hitboxes() { super("Hitboxes", Category.VISUALS, "Muestra las hitboxes de las entidades"); }

    @Override public void onTick(MinecraftClient mc) { mc.getEntityRenderDispatcher().setRenderHitboxes(true); }
    @Override public void onDisable() { MinecraftClient.getInstance().getEntityRenderDispatcher().setRenderHitboxes(false); }
}
