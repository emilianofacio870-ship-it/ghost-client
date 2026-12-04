package ghost.chat;

import ghost.core.ModuleManager;
import ghost.modules.AntiGg;
import ghost.modules.AutoGg;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.MinecraftClient;
import java.util.regex.Pattern;

public class ChatHooks {
    private static final Pattern GG = Pattern.compile("(?i)(^|[: \\]])\\s*(gg|good game|gf|good fight|ggwp)[!. ]*$");
    private static long lastSent;

    public static void init() {
        ClientReceiveMessageEvents.ALLOW_GAME.register((msg, overlay) -> {
            if (overlay) return true;
            var m = ModuleManager.find("Anti GG");
            return !(m instanceof AntiGg && m.enabled && GG.matcher(msg.getString().trim()).find());
        });
        ClientReceiveMessageEvents.GAME.register((msg, overlay) -> { if (!overlay) autoGg(msg.getString()); });
    }

    private static void autoGg(String text) {
        var m = ModuleManager.find("Auto GG");
        if (!(m instanceof AutoGg g) || !g.enabled) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.getNetworkHandler() == null) return;
        var info = mc.getCurrentServerEntry();
        if (g.onlyHypixel.on && (info == null || !info.address.toLowerCase().contains("hypixel"))) return;
        boolean hit = false;
        for (String p : g.triggers.text.split("\\|")) if (!p.isBlank() && text.contains(p.trim())) { hit = true; break; }
        long now = System.currentTimeMillis();
        if (!hit || now - lastSent < 20000) return;                      // como mucho una vez cada 20 s
        lastSent = now;
        String msg = g.message.text.trim();
        if (msg.isEmpty() || msg.startsWith("/")) return;
        long delay = (long) (g.delay.num * 1000);
        Thread t = new Thread(() -> {
            try { Thread.sleep(delay); } catch (InterruptedException e) { return; }
            mc.execute(() -> { if (mc.getNetworkHandler() != null) mc.getNetworkHandler().sendChatMessage(msg); });
        }, "ghost-autogg");
        t.setDaemon(true);
        t.start();
    }
}
