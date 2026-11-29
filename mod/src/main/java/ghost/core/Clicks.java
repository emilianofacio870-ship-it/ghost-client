package ghost.core;

import net.minecraft.client.MinecraftClient;
import org.lwjgl.glfw.GLFW;
import java.util.ArrayDeque;
import java.util.Deque;

public class Clicks {
    private static final Deque<Long> L = new ArrayDeque<>(), R = new ArrayDeque<>();
    private static boolean ld, rd;

    public static void poll(MinecraftClient mc) {
        long h = mc.getWindow().getHandle(), now = System.currentTimeMillis();
        boolean a = GLFW.glfwGetMouseButton(h, GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
        boolean b = GLFW.glfwGetMouseButton(h, GLFW.GLFW_MOUSE_BUTTON_RIGHT) == GLFW.GLFW_PRESS;
        if (a && !ld) L.add(now);
        if (b && !rd) R.add(now);
        ld = a; rd = b;
    }
    private static int count(Deque<Long> d) {
        long now = System.currentTimeMillis();
        while (!d.isEmpty() && now - d.peekFirst() > 1000) d.pollFirst();
        return d.size();
    }
    public static int left() { return count(L); }
    public static int right() { return count(R); }
}
