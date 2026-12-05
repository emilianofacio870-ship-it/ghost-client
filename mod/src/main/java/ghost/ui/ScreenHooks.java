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
    public static void init() {
        ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
            if (screen instanceof TitleScreen || screen instanceof GameMenuScreen) {
                Screens.getButtons(screen).add(ButtonWidget.builder(Text.literal("Ghost Client"), b -> client.setScreen(new ModMenuScreen())).dimensions(6, 6, 90, 20).build());
            }
        });
    }
}
