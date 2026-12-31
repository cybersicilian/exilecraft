package com.cybersicilian.exile.rules.spellcraft;

import java.util.Set;
import static com.cybersicilian.exile.rules.spellcraft.Flight.*;
import static com.cybersicilian.exile.rules.spellcraft.Flight.Mod.*;
import static com.cybersicilian.exile.rules.spellcraft.FlightLook.*;

/** Examples use the same editor path, native glyph gates and ingredient bill as a hand-built flight. */
public enum FlightExample {
    DRAGONFLY("Dragonfly", "harm", "Emerald Wings", Form.SWARM, Set.of(HOMING, POISON),
            new FlightLook(Core.FEATHER, Trail.PETALS, Motion.SHIMMER, Impact.BLOOM,
                    Tint.GREEN, Tint.LIME, Gradient.FADE, Voice.WHISPER)),
    BLACK_SUN("Black Sun", "harm", "Implosion", Form.ORB, Set.of(DECELERATE, GRAVITY),
            new FlightLook(Core.EYE, Trail.SMOKE, Motion.PULSE, Impact.IMPLOSION,
                    Tint.BLACK, Tint.PURPLE, Gradient.FADE, Voice.HUM)),
    WINTERS_RETURN("Winter’s Return", "freeze", "Ice Crystal", Form.DISC, Set.of(PIERCE, BOOMERANG),
            new FlightLook(Core.CRYSTAL, Trail.STARDUST, Motion.SPIN, Impact.SHATTER,
                    Tint.LIGHT_BLUE, Tint.WHITE, Gradient.FADE, Voice.CHIME)),
    FIREWORKS("Fireworks", "firework", "Rainbow Sparks", Form.COMET, Set.of(FUSE, RING, FRAGMENT),
            new FlightLook(Core.STAR, Trail.SPARKS, Motion.FLICKER, Impact.BLOOM,
                    Tint.ORANGE, Tint.PINK, Gradient.RAINBOW, Voice.CRACKLE)),
    THUNDERLOOM("Thunderloom", "lightning", "Electric Ribbons", Form.BOLT, Set.of(HELIX, CHAIN),
            new FlightLook(Core.RUNE, Trail.LIGHTNING, Motion.DISTORT, Impact.SHOCKWAVE,
                    Tint.BLUE, Tint.CYAN, Gradient.FADE, Voice.THUNDER)),
    WILL_O_THE_WISP("Will-o’-the-Wisp", "ignite", "Ghostly Flame", Form.WISP, Set.of(SEEK_HOSTILE),
            new FlightLook(Core.FLAME, Trail.RIBBON, Motion.FLICKER, Impact.DISSOLVE,
                    Tint.CYAN, Tint.GREEN, Gradient.FADE, Voice.WHISPER));

    public final String title, effect, finish;
    public final Flight flight;
    FlightExample(String title, String effect, String finish, Form form, Set<Mod> mods, FlightLook look) {
        this.title = title; this.effect = effect; this.finish = finish;
        flight = new Flight(form, mods, look);
    }
}
