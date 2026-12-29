package com.cybersicilian.exile_core.character;

import com.cybersicilian.exile.rules.character.TagGate;
import com.google.gson.JsonObject;
import java.util.Locale;

/** One rule per flaw. Gates use the same positive, alternative and absent terms as dialogue. */
record FlawTrigger(Action action, TagGate when, Cost cost) {
    enum Action { STEP, JUMP, HIT, HURT, KILL, PLACE, BREAK, USE, EAT, DRINK, SHOT, WAKE, READ }
    enum Cost { WIND, DARK, BLIND, SLOW, LAG, STAGGER, GUARD, WEAK, FATIGUE, MARK, ALARM, DRIFT, STUDY }

    FlawTrigger {
        if ((action == Action.READ) != (cost == Cost.STUDY)) throw new IllegalArgumentException("Invalid study trigger");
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
