package ghost.hud;

import ghost.core.Clicks;
import ghost.core.HudModule;
import ghost.core.Theme;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

public class Keystrokes extends HudModule {
    public Keystrokes() { super("Keystrokes", "Muestra las teclas WASD y clics"); }

    @Override
    protected void draw(DrawContext ctx, MinecraftClient mc) {
        w = 70; h = 70;
        key(ctx, mc, 24, 0, 22, "W", mc.options.forwardKey.isPressed());
        key(ctx, mc, 0, 24, 22, "A", mc.options.leftKey.isPressed());
        key(ctx, mc, 24, 24, 22, "S", mc.options.backKey.isPressed());
        key(ctx, mc, 48, 24, 22, "D", mc.options.rightKey.isPressed());
        key(ctx, mc, 0, 48, 34, "L " + Clicks.left(), mc.options.attackKey.isPressed());
        key(ctx, mc, 36, 48, 34, "R " + Clicks.right(), mc.options.useKey.isPressed());
    }

    private void key(DrawContext ctx, MinecraftClient mc, int x, int y, int bw, String label, boolean down) {
        ctx.fill(x, y, x + bw, y + 22, down ? Theme.accent() : 0x99000000);
        ctx.drawCenteredTextWithShadow(mc.textRenderer, label, x + bw / 2, y + 7, color.color);
    }
}
