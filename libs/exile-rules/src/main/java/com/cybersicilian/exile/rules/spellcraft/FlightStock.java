package com.cybersicilian.exile.rules.spellcraft;

import com.cybersicilian.exile.rules.station.Bill;
import java.util.*;

/** Each non-default choice needs one ordinary item. Dye slots are independent even if identical. */
public final class FlightStock {
    private FlightStock() {}
    public static List<String> bill(Flight before, Flight draft) {
        var items = new ArrayList<String>();
        for (var part : draft.look().due(before.look())) items.add("minecraft:" + item(part));
        if (draft.has(Flight.Mod.POISON) && !before.has(Flight.Mod.POISON)) items.add("minecraft:spider_eye");
        return List.copyOf(items);
    }

    private static String item(Enum<?> part) {
        return switch (part) {
            case FlightLook.Core c -> switch (c) {
                case CRYSTAL -> "amethyst_shard";
                case FLAME -> "blaze_powder";
                case SKULL -> "bone";
                case STAR -> "glowstone_dust";
                case EYE -> "ender_pearl";
                case RUNE -> "lapis_lazuli";
                case FEATHER -> "feather";
                default -> throw new IllegalArgumentException();
            };
            case FlightLook.Trail t -> switch (t) {
                case SPARKS -> "gunpowder";
                case SMOKE -> "charcoal";
                case RIBBON -> "string";
                case LIGHTNING -> "copper_ingot";
                case PETALS -> "pink_petals";
                case STARDUST -> "glowstone_dust";
                default -> throw new IllegalArgumentException();
            };
            case FlightLook.Motion m -> switch (m) {
                case SPIN -> "iron_nugget";
                case PULSE -> "redstone";
                case FLICKER -> "flint";
                case SHIMMER -> "glow_ink_sac";
                case DISTORT -> "slime_ball";
                default -> throw new IllegalArgumentException();
            };
            case FlightLook.Impact i -> switch (i) {
                case SHOCKWAVE -> "quartz";
                case SHATTER -> "glass";
                case BLOOM -> "poppy";
                case IMPLOSION -> "ink_sac";
                case DISSOLVE -> "sugar";
                default -> throw new IllegalArgumentException();
            };
            case FlightLook.Tint t -> t.name().toLowerCase(Locale.ROOT) + "_dye";
            case FlightLook.Gradient g -> g == FlightLook.Gradient.FADE ? "honeycomb" : "prismarine_crystals";
            case FlightLook.Voice v -> switch (v) {
                case WHISPER -> "paper";
                case CRACKLE -> "fire_charge";
                case CHIME -> "amethyst_shard";
                case THUNDER -> "lightning_rod";
                case HUM -> "echo_shard";
                default -> throw new IllegalArgumentException();
            };
            default -> throw new IllegalArgumentException("Unknown finish");
        };
    }

    /** Null means no complete payment. Neither the draft nor this calculation mutates inventory. */
    public static int[] pick(List<String> bill, int[] amounts, List<String> ids) {
        if (ids.size()!=amounts.length) throw new IllegalArgumentException();
        return Bill.pick(bill.size(), amounts, (unit,slot) -> bill.get(unit).equals(ids.get(slot)));
    }
}
