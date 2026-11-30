package ghost.hud;

import ghost.core.Clicks;
import ghost.core.HudModule;
import ghost.core.Setting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

public class CpsHud extends HudModule {
    private final Setting mode = sel("Mode", 0, "Both", "Left only", "Right only");
    private final Setting leftColor = color("Left color", 0xFFFFFFFF);
    private final Setting rightColor = color("Right color", 0xFFA78BFA);
    private final Setting label = bool("Show CPS label", true);

    public CpsHud() { super("CPS", "Clics por segundo (izquierdo y derecho)"); }

    @Override
    protected void draw(DrawContext ctx, MinecraftClient mc) {
        String pre = label.on ? "CPS " : "";
        String l = String.valueOf(Clicks.left()), r = String.valueOf(Clicks.right()), sep = " | ";
        int tr = mc.textRenderer.getWidth(pre), tl = mc.textRenderer.getWidth(l), ts = mc.textRenderer.getWidth(sep), trr = mc.textRenderer.getWidth(r);
        int total;
        if (mode.idx == 0) total = tr + tl + ts + trr; else total = tr + (mode.idx == 1 ? tl : trr);
        box(ctx, Math.max(36, total + 8), 14);
        int x0 = 4;
        if (!pre.isEmpty()) { text(ctx, mc, pre, x0, 3, color.color); x0 += tr; }
        if (mode.idx != 2) { text(ctx, mc, l, x0, 3, leftColor.color); x0 += tl; }
        if (mode.idx == 0) { text(ctx, mc, sep, x0, 3, color.color); x0 += ts; }
        if (mode.idx != 1) text(ctx, mc, r, x0, 3, rightColor.color);
    }
}
