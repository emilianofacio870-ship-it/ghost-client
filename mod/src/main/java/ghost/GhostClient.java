package ghost;

import ghost.core.*;
import ghost.core.Module;
import ghost.gui.ModMenuScreen;
import ghost.ui.ScreenHooks;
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
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

public class GhostClient implements ClientModInitializer {
    private static KeyBinding guiKey;
    private static boolean wasCombo, wasMenu, welcomed;

    @Override
    public void onInitializeClient() {
        System.out.println("[GhostClient] iniciando (menu: Shift derecho o Insert)");
        ModuleManager.init();
        Authorized.load();
        Config.init();
        Catalog.load();
        ScreenHooks.init();
        CosmeticsSync.start();
        WorldRender.init();

        guiKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
            "Abrir Ghost Client", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, "Ghost Client"));

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (guiKey.wasPressed()) mc.setScreen(new ModMenuScreen());
            // Respaldo: Shift derecho o Insert abren el menú aunque la tecla configurada esté en conflicto
            long mh = mc.getWindow().getHandle();
            boolean menuKey = InputUtil.isKeyPressed(mh, GLFW.GLFW_KEY_RIGHT_SHIFT) || InputUtil.isKeyPressed(mh, GLFW.GLFW_KEY_INSERT);
            if (menuKey && !wasMenu && mc.currentScreen == null && mc.player != null) mc.setScreen(new ModMenuScreen());
            wasMenu = menuKey;
            if (mc.player == null) welcomed = false;
            else if (!welcomed) { welcomed = true; mc.player.sendMessage(Text.literal("[Ghost Client] cargado. Menu: Shift DERECHO o Insert"), false); }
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
