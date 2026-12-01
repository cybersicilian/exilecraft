package io.github.stainlessstasis.satiscraftory;

import net.neoforged.neoforge.common.ModConfigSpec;

public class SatiscraftoryConfig {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.BooleanValue BUILDING_COSTS = BUILDER
            .comment("Whether buildings should require their respective items to be placed using the Build Gun")
            .define("buildingCosts", true);

    public static final ModConfigSpec.IntValue DEMOLITION_REFUND_PERCENT = BUILDER
            .comment("Percentage of a building's recipe cost refunded when it's demolished by the Build Gun")
            .defineInRange("demolitionRefundPercent", 100, 0, 100);
    public static int scaleForDemolishRefund(int amount) {
        return Math.round(amount * (DEMOLITION_REFUND_PERCENT.get() / 100f));
    }

    public static final ModConfigSpec.BooleanValue GENERATE_RESOURCE_NODES = BUILDER
            .comment("Whether Satiscraftory's own resource nodes (and the iron node near spawn) generate in new chunks. " +
                    "Off in Friendsgiving 2027: miners read the real ore under them (#1271). " +
                    "Does not affect already generated nodes/chunks. MUST RESTART WORLD TO TAKE EFFECT!")
            .define("generateResourceNodes", false);

    public static final ModConfigSpec.IntValue RESOURCE_SCANNER_RANGE = BUILDER
            .comment("Range, in blocks, of the Resource Scanner's ore map (at most 256: 16 chunks each way). " +
                    "It reads only loaded chunks; nothing is loaded or generated for it (#1271)")
            .defineInRange("resourceScannerRange", 256, 16, 256);

    static final ModConfigSpec SPEC = BUILDER.build();
}
