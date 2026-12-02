package ghost.modules;

import ghost.core.Module;
import ghost.core.Setting;

/** Ajustes globales de los cosméticos (los diseños se eligen en el launcher > Perfil). */
public class Cosmetics extends Module {
    public static Cosmetics INSTANCE;
    public final Setting showMine = bool("Show my cosmetics", true);
    public final Setting showOthers = bool("Show other Ghost Client players' cosmetics", true);
    public final Setting sync = bool("Sync with Ghost server", true);
    public final Setting firstPerson = bool("Show cape in first person", false);
    public final Setting maxDist = num("Max distance", 48, 8, 96, 1);
    public final Setting capes = bool("Capes", true);
    public final Setting masks = bool("Masks", true);
    public final Setting head = bool("Head items", true);
    public final Setting wings = bool("Wings", true);
    public final Setting back = bool("Back items", true);
    public final Setting auras = bool("Auras", true);
    public final Setting particles = bool("Particles", true);
    public final Setting pets = bool("Pets", true);
    public final Setting quality = sel("Quality", 1, "Low", "Medium", "High");

    public Cosmetics() {
        super("Cosmetics", Category.VISUALS, "Capas, máscaras, coronas, alas, auras y mascotas");
        INSTANCE = this;
        enabled = true;
    }

    public boolean allows(String cat) {
        return switch (cat) {
            case "cape" -> capes.on; case "mask" -> masks.on; case "head" -> head.on; case "wings" -> wings.on;
            case "back" -> back.on; case "aura" -> auras.on; case "particles" -> particles.on; case "pet" -> pets.on;
            default -> false;
        };
    }
}
