package ghost.modules;

import ghost.core.Module;
import ghost.core.Setting;

/** Capa fantasma animada en 3D con física (se dibuja en ghost.render.WorldRender). */
public class GhostCape extends Module {
    public static GhostCape INSTANCE;
    public final Setting size = num("Size", 1.0, 0.6, 1.5);
    public final Setting opacity = num("Opacity", 1.0, 0.2, 1.0);
    public final Setting brightness = num("Brightness", 1.0, 0.4, 1.3);
    public final Setting animSpeed = num("Animation speed", 1.0, 0.2, 3.0);
    public final Setting physics = num("Physics strength", 1.0, 0.0, 2.0);
    public final Setting animated = bool("Animated frames", true);
    public final Setting firstPerson = bool("Show in first person", false);

    public GhostCape() {
        super("Ghost Cape", Category.VISUALS, "Capa fantasma animada con física");
        INSTANCE = this;
        enabled = true;
    }
}
