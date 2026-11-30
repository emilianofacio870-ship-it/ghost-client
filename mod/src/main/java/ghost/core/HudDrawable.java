package ghost.core;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

/** Elemento de HUD que se dibuja solo (sin posición movible), p. ej. la mira. */
public interface HudDrawable {
    void drawHud(DrawContext ctx, MinecraftClient mc);
}
