package ghost.modules;

import ghost.core.Module;
import ghost.core.Setting;
import net.minecraft.client.MinecraftClient;

/** Envía un mensaje de chat guardado al pulsar la tecla del módulo (una pulsación = un mensaje). */
public class AutoText extends Module {
    private final Setting which = sel("Message to send", 0, "Message 1", "Message 2", "Message 3");
    private final Setting m1 = txt("Message 1", "gg");
    private final Setting m2 = txt("Message 2", "Good luck, have fun!");
    private final Setting m3 = txt("Message 3", "/lobby");
    private long last;

    public AutoText() { super("Auto Text", Category.EXTRAS, "Envía un mensaje guardado con una tecla (asigna la tecla en el engranaje)"); }

    @Override public boolean isAction() { return true; }

    @Override public void onKeyPress(MinecraftClient mc) {
        long now = System.currentTimeMillis();
        if (mc.player == null || mc.getNetworkHandler() == null || now - last < 1000) return;   // máximo 1 mensaje por segundo
        String msg = (which.idx == 0 ? m1 : which.idx == 1 ? m2 : m3).text.trim();
        if (msg.isEmpty()) return;
        last = now;
        if (msg.startsWith("/")) mc.getNetworkHandler().sendChatCommand(msg.substring(1)); else mc.getNetworkHandler().sendChatMessage(msg);
    }
}
