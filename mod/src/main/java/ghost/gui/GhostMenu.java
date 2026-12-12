package ghost.gui;

import ghost.core.Theme;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import java.util.ArrayList;
import java.util.List;

/** Base de los menús de Ghost Client (principal y pausa): columna centrada, botones oscuros con detalle morado. */
public abstract class GhostMenu extends Screen {
    protected static final int BTN_BG = 0xFF0F1117, BTN_HOVER = 0xFF171A24, BTN_LINE = 0xFF222636, WHITE = 0xFFFFFFFF, DIM = 0xFF8A8AA8;

    protected static class Btn {
        final String label; final boolean accent; final Runnable action; int x, y, w, h;
        Btn(String label, boolean accent, Runnable action) { this.label = label; this.accent = accent; this.action = action; }
        boolean in(double mx, double my) { return mx >= x && mx < x + w && my >= y && my < y + h; }
    }

    protected final List<Btn> btns = new ArrayList<>();

    protected GhostMenu(String title) { super(Text.literal(title)); }

    protected Btn add(String label, boolean accent, Runnable action) { Btn b = new Btn(label, accent, action); btns.add(b); return b; }

    /** Si el juego es 1.21.x muestra la versión del juego; la del mod sale de fabric.mod.json. */
    protected String versions() {
        String mc = client != null ? client.getGameVersion() : "";
        String gc = FabricLoader.getInstance().getModContainer("ghostclient").map(c -> c.getMetadata().getVersion().getFriendlyString()).orElse("?");
        return "Minecraft " + mc + "  ·  Ghost Client " + gc;
    }

    /** Fantasma en pixel art (9x11) dibujado con rectángulos: no depende de texturas ni de la versión de Minecraft. */
    protected void drawGhost(DrawContext ctx, int x, int y, int s) {
        String[] g = {"...###...", "..#####..", ".#######.", ".#eee#ee.", ".#######.", ".#######.", ".#######.", ".#######.", ".#######.", ".##.#.##.", "..#...#.."};
        for (int j = 0; j < g.length; j++) for (int i = 0; i < g[j].length(); i++) {
            char c = g[j].charAt(i);
            if (c == '.') continue;
            ctx.fill(x + i * s, y + j * s, x + (i + 1) * s, y + (j + 1) * s, c == 'e' ? 0xFF1A1030 : (j > 6 ? 0xFFD9CCFF : 0xFFF3EEFF));
        }
    }

    protected void drawLogo(DrawContext ctx, int cx, int y) {
        drawGhost(ctx, cx - 78, y, 3);
        Text t = Text.literal("GHOST").formatted(Formatting.BOLD).append(Text.literal(" CLIENT").formatted(Formatting.GRAY));
        ctx.getMatrices().push(); ctx.getMatrices().scale(1.5f, 1.5f, 1f);
        ctx.drawText(textRenderer, t, (int) ((cx - 40) / 1.5f), (int) ((y + 12) / 1.5f), WHITE, true);
        ctx.getMatrices().pop();
    }

    protected void drawBtn(DrawContext ctx, Btn b, int mx, int my) {
        boolean hov = b.in(mx, my);
        if (b.accent) {
            int a = Theme.accent();
            for (int i = 0; i < b.w; i++) {   // degradado horizontal morado → oscuro
                float t = i / (float) b.w;
                int r = (int) (((a >> 16) & 255) * (1 - t * 0.7f)), gr = (int) (((a >> 8) & 255) * (1 - t * 0.7f)), bl = (int) ((a & 255) * (1 - t * 0.7f));
                ctx.fill(b.x + i, b.y, b.x + i + 1, b.y + b.h, 0xFF000000 | (hov ? Math.min(255, r + 25) : r) << 16 | (hov ? Math.min(255, gr + 25) : gr) << 8 | (hov ? Math.min(255, bl + 25) : bl));
            }
        } else {
            ctx.fill(b.x, b.y, b.x + b.w, b.y + b.h, hov ? BTN_HOVER : BTN_BG);
            ctx.fill(b.x, b.y, b.x + b.w, b.y + 1, BTN_LINE); ctx.fill(b.x, b.y + b.h - 1, b.x + b.w, b.y + b.h, BTN_LINE);
            ctx.fill(b.x, b.y, b.x + 1, b.y + b.h, hov ? Theme.accent() : BTN_LINE); ctx.fill(b.x + b.w - 1, b.y, b.x + b.w, b.y + b.h, BTN_LINE);
        }
        ctx.drawCenteredTextWithShadow(textRenderer, b.label, b.x + b.w / 2, b.y + (b.h - 8) / 2, WHITE);
    }

    /** Coloca los botones en columna centrada. */
    protected void layoutColumn(List<Btn> list, int cx, int top, int w, int h, int gap) {
        int y = top;
        for (Btn b : list) { b.x = cx - w / 2; b.y = y; b.w = w; b.h = h; y += h + gap; }
    }

    @Override public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0) for (Btn b : btns) if (b.in(mx, my)) { b.action.run(); return true; }
        return super.mouseClicked(mx, my, button);
    }
}
