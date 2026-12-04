package ghost.modules;

import ghost.core.Module;
import ghost.core.Setting;

/** Envía "gg" al terminar una partida en Hypixel (por defecto solo allí). Las frases de fin de partida son editables. */
public class AutoGg extends Module {
    public final Setting message = txt("Message", "gg");
    public final Setting delay = num("Delay (seconds)", 1.5, 1.0, 5.0);
    public final Setting onlyHypixel = bool("Only on Hypixel", true);
    public final Setting triggers = txt("End-of-game phrases (separated by |)", "1st Killer -|1st Place -|Winner -|Winners -|Reward Summary");

    public AutoGg() { super("Auto GG", Category.EXTRAS, "Dice gg al terminar la partida (Hypixel)"); }
}
