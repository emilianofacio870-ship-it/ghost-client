package ghost.modules;

import ghost.core.Compat;
import ghost.core.Module;
import ghost.core.Setting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.Perspective;

/** Cambia la cámara automáticamente al planear con elytra y la devuelve al terminar. */
public class AutoPerspective extends Module {
    private final Setting view = sel("While gliding", 0, "Third person (back)", "Third person (front)");
    private Perspective before;

    public AutoPerspective() { super("Auto Perspective", Category.EXTRAS, "Cambia la cámara sola al planear con elytra"); }

    @Override public void onTick(MinecraftClient mc) {
        boolean g = Compat.gliding(mc.player);
        if (g && before == null) { before = mc.options.getPerspective(); mc.options.setPerspective(view.idx == 0 ? Perspective.THIRD_PERSON_BACK : Perspective.THIRD_PERSON_FRONT); }
        else if (!g && before != null) { mc.options.setPerspective(before); before = null; }
    }
    @Override public void onDisable() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (before != null && mc != null) { mc.options.setPerspective(before); before = null; }
    }
}
