package ghost.modules;

import ghost.core.Module;
import ghost.core.Setting;
import ghost.cosmetics.LocalCosmetics;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerModelPart;

/** Ajustes globales de los cosméticos (los diseños se eligen en el launcher > Perfil). */
public class Cosmetics extends Module {
    public static Cosmetics INSTANCE;
    public final Setting showMine = bool("Show my cosmetics", true);
    public final Setting showOthers = bool("Show other Ghost Client players' cosmetics", true);
    public final Setting sync = bool("Sync with Ghost server", true);
    public final Setting firstPerson = bool("Show cape in first person", false);
    public final Setting maxDist = num("Max distance", 48, 8, 96, 1);
    public final Setting models = bool("3D models (off = classic look)", true);
    public final Setting capes = bool("Capes", true);
    public final Setting masks = bool("Masks", true);
    public final Setting head = bool("Head items", true);
    public final Setting wings = bool("Wings", true);
    public final Setting back = bool("Back items", true);
    public final Setting auras = bool("Auras", true);
    public final Setting particles = bool("Particles", true);
    public final Setting pets = bool("Pets", true);
    public final Setting quality = sel("Quality", 1, "Low", "Medium", "High");
    public final Setting hideVanilla = bool("Hide vanilla cape when a Ghost cape is equipped", true);
    private boolean vanillaHidden, vanillaWas;

    public Cosmetics() {
        super("Cosmetics", Category.VISUALS, "Capas, máscaras, coronas, alas, auras y mascotas");
        INSTANCE = this;
        enabled = true;
    }

    /** Si llevas una capa Ghost, se oculta la capa oficial (se restaura al quitarla o al cerrar el juego). */
    @Override public void onTickAlways(MinecraftClient mc) {
        if (mc.player == null) return;
        boolean want = enabled && hideVanilla.on && showMine.on && capes.on && LocalCosmetics.mine.slots.containsKey("cape");
        if (want && !vanillaHidden) {
            vanillaWas = mc.options.isPlayerModelPartEnabled(PlayerModelPart.CAPE);
            if (vanillaWas) mc.options.setPlayerModelPart(PlayerModelPart.CAPE, false);
            vanillaHidden = true;
        } else if (!want && vanillaHidden) restoreVanillaCape(mc);
    }

    public void restoreVanillaCape(MinecraftClient mc) {
        if (!vanillaHidden) return;
        if (vanillaWas && mc != null && mc.options != null) mc.options.setPlayerModelPart(PlayerModelPart.CAPE, true);
        vanillaHidden = false;
    }

    public boolean allows(String cat) {
        return switch (cat) {
            case "cape" -> capes.on; case "mask" -> masks.on; case "head" -> head.on; case "wings" -> wings.on;
            case "back" -> back.on; case "aura" -> auras.on; case "particles" -> particles.on; case "pet" -> pets.on;
            default -> false;
        };
    }
}
