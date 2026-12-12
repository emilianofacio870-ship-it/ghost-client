package ghost.gui;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.screen.world.SelectWorldScreen;
import ghost.ui.ScreenHooks;
import java.util.ArrayList;
import java.util.List;

/** Menú principal de Ghost Client (estilo Feather). Las funciones de Minecraft se abren con sus pantallas originales. */
public class GhostTitleScreen extends GhostMenu {
    private final List<Btn> column = new ArrayList<>();
    private Btn exit, classic;

    public GhostTitleScreen() { super("Ghost Client"); }

    @Override protected void init() {
        btns.clear(); column.clear();
        column.add(add("Un jugador", false, () -> client.setScreen(new SelectWorldScreen(this))));
        column.add(add("Multijugador", false, () -> client.setScreen(new MultiplayerScreen(this))));
        column.add(add("Cosméticos", false, () -> client.setScreen(new ModMenuScreen())));
        column.add(add("Ghost Client Settings", false, () -> client.setScreen(new ModMenuScreen())));
        column.add(add("Opciones", false, () -> client.setScreen(new OptionsScreen(this, client.options))));
        column.add(add("TIENDA", true, () -> client.setScreen(new GhostInfoScreen(this, "Tienda de Ghost Client",
            "Aquí se mostrarán los cosméticos y artículos de Ghost Client.", "Todavía no hay compras: esta sección es solo de consulta.", "Los cosméticos se equipan desde el launcher, en Perfil."))));
        exit = add("SALIR DEL JUEGO", false, () -> client.scheduleStop());
        classic = add("Menú clásico", false, () -> { ScreenHooks.classic = true; client.setScreen(new net.minecraft.client.gui.screen.TitleScreen()); });
    }

    @Override public boolean shouldCloseOnEsc() { return false; }

    @Override public void render(DrawContext ctx, int mx, int my, float delta) {
        renderBackground(ctx, mx, my, delta);     // panorama de Minecraft con desenfoque ligero
        ctx.fill(0, 0, width, height, 0x66000000);
        int cx = width / 2, n = column.size();
        int bh = Math.max(18, Math.min(24, (height - 150) / (n + 1)));
        int top = Math.max(60, height / 2 - (n * (bh + 3)) / 2 + 20);
        drawLogo(ctx, cx, top - 52);
        layoutColumn(column, cx, top, 190, bh, 3);
        exit.w = 120; exit.h = 18; exit.x = cx - 60; exit.y = Math.min(height - 40, top + n * (bh + 3) + 12);
        classic.w = 70; classic.h = 14; classic.x = width - 76; classic.y = height - 20;
        for (Btn b : btns) if (b != classic) drawBtn(ctx, b, mx, my);
        drawBtn(ctx, classic, mx, my);
        String user = client.getSession().getUsername();
        int uw = textRenderer.getWidth(user) + 16;
        ctx.fill(width - uw - 8, 8, width - 8, 26, BTN_BG); ctx.fill(width - uw - 8, 8, width - uw - 6, 26, ghost.core.Theme.accent());
        ctx.drawText(textRenderer, user, width - uw + 2, 14, WHITE, false);
        ctx.drawText(textRenderer, versions(), 8, height - 14, DIM, false);
    }
}
