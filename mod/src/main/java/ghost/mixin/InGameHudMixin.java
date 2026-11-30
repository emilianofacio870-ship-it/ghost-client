package ghost.mixin;

import ghost.hud.CrosshairHud;
import net.minecraft.client.gui.hud.InGameHud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(InGameHud.class)
public class InGameHudMixin {
    // require = 0: si el método cambia de nombre en otra versión, no rompe el juego (solo no oculta la mira original)
    @Inject(method = "renderCrosshair", at = @At("HEAD"), cancellable = true, require = 0)
    private void ghost$hideCrosshair(CallbackInfo ci) {
        if (CrosshairHud.hidesVanilla()) ci.cancel();
    }
}
