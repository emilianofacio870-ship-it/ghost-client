package ghost.modules;

import ghost.core.Module;
import ghost.core.Setting;
import net.minecraft.client.MinecraftClient;

/** Cambia el clima que VES (solo visual en tu pantalla; no cambia el del servidor). */
public class WeatherChanger extends Module {
    private final Setting weather = sel("Weather", 0, "Clear", "Rain", "Thunder");

    public WeatherChanger() { super("Weather Changer", Category.VISUALS, "Cambia el clima en tu pantalla (solo visual)"); }

    @Override public void onTick(MinecraftClient mc) {
        if (mc.world == null) return;
        mc.world.setRainGradient(weather.idx >= 1 ? 1f : 0f);
        mc.world.setThunderGradient(weather.idx == 2 ? 1f : 0f);
    }
}
