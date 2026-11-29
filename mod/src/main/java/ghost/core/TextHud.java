package ghost.core;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import java.util.List;
import java.util.function.Function;

public class TextHud extends HudModule {
    private final Function<MinecraftClient, List<String>> lines;

    public TextHud(String name, String desc, Function<MinecraftClient, List<String>> lines) {
        super(name, desc);
        this.lines = lines;
    }

    @Override
    protected void draw(DrawContext ctx, MinecraftClient mc) {
        List<String> ls = lines.apply(mc);
        int tw = 0;
        for (String s : ls) tw = Math.max(tw, mc.textRenderer.getWidth(s));
        int W = Math.max(40, tw + 8), H = Math.max(14, ls.size() * 10 + 4);
        if (ls.isEmpty()) { w = W; h = H; return; }
        box(ctx, W, H);
        int yy = 3;
        for (String s : ls) { ctx.drawTextWithShadow(mc.textRenderer, s, 4, yy, color.color); yy += 10; }
    }
}
