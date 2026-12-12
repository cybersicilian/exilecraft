package com.cybersicilian.exile.rules.spellcraft;

import java.util.Optional;

/** Element-to-school rules for the shard bath; item and station adapters supply the ingredients. */
public final class ShardBath {
    private ShardBath() {}

    public enum Element {
        CALCIUM(School.EVOCATION), COPPER(School.LIGHTNING), SILVER(School.ICE),
        POTASSIUM(School.NATURE), SODIUM(School.HOLY), SULFUR(School.FIRE),
        IRON(School.BLOOD), MERCURY(School.ELDRITCH);

        private final School school;
        Element(School school) { this.school = school; }
        public School school() { return school; }
    }

    public enum Shard {
        STARGLASS(1), SHARDGLASS(2);
        private final int act;
        Shard(int act) { this.act = act; }
        public int act() { return act; }
    }

    /** The shard's origin and element remain available to downstream consumers. */
    public record Tuned(Shard shard, Element element) {
        public School school() { return element.school(); }
        public boolean canCutAt(int act) { return act >= shard.act() && act >= school().openAct(); }
    }

    /** A bath needs both vinegar and a known element; cutting has its own act gate. */
    public static Optional<Tuned> dope(Shard shard, Element element, boolean vinegar) {
        return shard == null || element == null || !vinegar
                ? Optional.empty() : Optional.of(new Tuned(shard, element));
    }
}
