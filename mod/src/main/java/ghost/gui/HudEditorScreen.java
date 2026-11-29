package ghost.gui;

import ghost.core.*;
import ghost.core.Module;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

public class HudEditorScreen extends Screen {
    private HudModule drag;
    private int offX, offY;

    public HudEditorScreen() { super(Text.literal("HUD Editor")); }

    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        ctx.fill(0, 0, width, height, 0x55000000);
        for (Module m : ModuleManager.all)
            if (m instanceof HudModule h && h.enabled) ctx.drawBorder(h.x - 2, h.y - 2, h.sw() + 4, h.sh() + 4, Theme.accent());
        ctx.drawCenteredTextWithShadow(textRenderer, "Arrastra para mover  ·  Rueda para escalar  ·  ESC para guardar", width / 2, height - 20, 0xFFFFFFFF);
    }

    private HudModule at(double mx, double my) {
        HudModule found = null;
        for (Module m : ModuleManager.all)
            if (m instanceof HudModule h && h.enabled && mx >= h.x && mx < h.x + h.sw() && my >= h.y && my < h.y + h.sh()) found = h;
        return found;
    }

    @Override public boolean mouseClicked(double mx, double my, int b) {
        drag = at(mx, my);
        if (drag != null) { offX = (int) mx - drag.x; offY = (int) my - drag.y; return true; }
        return super.mouseClicked(mx, my, b);
    }
    @Override public boolean mouseDragged(double mx, double my, int b, double dx, double dy) {
        if (drag == null) return false;
        drag.x = Math.max(0, Math.min(width - drag.sw(), (int) mx - offX));
        drag.y = Math.max(0, Math.min(height - drag.sh(), (int) my - offY));
        return true;
    }
    @Override public boolean mouseReleased(double mx, double my, int b) {
        if (drag != null) { drag = null; Config.save(); return true; }
        return super.mouseReleased(mx, my, b);
    }
    @Override public boolean mouseScrolled(double mx, double my, double h, double v) {
        HudModule m = at(mx, my);
        if (m == null) return false;
        m.scale.num = Math.max(m.scale.min, Math.min(m.scale.max, Math.round((m.scale.num + v * 0.1) * 10) / 10.0));
        return true;
    }
    @Override public void close() { Config.save(); super.close(); }
    @Override public boolean shouldPause() { return false; }
}
