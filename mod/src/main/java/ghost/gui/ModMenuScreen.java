package ghost.gui;

import ghost.core.*;
import ghost.core.Module;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/** Mod Menu con tarjetas: pestañas, buscador, favoritos, interruptor y engranaje por mod. */
public class ModMenuScreen extends Screen {
    private static final String[] TABS = {"All", "New", "HUD", "PvP", "Visuals", "Extras", "Favorites"};
    private static final int WHITE = 0xFFFFFFFF, DIM = 0xFF8A8AA8, PANEL = 0xFF0E0E16, CARD = 0xFF171722, OFF = 0xFF2B2B3B, BAR = 0xFF1B1B28;

    private record Hit(int x, int y, int w, int h, String kind, Object obj) {
        boolean in(double mx, double my) { return mx >= x && mx < x + w && my >= y && my < y + h; }
    }

    private final List<Hit> hits = new ArrayList<>();
    private static int tab;
    private int scroll, maxScroll, gy, gh;
    private String query = "";
    private boolean focus;
    private final boolean secret;

    public ModMenuScreen() { this(false); }
    /** secret = true abre el panel LABS (Shift izq + R) con los módulos de entrenamiento/pruebas. */
    public ModMenuScreen(boolean secret) { super(Text.literal("Ghost Client")); this.secret = secret; }

    private List<Module> visible() {
        List<Module> out = new ArrayList<>();
        String q = query.toLowerCase();
        for (Module m : ModuleManager.all) {
            if (m.hidden != secret) continue;
            boolean ok = switch (tab) {
                case 1 -> m.isNew;
                case 2 -> m.category == Module.Category.HUD;
                case 3 -> m.pvp || m.category == Module.Category.COMBAT;
                case 4 -> m.category == Module.Category.VISUALS;
                case 5 -> m.category == Module.Category.EXTRAS;
                case 6 -> m.favorite;
                default -> true;
            };
            if (ok && (q.isEmpty() || m.name.toLowerCase().contains(q) || m.desc.toLowerCase().contains(q))) out.add(m);
        }
        return out;
    }

    private static void rr(DrawContext c, int x, int y, int w, int h, int col) {
        c.fill(x + 2, y, x + w - 2, y + h, col); c.fill(x, y + 2, x + w, y + h - 2, col); c.fill(x + 1, y + 1, x + w - 1, y + h - 1, col);
    }
    private static void gear(DrawContext c, int x, int y, int col, int bg) {
        c.fill(x + 1, y + 1, x + 6, y + 6, col); c.fill(x + 2, y + 2, x + 5, y + 5, bg);
        c.fill(x + 3, y, x + 4, y + 1, col); c.fill(x + 3, y + 6, x + 4, y + 7, col); c.fill(x, y + 3, x + 1, y + 4, col); c.fill(x + 6, y + 3, x + 7, y + 4, col);
    }
    private static void heart(DrawContext c, int x, int y, int col) {
        c.fill(x + 1, y, x + 3, y + 1, col); c.fill(x + 4, y, x + 6, y + 1, col); c.fill(x, y + 1, x + 7, y + 3, col);
        c.fill(x + 1, y + 3, x + 6, y + 4, col); c.fill(x + 2, y + 4, x + 5, y + 5, col); c.fill(x + 3, y + 5, x + 4, y + 6, col);
    }

    private int pill(DrawContext ctx, int x, int y, String label, boolean active, String kind) {
        int w = textRenderer.getWidth(label) + 16;
        rr(ctx, x, y, w, 18, active ? Theme.accent() : BAR);
        ctx.drawText(textRenderer, label, x + 8, y + 5, active ? WHITE : DIM, false);
        hits.add(new Hit(x, y, w, 18, kind, null));
        return x + w;
    }

    @Override public void renderBackground(DrawContext c, int mx, int my, float d) {}

    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        hits.clear();
        MinecraftClient mc = MinecraftClient.getInstance();
        ctx.fill(0, 0, width, height, 0xB0000000);
        int pw = Math.min(width - 16, 620), ph = Math.min(height - 64, 340), px = (width - pw) / 2, py = 40;

