package ghost.modules;

import ghost.core.Module;
import net.minecraft.client.MinecraftClient;

/** Activa o desactiva los subtítulos de sonido de Minecraft con un interruptor. */
public class Subtitles extends Module {
    public Subtitles() { super("Subtitles", Category.EXTRAS, "Muestra subtítulos de los sonidos (ayuda a ubicar ruidos)"); }
    @Override public void onEnable() { MinecraftClient.getInstance().options.getShowSubtitles().setValue(true); }
    @Override public void onDisable() { MinecraftClient.getInstance().options.getShowSubtitles().setValue(false); }
}
