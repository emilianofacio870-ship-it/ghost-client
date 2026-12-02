package ghost.mixin;

import ghost.cosmetics.CosmeticsSync;
import ghost.cosmetics.GhostIds;
import net.minecraft.client.gui.hud.PlayerListHud;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import java.util.UUID;

@Mixin(PlayerListHud.class)
public class PlayerListHudMixin {
    // Un fantasma junto al nombre de los jugadores que usan Ghost Client (require = 0: si el método cambia, no rompe el juego)
    @Inject(method = "getPlayerName", at = @At("RETURN"), cancellable = true, require = 0)
    private void ghost$icon(PlayerListEntry entry, CallbackInfoReturnable<Text> cir) {
        UUID id = GhostIds.uuid(entry);
        if (id != null && CosmeticsSync.isGhostUser(id)) {
            Text icon = Text.literal("\uE000 ").setStyle(Style.EMPTY.withFont(Identifier.of("ghostclient", "ghost")));
            cir.setReturnValue(Text.empty().append(icon).append(cir.getReturnValue()));
        }
    }
}
