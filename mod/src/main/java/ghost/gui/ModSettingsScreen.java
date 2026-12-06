package ghost.gui;

import ghost.core.*;
import ghost.core.Module;
import ghost.hud.CrosshairHud;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.util.InputUtil;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;
import java.util.ArrayList;
import java.util.List;

/** Ajustes propios de cada mod: interruptores, deslizadores, colores (HEX/RGB/transparencia), desplegables, tecla y restaurar. */
public class ModSettingsScreen extends Screen {
    private static final int WHITE = 0xFFFFFFFF, DIM = 0xFF8A8AA8, PANEL = 0xFF0E0E16, OFF = 0xFF2B2B3B, BAR = 0xFF1B1B28;
    private static final int[] PRESETS = {0xFFFFFFFF, 0xFFA78BFA, 0xFF8B5CF6, 0xFF3B82F6, 0xFF22C55E, 0xFFFACC15, 0xFFEF4444, 0xFF000000};

    private record Hit(int x, int y, int w, int h, String kind, Object obj) {
        boolean in(double mx, double my) { return mx >= x && mx < x + w && my >= y && my < y + h; }
    }

    private final Screen parent;
    private final Module mod;
    private final List<Hit> hits = new ArrayList<>();
    private Hit drag;
    private int scroll, maxScroll, px, py, pw, ph, cx, cw, top, bottom;
    private boolean listening, previewing, hexFocus;
    private Setting textFocus;
    private Setting openColor;
    private final StringBuilder hex = new StringBuilder();

    public ModSettingsScreen(Screen parent, Module mod) { super(Text.literal(mod.name)); this.parent = parent; this.mod = mod; }

    private static void rr(DrawContext c, int x, int y, int w, int h, int col) {
        c.fill(x + 2, y, x + w - 2, y + h, col); c.fill(x, y + 2, x + w, y + h - 2, col); c.fill(x + 1, y + 1, x + w - 1, y + h - 1, col);
    }

    @Override public void renderBackground(DrawContext c, int mx, int my, float d) {}

    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        hits.clear();
        if (previewing) {
            ctx.drawCenteredTextWithShadow(textRenderer, "Preview - click anywhere to go back", width / 2, height - 18, WHITE);
            return;
        }
        ctx.fill(0, 0, width, height, 0x80000000);
        pw = Math.min(width - 16, 330); ph = Math.min(height - 30, 310);
        px = (width - pw) / 2; py = (height - ph) / 2;
        cx = px + 10; cw = pw - 20; top = py + 38; bottom = py + ph - 28;
        rr(ctx, px, py, pw, ph, PANEL);

        ctx.drawItem(new ItemStack(mod.icon), px + 10, py + 9);
        ctx.drawText(textRenderer, mod.name, px + 32, py + 8, WHITE, false);
        String d = mod.desc;
        while (d.length() > 4 && textRenderer.getWidth(d) > pw - 70) d = d.substring(0, d.length() - 2);
        ctx.drawText(textRenderer, d, px + 32, py + 20, DIM, false);
        rr(ctx, px + pw - 24, py + 8, 16, 16, 0xFF5B1F2A);
        ctx.drawCenteredTextWithShadow(textRenderer, "X", px + pw - 16, py + 12, WHITE);
        hits.add(new Hit(px + pw - 24, py + 8, 16, 16, "done", null));

        ctx.enableScissor(px, top, px + pw, bottom);
        int y = top - scroll;
        y = toggleRow(ctx, "Enabled", mod.enabled, "enabled", mod, y);
        y = keyRow(ctx, y);
        if (mod instanceof HudModule h) {
            y = sliderRow(ctx, "Position X", String.valueOf(h.x), h.x / (double) Math.max(1, width - h.sw()), "px", h, y);
            y = sliderRow(ctx, "Position Y", String.valueOf(h.y), h.y / (double) Math.max(1, height - h.sh()), "py", h, y);
        }
        for (Setting s : mod.settings) {
            switch (s.type) {
                case BOOL -> y = toggleRow(ctx, s.name, s.on, "bool", s, y);
                case NUMBER -> y = sliderRow(ctx, s.name, s.step >= 1 ? String.valueOf(s.i()) : String.format(java.util.Locale.ROOT, "%.2f", s.num),
                    (s.num - s.min) / (s.max - s.min), "num", s, y);
                case SELECT -> y = selectRow(ctx, s, y);
                case COLOR -> y = colorRow(ctx, s, y);
                case TEXT -> y = textRow(ctx, s, y);
            }
        }
        maxScroll = Math.max(0, y + scroll - bottom);
        scroll = Math.max(0, Math.min(scroll, maxScroll));
        ctx.disableScissor();

