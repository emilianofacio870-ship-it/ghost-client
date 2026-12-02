package ghost.cosmetics;

import net.minecraft.client.network.PlayerListEntry;
import java.util.UUID;

/** Obtiene el UUID de una entrada de la lista Tab sin depender de la versión de authlib (por reflexión). */
public class GhostIds {
    public static UUID uuid(PlayerListEntry e) {
        try {
            Object p = e.getProfile();
            for (String n : new String[]{"getId", "id"}) {
                try { return (UUID) p.getClass().getMethod(n).invoke(p); } catch (NoSuchMethodException ignored) {}
            }
        } catch (Exception ignored) {}
        return null;
    }
}
