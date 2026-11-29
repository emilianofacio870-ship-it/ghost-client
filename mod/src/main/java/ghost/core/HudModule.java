package ghost.core;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

public abstract class HudModule extends Module {
    public int x = 6, y = 6, w = 60, h = 12;
    public final Setting scale = add(Setting.number("Scale", 1.0, 0.5, 3.0));
    public final Setting color = add(Setting.color("Color", 0xFFFFFFFF));
    public final Setting bg = add(Setting.number("Background", 0.35, 0.0, 1.0));

    public HudModule(String name, String desc) { super(name, Category.HUD, desc); }

    public final void render(DrawContext ctx, MinecraftClient mc) {
        var m = ctx.getMatrices();
        m.push();
        m.translate((float) x, (float) y, 0f);
        m.scale(scale.f(), scale.f(), 1f);
        draw(ctx, mc);
        m.pop();
    }

    protected abstract void draw(DrawContext ctx, MinecraftClient mc);

    public int sw() { return Math.round(w * scale.f()); }
    public int sh() { return Math.round(h * scale.f()); }

    protected void box(DrawContext ctx, int bw, int bh) {
        this.w = bw; this.h = bh;
        int a = (int) (bg.num * 255);
        if (a > 0) ctx.fill(0, 0, bw, bh, a << 24);
    }
}