        // pie: restaurar / vista previa / listo
        int by = py + ph - 24, bw = (pw - 32) / 3;
        String[] labels = {"Reset defaults", "Preview", "Done"};
        String[] kinds = {"reset", "preview", "done"};
        for (int i = 0; i < 3; i++) {
            int bx = px + 10 + i * (bw + 6);
            rr(ctx, bx, by, bw, 16, i == 2 ? Theme.accent() : BAR);
            ctx.drawCenteredTextWithShadow(textRenderer, labels[i], bx + bw / 2, by + 4, WHITE);
            hits.add(new Hit(bx, by, bw, 16, kinds[i], null));
        }
        if (mod instanceof CrosshairHud ch && px + pw + 80 < width) {
            int bx = px + pw + 8;
            rr(ctx, bx, py, 70, 78, PANEL);
            ch.drawAt(ctx, bx + 35, py + 34);
            ctx.drawCenteredTextWithShadow(textRenderer, "Live preview", bx + 35, py + 66, DIM);
        }
    }

    // ---------------- filas ----------------
    private int toggleRow(DrawContext ctx, String label, boolean on, String kind, Object obj, int y) {
        ctx.drawText(textRenderer, label, cx, y + 5, WHITE, false);
        rr(ctx, cx + cw - 44, y + 1, 44, 16, on ? Theme.accent() : OFF);
        ctx.drawCenteredTextWithShadow(textRenderer, on ? "ON" : "OFF", cx + cw - 22, y + 5, WHITE);
        hits.add(new Hit(cx + cw - 44, y + 1, 44, 16, kind, obj));
        return y + 20;
    }

    private int sliderRow(DrawContext ctx, String label, String value, double frac, String kind, Object obj, int y) {
        frac = Math.max(0, Math.min(1, frac));
        ctx.drawText(textRenderer, label, cx, y + 1, WHITE, false);
        ctx.drawText(textRenderer, value, cx + cw - textRenderer.getWidth(value), y + 1, DIM, false);
        ctx.fill(cx, y + 14, cx + cw, y + 18, OFF);
        ctx.fill(cx, y + 14, cx + (int) (cw * frac), y + 18, Theme.accent());
        ctx.fill(cx + (int) (cw * frac) - 2, y + 12, cx + (int) (cw * frac) + 2, y + 20, WHITE);
        hits.add(new Hit(cx, y, cw, 22, kind, obj));
        return y + 26;
    }

    private int selectRow(DrawContext ctx, Setting s, int y) {
        ctx.drawText(textRenderer, s.name, cx, y + 5, WHITE, false);
        int bw = Math.min(cw - 90, 150);
        rr(ctx, cx + cw - bw, y + 1, bw, 16, BAR);
        String t = "< " + s.sel() + " >";
        ctx.drawCenteredTextWithShadow(textRenderer, t, cx + cw - bw / 2, y + 5, Theme.accent());
        hits.add(new Hit(cx + cw - bw, y + 1, bw, 16, "sel", s));
        return y + 20;
    }

    private int colorRow(DrawContext ctx, Setting s, int y) {
        ctx.drawText(textRenderer, s.name, cx, y + 5, WHITE, false);
        String hx = "#" + String.format("%06X", s.color & 0xFFFFFF);
        ctx.drawText(textRenderer, hx, cx + cw - 52 - textRenderer.getWidth(hx), y + 5, DIM, false);
        ctx.fill(cx + cw - 46, y + 1, cx + cw, y + 17, 0xFF000000);
        ctx.fill(cx + cw - 45, y + 2, cx + cw - 1, y + 16, 0xFF000000 | s.color);
        hits.add(new Hit(cx + cw - 46, y + 1, 46, 16, "colorToggle", s));
        y += 20;
        if (openColor != s) return y;
        ctx.drawText(textRenderer, "HEX", cx, y + 5, DIM, false);
        rr(ctx, cx + 30, y + 1, 70, 16, hexFocus ? 0xFF26263A : BAR);
        String shown = hexFocus ? "#" + hex + ((System.currentTimeMillis() / 500) % 2 == 0 ? "_" : "") : hx;
        ctx.drawText(textRenderer, shown, cx + 35, y + 5, WHITE, false);
        hits.add(new Hit(cx + 30, y + 1, 70, 16, "hex", s));
        for (int i = 0; i < PRESETS.length; i++) {
            int sx = cx + 108 + i * 15;
            if (sx + 13 > cx + cw) break;
            ctx.fill(sx, y + 2, sx + 13, y + 15, 0xFF444455);
            ctx.fill(sx + 1, y + 3, sx + 12, y + 14, PRESETS[i]);
            hits.add(new Hit(sx, y + 2, 13, 13, "preset", new Object[]{s, PRESETS[i]}));
        }
        y += 20;
        y = sliderRow(ctx, "Red", String.valueOf((s.color >> 16) & 255), ((s.color >> 16) & 255) / 255.0, "cr", s, y);
        y = sliderRow(ctx, "Green", String.valueOf((s.color >> 8) & 255), ((s.color >> 8) & 255) / 255.0, "cg", s, y);
        y = sliderRow(ctx, "Blue", String.valueOf(s.color & 255), (s.color & 255) / 255.0, "cb", s, y);
        y = sliderRow(ctx, "Opacity", Math.round(((s.color >>> 24) & 255) / 2.55) + "%", ((s.color >>> 24) & 255) / 255.0, "ca", s, y);
        return y;
    }

    private int textRow(DrawContext ctx, Setting s, int y) {
        ctx.drawText(textRenderer, s.name, cx, y + 1, WHITE, false);
        boolean f = textFocus == s;
        rr(ctx, cx, y + 11, cw, 16, f ? 0xFF26263A : BAR);
        String t = s.text + (f && (System.currentTimeMillis() / 500) % 2 == 0 ? "_" : "");
        while (t.length() > 1 && textRenderer.getWidth(t) > cw - 10) t = t.substring(1);
        ctx.drawText(textRenderer, t, cx + 5, y + 15, WHITE, false);
        hits.add(new Hit(cx, y + 11, cw, 16, "text", s));
        return y + 32;
    }

    private int keyRow(DrawContext ctx, int y) {
        ctx.drawText(textRenderer, "Key", cx, y + 5, WHITE, false);
        String t = listening ? "Press a key..." : mod.key >= 0 ? InputUtil.fromKeyCode(mod.key, 0).getLocalizedText().getString() : "None";
        rr(ctx, cx + cw - 100, y + 1, 100, 16, listening ? Theme.accent() : BAR);
        ctx.drawCenteredTextWithShadow(textRenderer, t, cx + cw - 50, y + 5, WHITE);
        hits.add(new Hit(cx + cw - 100, y + 1, 100, 16, "key", null));
        return y + 20;
    }

    // ---------------- interacción ----------------
    private void applyDrag(double mx) {
        if (drag == null) return;
        double f = Math.max(0, Math.min(1, (mx - drag.x()) / (double) drag.w()));
        switch (drag.kind()) {
            case "num" -> {
                Setting s = (Setting) drag.obj();
                double v = s.min + f * (s.max - s.min);
                v = s.step > 0 ? Math.round(v / s.step) * s.step : Math.round(v * 100) / 100.0;
                s.num = Math.max(s.min, Math.min(s.max, v));
            }
            case "px" -> { HudModule h = (HudModule) drag.obj(); h.x = (int) (f * Math.max(0, width - h.sw())); }
            case "py" -> { HudModule h = (HudModule) drag.obj(); h.y = (int) (f * Math.max(0, height - h.sh())); }
            case "cr", "cg", "cb", "ca" -> {
                Setting s = (Setting) drag.obj();
                int v = (int) Math.round(f * 255), sh = drag.kind().equals("cr") ? 16 : drag.kind().equals("cg") ? 8 : drag.kind().equals("cb") ? 0 : 24;
                s.color = (s.color & ~(255 << sh)) | (v << sh);
            }
            default -> {}
        }
    }

    @Override
    public boolean mouseClicked(double mx, double my, int b) {
        if (previewing) { previewing = false; return true; }
        hexFocus = false;
        textFocus = null;
        for (Hit h : new ArrayList<>(hits)) {
            if (!h.in(mx, my)) continue;
            String k = h.kind();
            boolean scrolled = !k.equals("reset") && !k.equals("preview") && !k.equals("done");
            if (scrolled && (my < top || my >= bottom)) continue;
            switch (k) {
                case "enabled" -> mod.toggle();
                case "bool" -> { Setting s = (Setting) h.obj(); s.on = !s.on; }
                case "sel" -> { Setting s = (Setting) h.obj(); int n = s.options.length; s.idx = (s.idx + (b == 1 ? n - 1 : 1)) % n; }
                case "colorToggle" -> openColor = openColor == h.obj() ? null : (Setting) h.obj();
                case "hex" -> { hexFocus = true; hex.setLength(0); hex.append(String.format("%06X", ((Setting) h.obj()).color & 0xFFFFFF)); hex.setLength(0); }
                case "preset" -> { Object[] o = (Object[]) h.obj(); Setting s = (Setting) o[0]; s.color = (s.color & 0xFF000000) | ((Integer) o[1] & 0xFFFFFF); }
                case "key" -> listening = true;
                case "text" -> textFocus = (Setting) h.obj();
                case "num", "px", "py", "cr", "cg", "cb", "ca" -> { drag = h; applyDrag(mx); }
                case "reset" -> mod.resetSettings();
                case "preview" -> previewing = true;
                case "done" -> close();
                default -> {}
            }
            Config.save();
            return true;
        }
        return super.mouseClicked(mx, my, b);
    }

    @Override public boolean mouseDragged(double mx, double my, int b, double dx, double dy) {
        if (drag != null) { applyDrag(mx); return true; }
        return super.mouseDragged(mx, my, b, dx, dy);
    }
    @Override public boolean mouseReleased(double mx, double my, int b) {
        if (drag != null) { drag = null; Config.save(); return true; }
        return super.mouseReleased(mx, my, b);
    }
    @Override public boolean mouseScrolled(double mx, double my, double h, double v) {
        scroll = Math.max(0, Math.min(maxScroll, scroll - (int) (v * 18)));
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (listening) {
            if (key == GLFW.GLFW_KEY_BACKSPACE) mod.key = -1; else if (key != GLFW.GLFW_KEY_ESCAPE) mod.key = key;
            listening = false; Config.save();
            return true;
        }
        if (textFocus != null) {
            if (key == GLFW.GLFW_KEY_BACKSPACE && !textFocus.text.isEmpty()) textFocus.text = textFocus.text.substring(0, textFocus.text.length() - 1);
            else if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_ESCAPE) { textFocus = null; Config.save(); }
            return true;
        }
        if (hexFocus) {
            if (key == GLFW.GLFW_KEY_BACKSPACE && hex.length() > 0) hex.setLength(hex.length() - 1);
            else if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_ESCAPE) hexFocus = false;
            return true;
        }
        if (previewing) { previewing = false; return true; }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public boolean charTyped(char chr, int mods) {
        if (textFocus != null && chr >= 32 && textFocus.text.length() < 120) { textFocus.text += chr; return true; }
        if (hexFocus && openColor != null && Character.digit(chr, 16) >= 0 && hex.length() < 6) {
            hex.append(Character.toUpperCase(chr));
            if (hex.length() == 6) { openColor.color = (openColor.color & 0xFF000000) | Integer.parseInt(hex.toString(), 16); Config.save(); }
            return true;
        }
        return super.charTyped(chr, mods);
    }

    @Override public void close() { Config.save(); MinecraftClient.getInstance().setScreen(parent); }
    @Override public boolean shouldPause() { return false; }
}
