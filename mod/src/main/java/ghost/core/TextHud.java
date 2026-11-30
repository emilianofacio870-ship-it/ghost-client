package ghost.core;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import java.util.List;
import java.util.function.Function;

public class TextHud extends HudModule {
    public interface Lines { List<String> get(MinecraftClient mc, TextHud self); }

    private final Lines lines;
    public Function<TextHud, Integer> colorFn;
    public final Setting align = sel("Alignment", 0, "Left", "Center", "Right");

    public TextHud(String name, String desc, Lines lines) { super(name, desc); this.lines = lines; }

    @Override
    protected void draw(DrawContext ctx, MinecraftClient mc) {
        List<String> ls = lines.get(mc, this);
        int tw = 0;
        for (String s : ls) tw = Math.max(tw, mc.textRenderer.getWidth(s));
        int W = Math.max(40, tw + 8), H = Math.max(14, ls.size() * 10 + 4);
        if (ls.isEmpty()) { w = W; h = H; return; }
        box(ctx, W, H);
        int col = color.color;
        if (colorFn != null) { Integer c = colorFn.apply(this); if (c != null) col = c; }
        int yy = 3;
        for (String s : ls) {
            int sw = mc.textRenderer.getWidth(s);
            int xx = align.idx == 1 ? (W - sw) / 2 : align.idx == 2 ? W - 4 - sw : 4;
            text(ctx, mc, s, xx, yy, col);
            yy += 10;
        }
    }
}
