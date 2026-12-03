package ghost;

import ghost.core.*;
import ghost.core.Module;
import ghost.gui.ModMenuScreen;
import ghost.cosmetics.Catalog;
import ghost.cosmetics.CosmeticsSync;
import ghost.render.WorldRender;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

public class GhostClient implements ClientModInitializer {
    private static KeyBinding guiKey;
    private static boolean wasCombo;

    @Override
    public void onInitializeClient() {
        ModuleManager.init();
        Authorized.load();
        Config.init();
        Catalog.load();
        CosmeticsSync.start();
        WorldRender.init();

        guiKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
            "Abrir Ghost Client", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, "Ghost Client"));

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (guiKey.wasPressed()) mc.setScreen(new ModMenuScreen());
            long wh = mc.getWindow().getHandle();
            boolean combo = InputUtil.isKeyPressed(wh, GLFW.GLFW_KEY_LEFT_SHIFT) && InputUtil.isKeyPressed(wh, GLFW.GLFW_KEY_R);
            if (combo && !wasCombo && mc.currentScreen == null && mc.player != null) mc.setScreen(new ModMenuScreen(true));
            wasCombo = combo;
            PerfStats.tick(mc);
            CosmeticsSync.tick(mc);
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

        ClientLifecycleEvents.CLIENT_STOPPING.register(c -> {
            if (ghost.modules.Cosmetics.INSTANCE != null) ghost.modules.Cosmetics.INSTANCE.restoreVanillaCape(c);
            Config.save();
        });
    }
}
