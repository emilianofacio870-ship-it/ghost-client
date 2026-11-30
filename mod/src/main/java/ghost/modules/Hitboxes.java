package ghost.modules;

import ghost.core.Module;
import ghost.core.Setting;

/** Hitboxes solo visuales (se dibujan en ghost.render.WorldRender). No afectan al juego. */
public class Hitboxes extends Module {
    public final Setting players = bool("Players", true);
    public final Setting hostile = bool("Hostile mobs", true);
    public final Setting passive = bool("Other living entities", true);
    public final Setting items = bool("Dropped items", false);
    public final Setting projectiles = bool("Projectiles", true);
    public final Setting lineColor = color("Outline color", 0xFFFFFFFF);
    public final Setting lineAlpha = num("Outline opacity", 1.0, 0.1, 1.0);
    public final Setting passes = num("Line thickness", 1, 1, 4, 1);
    public final Setting expand = num("Outline size (expand)", 0.0, 0.0, 0.3);
    public final Setting fill = bool("Fill", false);
    public final Setting fillColor = color("Fill color", 0xFF8B5CF6);
    public final Setting fillAlpha = num("Fill opacity", 0.15, 0.02, 0.8);
    public final Setting eyeLine = bool("Look direction line", true);
    public final Setting range = num("Max distance", 32, 4, 128, 1);

    public Hitboxes() { super("Hitboxes", Category.VISUALS, "Muestra las hitboxes (solo visual)"); }
}
