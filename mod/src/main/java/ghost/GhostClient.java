package ghost;

import ghost.core.*;
import ghost.core.Module;
import ghost.gui.ModMenuScreen;
import ghost.modules.GhostCape;
import ghost.render.WorldRender;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;
import java.nio.file.Files;
import java.nio.file.Path;

public class GhostClient implements ClientModInitializer {
    private static KeyBinding guiKey;

    @Override
    public void onInitializeClient() {
        ModuleManager.init();
        Authorized.load();
        Config.init();
        applyLauncherCosmetics();
        WorldRender.init();

        guiKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
            "Abrir Ghost Client", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, "Ghost Client"));

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (guiKey.wasPressed()) mc.setScreen(new ModMenuScreen());
            PerfStats.tick(mc);
            ModuleManager.tick(mc);
        });

        HudRenderCallback.EVENT.register((ctx, tickCounter) -> {
            MinecraftClient mc = MinecraftClient.getInstance();
            if (mc.player == null || mc.world == null || mc.options.hudHidden) return;
            Clicks.poll(mc);
            for (Module m : ModuleManager.all) {
                if (!m.enabled) continue;
                if (m instanceof HudModule h) h.render(ctx, mc);
                else if (m instanceof HudDrawable d) d.drawHud(ctx, mc);
            }
        });

        ClientLifecycleEvents.CLIENT_STOPPING.register(c -> Config.save());
    }

    /** El launcher escribe config/ghostclient/cosmetics.json con la capa elegida en la pestaña Perfil. */
    private static void applyLauncherCosmetics() {
        try {
            Path f = FabricLoader.getInstance().getConfigDir().resolve("ghostclient").resolve("cosmetics.json");
            if (!Files.exists(f)) return;
            String s = Files.readString(f);
            if (GhostCape.INSTANCE != null) GhostCape.INSTANCE.enabled = s.contains("\"ghost\"");
        } catch (Exception ignored) {}
    }
}
