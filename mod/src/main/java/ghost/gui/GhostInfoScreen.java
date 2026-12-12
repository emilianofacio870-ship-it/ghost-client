package ghost.gui;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;

/** Pantalla de información sencilla con botón Volver (Tienda de solo consulta, avisos). */
public class GhostInfoScreen extends GhostMenu {
    private final Screen parent; private final String head; private final String[] lines;

    public GhostInfoScreen(Screen parent, String head, String... lines) { super(head); this.parent = parent; this.head = head; this.lines = lines; }

    @Override protected void init() { btns.clear(); add("Volver", false, this::close); }
    @Override public void close() { client.setScreen(parent); }
    @Override public boolean shouldPause() { return parent != null && parent.shouldPause(); }

    @Override public void render(DrawContext ctx, int mx, int my, float delta) {
        renderBackground(ctx, mx, my, delta);
        ctx.fill(0, 0, width, height, 0x66000000);
        int cx = width / 2, y = height / 2 - 50;
        drawLogo(ctx, cx, y - 56);
        ctx.drawCenteredTextWithShadow(textRenderer, head, cx, y, WHITE);
        for (String l : lines) { y += 14; ctx.drawCenteredTextWithShadow(textRenderer, l, cx, y + 4, DIM); }
        Btn b = btns.get(0); b.w = 120; b.h = 20; b.x = cx - 60; b.y = y + 30;
        drawBtn(ctx, b, mx, my);
    }
}
