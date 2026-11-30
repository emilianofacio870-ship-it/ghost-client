package ghost.hud;

import ghost.core.Clicks;
import ghost.core.HudModule;
import ghost.core.Setting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

public class Keystrokes extends HudModule {
    private final Setting mouse = bool("Show mouse buttons", true);
    private final Setting cps = bool("Show CPS on buttons", true);
    private final Setting pressed = color("Pressed color", 0xFF8B5CF6);
    private final Setting space = bool("Show space bar", false);

    public Keystrokes() { super("Keystrokes", "Muestra las teclas WASD y los clics"); }

    @Override
    protected void draw(DrawContext ctx, MinecraftClient mc) {
        int hh = 48 + (mouse.on ? 24 : 0) + (space.on ? 14 : 0);
        w = 70; h = hh;
        key(ctx, mc, 24, 0, 22, 22, "W", mc.options.forwardKey.isPressed());
        key(ctx, mc, 0, 24, 22, 22, "A", mc.options.leftKey.isPressed());
        key(ctx, mc, 24, 24, 22, 22, "S", mc.options.backKey.isPressed());
        key(ctx, mc, 48, 24, 22, 22, "D", mc.options.rightKey.isPressed());
        int y = 48;
        if (mouse.on) {
            key(ctx, mc, 0, y, 34, 22, cps.on ? "L " + Clicks.left() : "L", mc.options.attackKey.isPressed());
            key(ctx, mc, 36, y, 34, 22, cps.on ? "R " + Clicks.right() : "R", mc.options.useKey.isPressed());
            y += 24;
        }
        if (space.on) key(ctx, mc, 0, y, 70, 12, "SPACE", mc.options.jumpKey.isPressed());
    }

    private void key(DrawContext ctx, MinecraftClient mc, int x, int y, int bw, int bh, String label, boolean down) {
        int a = (int) (bg.num * 255);
        ctx.fill(x, y, x + bw, y + bh, down ? pressed.color : ((Math.max(0x30, a) << 24) | (bgColor.color & 0xFFFFFF)));
        int ty = y + (bh - 8) / 2;
        ctx.drawText(mc.textRenderer, label, x + (bw - mc.textRenderer.getWidth(label)) / 2, ty, color.color, shadow.on);
    }
}
