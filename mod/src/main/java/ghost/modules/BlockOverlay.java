package ghost.modules;

import ghost.core.Module;
import ghost.core.Setting;

/** Contorno y relleno del bloque que miras (se dibuja en ghost.render.WorldRender). */
public class BlockOverlay extends Module {
    public final Setting lineColor = color("Outline color", 0xFF8B5CF6);
    public final Setting lineAlpha = num("Outline opacity", 1.0, 0.1, 1.0);
    public final Setting passes = num("Line thickness", 2, 1, 4, 1);
    public final Setting fill = bool("Fill", true);
    public final Setting fillColor = color("Fill color", 0xFF8B5CF6);
    public final Setting fillAlpha = num("Fill opacity", 0.18, 0.02, 0.8);
    public final Setting pulse = bool("Pulse animation", false);

    public BlockOverlay() { super("Block Overlay", Category.VISUALS, "Resalta el bloque al que apuntas"); }
}
