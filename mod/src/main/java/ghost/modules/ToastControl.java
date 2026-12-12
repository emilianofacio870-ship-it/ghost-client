package ghost.modules;

import ghost.core.Module;
import net.minecraft.client.MinecraftClient;

/** Oculta las notificaciones emergentes (logros, recetas, tutoriales). */
public class ToastControl extends Module {
    public ToastControl() { super("Toast Control", Category.EXTRAS, "Oculta las notificaciones emergentes de logros y recetas"); }
    @Override public void onTick(MinecraftClient mc) { mc.getToastManager().clear(); }
}
