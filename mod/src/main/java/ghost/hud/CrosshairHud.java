package ghost.hud;

import ghost.core.HudDrawable;
import ghost.core.Module;
import ghost.core.ModuleManager;
import ghost.core.Setting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

public class CrosshairHud extends Module implements HudDrawable {
    private final Setting shape = sel("Shape", 0, "Cross", "Dot", "Circle", "Square");
    private final Setting col = color("Color", 0xFFFFFFFF);
    private final Setting opacity = num("Opacity", 1.0, 0.1, 1.0);
    private final Setting size = num("Size", 6, 1, 20, 1);
    private final Setting thick = num("Thickness", 1, 1, 6, 1);
    private final Setting gap = num("Gap", 2, 0, 12, 1);
    private final Setting outline = bool("Outline", true);
    private final Setting outCol = color("Outline color", 0xFF000000);
    private final Setting hideVanilla = bool("Hide vanilla crosshair", true);

    public CrosshairHud() { super("Crosshair", Category.HUD, "Mira personalizable"); }

    /** Lo consulta el mixin: si es true, se oculta la mira original. */
    public static boolean hidesVanilla() {
        Module m = ModuleManager.find("Crosshair");
        return m instanceof CrosshairHud c && c.enabled && c.hideVanilla.on;
    }

    @Override
    public void drawHud(DrawContext ctx, MinecraftClient mc) {
        if (mc.options.hudHidden || mc.currentScreen != null) return;
        drawAt(ctx, ctx.getScaledWindowWidth() / 2, ctx.getScaledWindowHeight() / 2);
    }

    public void drawAt(DrawContext ctx, int cx, int cy) {
        int c = (((int) (opacity.num * 255)) << 24) | (col.color & 0xFFFFFF);
        int s = size.i(), t = thick.i(), g = gap.i(), h = t / 2;
        switch (shape.idx) {
            case 0 -> {
                if (outline.on) {
                    rect(ctx, cx - h - s - g - 1, cy - h - 1, s + 2, t + 2, outCol.color); rect(ctx, cx + g - h + (t - h) - 1, cy - h - 1, s + 2, t + 2, outCol.color);
                    rect(ctx, cx - h - 1, cy - h - s - g - 1, t + 2, s + 2, outCol.color); rect(ctx, cx - h - 1, cy + g - h + (t - h) - 1, t + 2, s + 2, outCol.color);
                }
                rect(ctx, cx - h - s - g, cy - h, s, t, c); rect(ctx, cx + g - h + (t - h), cy - h, s, t, c);
                rect(ctx, cx - h, cy - h - s - g, t, s, c); rect(ctx, cx - h, cy + g - h + (t - h), t, s, c);
            }
            case 1 -> {
                int d = Math.max(2, t + 1);
                if (outline.on) rect(ctx, cx - d / 2 - 1, cy - d / 2 - 1, d + 2, d + 2, outCol.color);
                rect(ctx, cx - d / 2, cy - d / 2, d, d, c);
            }
            case 2 -> {
                int r = s + g;
                for (int a = 0; a < 48; a++) {
                    double ang = a * Math.PI * 2 / 48;
                    int px = cx + (int) Math.round(Math.cos(ang) * r), py = cy + (int) Math.round(Math.sin(ang) * r);
                    if (outline.on) rect(ctx, px - 1, py - 1, t + 2, t + 2, outCol.color);
                }
                for (int a = 0; a < 48; a++) {
                    double ang = a * Math.PI * 2 / 48;
                    rect(ctx, cx + (int) Math.round(Math.cos(ang) * r), cy + (int) Math.round(Math.sin(ang) * r), t, t, c);
                }
            }
            default -> {
                int r = s + g;
                if (outline.on) { rect(ctx, cx - r - 1, cy - r - 1, 2 * r + 2 + t, t + 2, outCol.color); rect(ctx, cx - r - 1, cy + r - 1, 2 * r + 2 + t, t + 2, outCol.color);
                    rect(ctx, cx - r - 1, cy - r - 1, t + 2, 2 * r + 2 + t, outCol.color); rect(ctx, cx + r - 1, cy - r - 1, t + 2, 2 * r + 2 + t, outCol.color); }
                rect(ctx, cx - r, cy - r, 2 * r + t, t, c); rect(ctx, cx - r, cy + r, 2 * r + t, t, c);
                rect(ctx, cx - r, cy - r, t, 2 * r + t, c); rect(ctx, cx + r, cy - r, t, 2 * r + t, c);
            }
        }
    }

    private static void rect(DrawContext ctx, int x, int y, int w, int h, int c) { ctx.fill(x, y, x + w, y + h, c); }
}