        // ---- barra superior ----
        int x = px, ty = 12;
        x = pill(ctx, x, ty, secret ? "LABS" : "MOD MENU", true, "none");
        x = pill(ctx, x + 4, ty, "HUD EDITOR", false, "editor");
        x = pill(ctx, x + 4, ty, "PROFILE: " + Config.profile, false, "profile");
        x = pill(ctx, x + 4, ty, "THEME: " + Theme.NAMES[Theme.index], false, "theme");
        pill(ctx, x + 4, ty, Authorized.ok(mc) ? "COMBAT: ALLOWED" : "AUTHORIZE SERVER", false, "auth");
        int rx = px + pw - 18;
        rr(ctx, rx, ty, 18, 18, 0xFF5B1F2A);
        ctx.drawCenteredTextWithShadow(textRenderer, "X", rx + 9, ty + 5, WHITE);
        hits.add(new Hit(rx, ty, 18, 18, "close", null));
        String clock = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy/MM/dd hh:mm a"));
        int cw0 = textRenderer.getWidth(clock) + 14;
        if (rx - cw0 - 4 > x + 120) { rr(ctx, rx - cw0 - 4, ty, cw0, 18, BAR); ctx.drawText(textRenderer, clock, rx - cw0 + 3, ty + 5, DIM, false); }

        // ---- panel ----
        rr(ctx, px, py, pw, ph, PANEL);
        int tx = px + 8;
        for (int i = 0; i < TABS.length; i++) {
            int w = textRenderer.getWidth(TABS[i]) + 14;
            rr(ctx, tx, py + 8, w, 16, i == tab ? Theme.accent() : BAR);
            ctx.drawText(textRenderer, TABS[i], tx + 7, py + 12, i == tab ? WHITE : DIM, false);
            hits.add(new Hit(tx, py + 8, w, 16, "tab", i));
            tx += w + 3;
        }
        int sw = 110, sx = px + pw - sw - 8;
        if (sx > tx) {
            rr(ctx, sx, py + 8, sw, 16, focus ? 0xFF26263A : BAR);
            String shown = query.isEmpty() && !focus ? "Search" : query + (focus && (System.currentTimeMillis() / 500) % 2 == 0 ? "_" : "");
            ctx.drawText(textRenderer, shown, sx + 6, py + 12, query.isEmpty() && !focus ? DIM : WHITE, false);
            hits.add(new Hit(sx, py + 8, sw, 16, "search", null));
        }

