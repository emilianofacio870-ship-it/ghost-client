package ghost.gui;

import ghost.core.*;
import ghost.core.Module;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;
import java.util.*;

public class ClickGuiScreen extends Screen {
    private static final int PW = 126, HEAD = 20, ROW = 16, GAP = 8, TOP = 34, N = 5;
    private static final String[] TITLES = {"COMBAT", "VISUALS", "HUD", "EXTRAS", "CLIENT"};
    private static final int[] PRESETS = {0xFFFFFFFF, 0xFFA78BFA, 0xFF3B82F6, 0xFFEF4444, 0xFF22C55E, 0xFFFACC15, 0xFF06B6D4};
    private static final int WHITE = 0xFFFFFFFF, DIM = 0xFF8A8AA8;

    private record Hit(int x, int y, int w, int h, String kind, Object obj) {
        boolean in(double mx, double my) { return mx >= x && mx < x + w && my >= y && my < y + h; }
    }

    private final List<Hit> hits = new ArrayList<>();
    private final Set<Module> open = new HashSet<>();
    private final int[] scroll = new int[N], maxScroll = new int[N];
    private Hit dragging;
    private Module binding;

    public ClickGuiScreen() { super(Text.literal("Ghost Client")); }

    private int startX() { return (width - (N * PW + (N - 1) * GAP)) / 2; }
    private int panelH() { return height - TOP - 12; }

    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        hits.clear();
        ctx.fill(0, 0, width, height, Theme.bg());
        ctx.drawCenteredTextWithShadow(textRenderer, "GHOST CLIENT", width / 2, 12, WHITE);
        ctx.fill(width / 2 - 50, 24, width / 2 + 50, 25, Theme.accent());
        for (int i = 0; i < N; i++) {
            int px = startX() + i * (PW + GAP);
            ctx.fill(px, TOP, px + PW, TOP + panelH(), Theme.panel());
            ctx.fill(px, TOP, px + 3, TOP + HEAD, Theme.accent());
            ctx.drawTextWithShadow(textRenderer, TITLES[i], px + 10, TOP + 6, WHITE);
            ctx.enableScissor(px, TOP + HEAD, px + PW, TOP + panelH());
            int y = TOP + HEAD - scroll[i];
            if (i < 4) { for (Module m : ModuleManager.by(Module.Category.values()[i])) y = drawModule(ctx, m, px, y, mx, my); }
            else y = drawClient(ctx, px, y);
            maxScroll[i] = Math.max(0, y + scroll[i] - (TOP + panelH()));
            ctx.disableScissor();
        }
        if (binding != null) ctx.drawCenteredTextWithShadow(textRenderer, "Pulsa una tecla para " + binding.name + " (Backspace = quitar, ESC = cancelar)", width / 2, height - 10, Theme.accent());
    }

    private int drawModule(DrawContext ctx, Module m, int px, int y, int mx, int my) {
        boolean hover = mx >= px && mx < px + PW && my >= y && my < y + ROW;
        if (m.enabled) ctx.fill(px + 2, y, px + PW - 2, y + ROW - 1, Theme.accent());
        else if (hover) ctx.fill(px + 2, y, px + PW - 2, y + ROW - 1, 0x30FFFFFF);
        ctx.drawTextWithShadow(textRenderer, m.name + (m.locked() ? " [bloq]" : ""), px + 8, y + 4, m.enabled ? WHITE : DIM);
        String k = binding == m ? "..." : (m.key >= 0 ? InputUtil.fromKeyCode(m.key, 0).getLocalizedText().getString() : "");
        if (!k.isEmpty()) ctx.drawTextWithShadow(textRenderer, k, px + PW - 6 - textRenderer.getWidth(k), y + 4, DIM);
        hits.add(new Hit(px, y, PW, ROW, "mod", m));
        y += ROW;
        if (open.contains(m)) for (Setting s : m.settings) y = drawSetting(ctx, s, px, y);
        return y;
    }

    private int drawSetting(DrawContext ctx, Setting s, int px, int y) {
        int x = px + 6, w = PW - 12;
        ctx.fill(px, y, px + PW, y + ROW, 0x40000000);
        switch (s.type) {
            case BOOL -> {
                ctx.drawTextWithShadow(textRenderer, s.name, px + 10, y + 4, 0xFFCCCCDD);
                String v = s.on ? "ON" : "OFF";
                ctx.drawTextWithShadow(textRenderer, v, px + PW - 6 - textRenderer.getWidth(v), y + 4, s.on ? Theme.accent() : 0xFF777790);
                hits.add(new Hit(px, y, PW, ROW, "bool", s));
            }
            case NUMBER -> {
                int fill = (int) (w * (s.num - s.min) / (s.max - s.min));
                ctx.fill(x, y + ROW - 3, x + fill, y + ROW - 1, Theme.accent());
                ctx.fill(x + fill, y + ROW - 3, x + w, y + ROW - 1, 0xFF2A2A4A);
                String v = String.format("%.2f", s.num);
                ctx.drawTextWithShadow(textRenderer, s.name, px + 10, y + 2, 0xFFCCCCDD);
                ctx.drawTextWithShadow(textRenderer, v, px + PW - 6 - textRenderer.getWidth(v), y + 2, DIM);
                hits.add(new Hit(x, y, w, ROW, "num", s));
            }
            case COLOR -> {
                ctx.drawTextWithShadow(textRenderer, s.name, px + 10, y + 4, 0xFFCCCCDD);
                ctx.fill(px + PW - 22, y + 3, px + PW - 6, y + ROW - 3, s.color);
                hits.add(new Hit(px, y, PW, ROW, "color", s));
            }
        }
        return y + ROW;
    }

    private int row(DrawContext ctx, int px, int y, String label, String right, boolean active, String kind) {
        ctx.fill(px + 2, y, px + PW - 2, y + ROW - 1, 0x20FFFFFF);
        ctx.drawTextWithShadow(textRenderer, label, px + 8, y + 4, WHITE);
        if (!right.isEmpty()) ctx.drawTextWithShadow(textRenderer, right, px + PW - 6 - textRenderer.getWidth(right), y + 4, active ? Theme.accent() : DIM);
        if (kind != null) hits.add(new Hit(px, y, PW, ROW, kind, null));
        return y + ROW;
    }

    private int drawClient(DrawContext ctx, int px, int y) {
        MinecraftClient mc = MinecraftClient.getInstance();
        y = row(ctx, px, y, "Tema", Theme.NAMES[Theme.index], true, "theme");
        y = row(ctx, px, y, "Perfil", Config.profile, true, "profile");
        y = row(ctx, px, y, "+ Nuevo perfil", "", false, "newprofile");
        y = row(ctx, px, y, "Editor de HUD", "", false, "editor");
        boolean ok = Authorized.ok(mc);
        y = row(ctx, px, y, "Combat", ok ? "permitido" : "bloqueado", ok, null);
        y = row(ctx, px, y, "Autorizar servidor", "", false, "auth");
        ctx.drawTextWithShadow(textRenderer, "(solo si es tuyo o", px + 8, y + 2, DIM);
        ctx.drawTextWithShadow(textRenderer, " tienes permiso)", px + 8, y + 12, DIM);
        y += 28;
        y = row(ctx, px, y, "Guardar config", "", false, "save");
        return y;
    }

    private void setSlider(Hit h, double mx) {
        Setting s = (Setting) h.obj();
        double t = Math.max(0, Math.min(1, (mx - h.x()) / (double) h.w()));
        s.num = Math.round((s.min + t * (s.max - s.min)) * 100) / 100.0;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int b) {
        if (my < TOP + HEAD || my > TOP + panelH()) return super.mouseClicked(mx, my, b);
        for (Hit h : new ArrayList<>(hits)) {
            if (!h.in(mx, my)) continue;
            MinecraftClient mc = MinecraftClient.getInstance();
            switch (h.kind()) {
                case "mod" -> {
                    Module m = (Module) h.obj();
                    if (b == 0) m.toggle(); else if (b == 1) { if (!open.remove(m)) open.add(m); } else if (b == 2) binding = m;
                }
                case "bool" -> { Setting s = (Setting) h.obj(); s.on = !s.on; }
                case "color" -> {
                    Setting s = (Setting) h.obj();
                    int i = 0;
                    for (int k = 0; k < PRESETS.length; k++) if (PRESETS[k] == s.color) i = k;
                    s.color = PRESETS[(i + 1) % PRESETS.length];
                }
                case "num" -> { dragging = h; setSlider(h, mx); }
                case "theme" -> Theme.index = (Theme.index + 1) % Theme.NAMES.length;
                case "profile" -> {
                    List<String> l = Config.profiles();
                    Config.switchTo(l.get((l.indexOf(Config.profile) + 1) % l.size()));
                }
                case "newprofile" -> Config.create("perfil" + (Config.profiles().size() + 1));
                case "editor" -> mc.setScreen(new HudEditorScreen());
                case "auth" -> Authorized.addCurrent(mc);
                case "save" -> Config.save();
                default -> {}
            }
            return true;
        }
        return super.mouseClicked(mx, my, b);
    }

    @Override public boolean mouseDragged(double mx, double my, int b, double dx, double dy) {
        if (dragging != null) { setSlider(dragging, mx); return true; }
        return super.mouseDragged(mx, my, b, dx, dy);
    }
    @Override public boolean mouseReleased(double mx, double my, int b) {
        if (dragging != null) { dragging = null; Config.save(); return true; }
        return super.mouseReleased(mx, my, b);
    }
    @Override public boolean mouseScrolled(double mx, double my, double h, double v) {
        int i = (int) ((mx - startX()) / (PW + GAP));
        if (i < 0 || i >= N) return false;
        scroll[i] = Math.max(0, Math.min(maxScroll[i], scroll[i] - (int) (v * 14)));
        return true;
    }
    @Override public boolean keyPressed(int key, int scan, int mods) {
        if (binding != null) {
            if (key == GLFW.GLFW_KEY_BACKSPACE) binding.key = -1;
            else if (key != GLFW.GLFW_KEY_ESCAPE) binding.key = key;
            binding = null;
            Config.save();
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }
    @Override public void close() { Config.save(); super.close(); }
    @Override public boolean shouldPause() { return false; }
}
