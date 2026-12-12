package ghost.ui;

import ghost.gui.ModMenuScreen;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.gui.screen.GameMenuScreen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

/** Botón "Ghost Client" en el menú principal y en el menú de pausa: abre el Mod Menu con el mouse, sin depender de ninguna tecla. */
public class ScreenHooks {
    /** true = el jugador eligió el menú clásico de Minecraft; se reinicia al entrar a un mundo. */
    public static boolean classic = false;

    /** Cada tick: cambia el menú principal y el de pausa de Minecraft por los de Ghost Client. */
    public static void tick(net.minecraft.client.MinecraftClient mc) {
        net.minecraft.client.gui.screen.Screen s = mc.currentScreen;
        if (s == null) { classic = false; return; }
        if (classic) return;
        if (s.getClass() == TitleScreen.class) mc.setScreen(new ghost.gui.GhostTitleScreen());
        else if (s.getClass() == GameMenuScreen.class) mc.setScreen(new ghost.gui.GhostPauseScreen());
    }

    public static void init() {
        ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
            if (screen instanceof TitleScreen || screen instanceof GameMenuScreen) {
                Screens.getButtons(screen).add(ButtonWidget.builder(Text.literal("Ghost Client"), b -> client.setScreen(new ModMenuScreen())).dimensions(6, 6, 90, 20).build());
            }
        });
    }
}