        // ---- cuadrícula de tarjetas ----
        int gx = px + 8, gw = pw - 16;
        gy = py + 32; gh = ph - 40;
        int cols = Math.max(2, gw / 140), cw = (gw - (cols - 1) * 6) / cols, ch = 92;
        List<Module> mods = visible();
        int rows = (mods.size() + cols - 1) / cols;
        maxScroll = Math.max(0, rows * (ch + 6) - gh);
        scroll = Math.max(0, Math.min(scroll, maxScroll));
        ctx.enableScissor(gx, gy, gx + gw, gy + gh);
        for (int i = 0; i < mods.size(); i++) {
            int cx = gx + (i % cols) * (cw + 6), cy = gy + (i / cols) * (ch + 6) - scroll;
            if (cy + ch < gy || cy > gy + gh) continue;
            card(ctx, mods.get(i), cx, cy, cw, ch, mx, my);
        }
        if (mods.isEmpty()) ctx.drawCenteredTextWithShadow(textRenderer, tab == 6 ? "No favorites yet: press the heart on a mod" : "No mods found", gx + gw / 2, gy + 40, DIM);
        ctx.disableScissor();
    }

    private void card(DrawContext ctx, Module m, int cx, int cy, int cw, int ch, int mx, int my) {
        rr(ctx, cx, cy, cw, ch, CARD);
        if (mx >= cx && mx < cx + cw && my >= Math.max(cy, gy) && my < Math.min(cy + ch, gy + gh)) ctx.fill(cx + 2, cy, cx + cw - 2, cy + 1, Theme.accent());
        ctx.drawText(textRenderer, m.name, cx + 7, cy + 7, WHITE, false);
        if (m.isNew) {
            int nx = cx + 7 + textRenderer.getWidth(m.name) + 4;
            if (nx + 24 < cx + cw - 20) { ctx.fill(nx, cy + 6, nx + 22, cy + 16, 0xFF3FA34D); ctx.drawText(textRenderer, "NEW", nx + 3, cy + 7, 0xFF08210D, false); }
        }
        var ms = ctx.getMatrices();
        ms.push();
        ms.translate((float) (cx + cw / 2 - 16), (float) (cy + 24), 0f);
        ms.scale(2f, 2f, 1f);
        ctx.drawItem(new ItemStack(m.icon), 0, 0);
        ms.pop();
        heart(ctx, cx + cw - 15, cy + 7, m.favorite ? 0xFFE5486A : DIM);
        hits.add(new Hit(cx + cw - 18, cy + 4, 16, 14, "fav", m));
        int by = cy + ch - 22;
        rr(ctx, cx + 6, by, 20, 16, BAR);
        gear(ctx, cx + 12, by + 4, DIM, BAR);
        hits.add(new Hit(cx + 6, by, 20, 16, "gear", m));
        boolean lock = m.enabled && m.locked();
        rr(ctx, cx + 30, by, cw - 36, 16, m.enabled ? (lock ? 0xFF6B5B1E : Theme.accent()) : OFF);
        ctx.drawCenteredTextWithShadow(textRenderer, lock ? "Locked" : m.enabled ? "Enabled" : "Disabled", cx + 30 + (cw - 36) / 2, by + 4, m.enabled ? WHITE : DIM);
        hits.add(new Hit(cx + 30, by, cw - 36, 16, "toggle", m));
        hits.add(new Hit(cx, cy, cw, ch, "card", m));
    }

    @Override
    public boolean mouseClicked(double mx, double my, int b) {
        focus = false;
        MinecraftClient mc = MinecraftClient.getInstance();
        for (Hit h : new ArrayList<>(hits)) {
            if (!h.in(mx, my)) continue;
            String k = h.kind();
            if ((k.equals("fav") || k.equals("gear") || k.equals("toggle") || k.equals("card")) && (my < gy || my >= gy + gh)) continue;
            switch (k) {
                case "tab" -> { tab = (Integer) h.obj(); scroll = 0; }
                case "search" -> focus = true;
                case "fav" -> { Module m = (Module) h.obj(); m.favorite = !m.favorite; Config.save(); }
                case "toggle" -> { ((Module) h.obj()).toggle(); Config.save(); }
                case "gear" -> mc.setScreen(new ModSettingsScreen(this, (Module) h.obj()));
                case "card" -> { if (b == 1) mc.setScreen(new ModSettingsScreen(this, (Module) h.obj())); }
                case "editor" -> mc.setScreen(new HudEditorScreen());
                case "profile" -> {
                    if (b == 1) Config.create("perfil" + (Config.profiles().size() + 1));
                    else { List<String> l = Config.profiles(); Config.switchTo(l.get((l.indexOf(Config.profile) + 1) % l.size())); }
                }
                case "theme" -> { Theme.index = (Theme.index + 1) % Theme.NAMES.length; Config.save(); }
                case "auth" -> Authorized.addCurrent(mc);
                case "close" -> close();
                default -> {}
            }
            return true;
        }
        return super.mouseClicked(mx, my, b);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double h, double v) {
        scroll = Math.max(0, Math.min(maxScroll, scroll - (int) (v * 20)));
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (focus) {
            if (key == GLFW.GLFW_KEY_BACKSPACE && !query.isEmpty()) { query = query.substring(0, query.length() - 1); scroll = 0; }
            else if (key == GLFW.GLFW_KEY_ESCAPE || key == GLFW.GLFW_KEY_ENTER) focus = false;
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public boolean charTyped(char chr, int mods) {
        if (focus && chr >= 32 && query.length() < 24) { query += chr; scroll = 0; return true; }
        return super.charTyped(chr, mods);
    }

    @Override public void close() { Config.save(); super.close(); }
    @Override public boolean shouldPause() { return false; }
}
