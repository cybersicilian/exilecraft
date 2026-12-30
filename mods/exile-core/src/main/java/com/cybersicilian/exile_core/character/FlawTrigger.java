package com.cybersicilian.exile_core.character;

import com.cybersicilian.exile.rules.character.TagGate;
import com.google.gson.JsonObject;
import java.util.Locale;

/** One rule per flaw. Gates use the same positive, alternative and absent terms as dialogue. */
record FlawTrigger(Action action, TagGate when, Cost cost) {
    enum Action { STEP, JUMP, HIT, HURT, KILL, PLACE, BREAK, USE, EAT, DRINK, SHOT, WAKE, READ }
    enum Cost { WIND, DARK, BLIND, SLOW, LAG, STAGGER, GUARD, WEAK, FATIGUE, MARK, ALARM, DRIFT, STUDY,
        STRAIN, RATIONS, REACH, MISSTEP, RELOAD }

    FlawTrigger {
        if ((action == Action.READ) != (cost == Cost.STUDY)) throw new IllegalArgumentException("Invalid study trigger");
        if (cost == Cost.RELOAD && action != Action.SHOT) throw new IllegalArgumentException("No launcher");
    }

    // A poor night's sleep should still matter once the sleeper has left the house.
    int lastingTicks() {
        return switch (action) {
            case WAKE -> 1200;
            case EAT, DRINK -> 600;
            default -> 120;
        };
    }

    int calories() {
        return switch (action) {
            case WAKE -> 80;
            case EAT, DRINK -> 40;
            default -> 12;
        };
    }

    static boolean fires(boolean ammo, boolean crossbow, int charge) {
        // NeoForge gives a loaded crossbow one tick. A bow needs three to actually shoot.
        return ammo && charge >= (crossbow ? 1 : 3);
    }

    boolean matches(Action event, java.util.function.Predicate<String> present) {
        return event == action && when.matches(present);
    }

    static FlawTrigger read(JsonObject data) {
        return new FlawTrigger(Action.valueOf(data.get("on").getAsString().toUpperCase(Locale.ROOT)),
                TagGate.parse(data.get("when").getAsString()),
                Cost.valueOf(data.get("cost").getAsString().toUpperCase(Locale.ROOT)));
    }
}
