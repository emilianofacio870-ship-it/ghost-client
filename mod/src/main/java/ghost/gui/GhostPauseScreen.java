package ghost.gui;

import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.GameMenuScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.text.Text;
import ghost.ui.ScreenHooks;
import java.util.ArrayList;
import java.util.List;

/** Menú de pausa (ESC) de Ghost Client. Desconectar usa el botón ORIGINAL de Minecraft, así funciona igual en un mundo o en un servidor. */
public class GhostPauseScreen extends GhostMenu {
    private final List<Btn> column = new ArrayList<>(), row = new ArrayList<>();

    public GhostPauseScreen() { super("Pausa"); }

    @Override protected void init() {
        btns.clear(); column.clear(); row.clear();
        column.add(add("Volver al juego", false, this::close));
        column.add(add("Ghost Client Settings", false, () -> client.setScreen(new ModMenuScreen())));
        column.add(add("TIENDA", true, () -> client.setScreen(new GhostInfoScreen(this, "Tienda de Ghost Client",
            "Aquí se mostrarán los cosméticos y artículos de Ghost Client.", "Todavía no hay compras: esta sección es solo de consulta.", "Los cosméticos se equipan desde el launcher, en Perfil."))));
        column.add(add("Opciones", false, () -> client.setScreen(new OptionsScreen(this, client.options))));
        column.add(add(client.isInSingleplayer() ? "Guardar y salir" : "Desconectar", false, this::disconnect));
        row.add(add("Mods", false, () -> client.setScreen(new ModMenuScreen())));
        row.add(add("Cosméticos", false, () -> client.setScreen(new ModMenuScreen())));
        row.add(add("Editor de HUD", false, () -> client.setScreen(new HudEditorScreen())));
        row.add(add("Menú clásico", false, () -> { ScreenHooks.classic = true; client.setScreen(new GameMenuScreen(true)); }));
    }

    /** Busca y pulsa el botón original de desconexión de Minecraft (mundo: "menu.returnToMenu", servidor: "menu.disconnect"). */
    private void disconnect() {
        GameMenuScreen vanilla = new GameMenuScreen(true);
        vanilla.init(client, width, height);
        String a = Text.translatable("menu.disconnect").getString(), b = Text.translatable("menu.returnToMenu").getString();
        for (ClickableWidget w : Screens.getButtons(vanilla)) {
            if (w instanceof ButtonWidget bw) {
                String m = bw.getMessage().getString();
                if (m.equals(a) || m.equals(b)) { bw.onPress(); return; }
            }
        }
    }

    @Override public boolean shouldPause() { return true; }

    @Override public void render(DrawContext ctx, int mx, int my, float delta) {
        renderBackground(ctx, mx, my, delta);
        ctx.fill(0, 0, width, height, 0x55000000);
        int cx = width / 2, n = column.size();
        int bh = Math.max(18, Math.min(24, (height - 150) / (n + 1)));
        int top = Math.max(64, height / 2 - (n * (bh + 3)) / 2 + 18);
        drawLogo(ctx, cx, top - 52);
        layoutColumn(column, cx, top, 200, bh, 3);
        int rw = Math.min(90, (width - 24) / row.size() - 4), rx = cx - (row.size() * (rw + 4) - 4) / 2;
        for (Btn b : row) { b.x = rx; b.y = height - 28; b.w = rw; b.h = 16; rx += rw + 4; }
        for (Btn b : btns) drawBtn(ctx, b, mx, my);
        ctx.drawCenteredTextWithShadow(textRenderer, versions(), cx, height - 44, DIM);
    }
}
