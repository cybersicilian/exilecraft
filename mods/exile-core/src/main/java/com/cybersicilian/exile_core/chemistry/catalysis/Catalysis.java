package com.cybersicilian.exile_core.chemistry.catalysis;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Predicate;

/** One physical sample selects a process. Only feed, power and carrier are spent.
 * Independent of inventories so the production checks and the control plate use the same rules. */
record Catalysis(int act, Map<String, Route> routes) {
    static final int TANK = 16000, POWER = 2000000;

    enum Stop { SEALED, CATALYST, FEED, FULL, POWER, LIQUID, READY }

    record Route(String sample, String catalyst, String flag, String feed, int units,
                 int mb, int fe, int ticks, String fluid, int amount, String die, String formed) {
        Route {
            if ((die == null) != (formed == null) || die != null && (catalyst != null || fluid != null))
                throw new IllegalArgumentException("Invalid forming die for " + sample);
            if (sample == null || feed == null || units < 1 || units > 64 || mb < 1 || mb > TANK
                    || fe < 1 || fe > POWER || ticks < 1 || amount < 1 || amount > (fluid == null ? 64 : TANK))
                throw new IllegalArgumentException("Invalid catalytic batch for " + sample);
        }

        String output(String installed) {
            return die != null && die.equals(installed) ? formed : sample;
        }

        boolean unlocked(Predicate<String> hasFlag) {
            return flag == null || hasFlag.test(flag);
        }

        Stop check(Predicate<String> hasFlag, String installed, int available, boolean room, int energy, int liquid) {
            if (!unlocked(hasFlag)) return Stop.SEALED;
            if (catalyst != null && !catalyst.equals(installed)) return Stop.CATALYST;
            if (available < units) return Stop.FEED;
            if (!room) return Stop.FULL;
            if (energy < fe) return Stop.POWER;
            if (liquid < mb) return Stop.LIQUID;
            return Stop.READY;
        }
    }

    static Catalysis read(JsonObject spec) {
        int act = spec.get("act").getAsInt();
        if (act < 1) throw new IllegalArgumentException("Missing catalytic progression gate");
        Map<String, Route> routes = new LinkedHashMap<>();
        for (Route r : new Gson().fromJson(spec.get("routes"), Route[].class)) {
            if (routes.put(r.sample(), r) != null) throw new IllegalArgumentException("Duplicate sample " + r.sample());
        }
        return new Catalysis(act, Map.copyOf(routes));
    }

    boolean mayInstall(int reached, String sample, Predicate<String> hasFlag) {
        Route r = routes.get(sample);
        return reached >= act && r != null && r.unlocked(hasFlag);
    }
}
