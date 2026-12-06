package com.cybersicilian.exile_core.company;

import com.cybersicilian.exile.rules.company.Company;
import com.cybersicilian.exile.rules.company.RubberBand;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * {@code <world>/serverconfig/exile_core-companies-server.toml}: the server's say over parties, houses and the rubber
 * band (docs/companies.md § Settings). Read with defaults before the config loads (the rules' own defaults).
 */
public final class CompanyConfig {
    private static final ModConfigSpec.IntValue PARTY_SIZE, SHARE_RANGE;
    private static final ModConfigSpec.BooleanValue BAND_ON;
    private static final ModConfigSpec.DoubleValue BAND_LEAD, BAND_PAYBACK;
    private static final ModConfigSpec.IntValue BAND_MIN_LEAD;
    private static final ModConfigSpec SPEC;

    /** How near a party member must be to share a kill's XP and to show on the compass bar's edge. */
    public static final int DEFAULT_SHARE_RANGE = 48;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.push("party");
        PARTY_SIZE = b.comment("The most characters in one party.")
                .defineInRange("size", Company.DEFAULT_PARTY_SIZE, 2, 32);
        SHARE_RANGE = b.comment("Blocks within which party members share the XP of a kill.")
                .defineInRange("shareRange", DEFAULT_SHARE_RANGE, 8, 256);
        b.pop();
        b.push("rubberBand");
        BAND_ON = b.comment("Hold a party member who gets too far ahead of the party's average character level: skill XP",
                        "they earn past that goes into a cache for that skill, and pays back faster once there is room.")
                .define("on", RubberBand.Settings.DEFAULTS.on());
        BAND_LEAD = b.comment("How far past the party's average level a member may go, as a share of it (0.25 = 25%).")
                .defineInRange("lead", RubberBand.Settings.DEFAULTS.lead(), 0.0, 10.0);
        BAND_MIN_LEAD = b.comment("Levels of lead always allowed, so a young party is not held at level 2.")
                .defineInRange("minLead", RubberBand.Settings.DEFAULTS.minLead(), 0, 999);
        BAND_PAYBACK = b.comment("Once there is room, each award pays back this share of itself more from the cache",
                        "(0.5 = levels 50% faster) until the cache is spent. The cache never adds XP of its own.")
                .defineInRange("payback", RubberBand.Settings.DEFAULTS.payback(), 0.0, 10.0);
        b.pop();
        SPEC = b.build();
    }

    private CompanyConfig() {}

    static void register(ModContainer container) {
        container.registerConfig(ModConfig.Type.SERVER, SPEC, "exile_core-companies-server.toml");
    }

    public static int partySize() { return read(PARTY_SIZE, Company.DEFAULT_PARTY_SIZE); }

    public static int shareRange() { return read(SHARE_RANGE, DEFAULT_SHARE_RANGE); }

    public static RubberBand.Settings band() {
        RubberBand.Settings d = RubberBand.Settings.DEFAULTS;
        return new RubberBand.Settings(read(BAND_ON, d.on()), read(BAND_LEAD, d.lead()), read(BAND_MIN_LEAD, d.minLead()),
                read(BAND_PAYBACK, d.payback()));
    }

    private static <T> T read(ModConfigSpec.ConfigValue<T> v, T otherwise) {
        try {
            return v.get();
        } catch (IllegalStateException notLoaded) {
            return otherwise;
        }
    }
}
