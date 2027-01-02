package com.cybersicilian.exile_core.alchemy;

import com.cybersicilian.exile.rules.alchemy.AlchemyFinish;
import com.cybersicilian.exile.rules.alchemy.BrewKind;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * Item data for brewed goods (Alchemy tab): a bottled brew's effects, grades and finishes; a coating rubbed on a
 * weapon; a recipe card's steps; an ingredient's grind level from the mortar and pestle.
 */
public final class AlchemyComponents {
    private AlchemyComponents() {}

    /** One effect in a vial: effect id, grade (I to V) and landing accuracy. */
    public record BrewEffect(String id, int grade, float accuracy) {
        public static final Codec<BrewEffect> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("id").forGetter(BrewEffect::id),
                Codec.INT.fieldOf("grade").forGetter(BrewEffect::grade),
                Codec.FLOAT.optionalFieldOf("accuracy", 0f).forGetter(BrewEffect::accuracy)
        ).apply(i, BrewEffect::new));
    }

    /**
     * A bottled flask, draught or coating.
     *
     * @param charges    flask charges left (refilled by kills); unused for draughts and coatings
     * @param maxCharges flask charge capacity after finishes
     * @param seed       picks a sludge vial's random effect
     * @param lasting    how much longer its timed effects last for its brewer's {@code alchemy.brew_strength} (#744);
     *                   1 for none, and for a vial from before it
     * @param keepsStrength thrown by a finisher with Volatile Mastery (Alchemy 70): its splash or lingering form
     *                   loses none of its strength
     */
    public record Brew(String kind, String map, List<BrewEffect> effects, boolean sludge, boolean masterwork,
                       List<String> finishes, int charges, int maxCharges, long seed, float lasting,
                       boolean keepsStrength) {
        public static final Codec<Brew> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("kind").forGetter(Brew::kind),
                Codec.STRING.optionalFieldOf("map", "water").forGetter(Brew::map),
                BrewEffect.CODEC.listOf().fieldOf("effects").forGetter(Brew::effects),
                Codec.BOOL.optionalFieldOf("sludge", false).forGetter(Brew::sludge),
                Codec.BOOL.optionalFieldOf("masterwork", false).forGetter(Brew::masterwork),
                Codec.STRING.listOf().optionalFieldOf("finishes", List.of()).forGetter(Brew::finishes),
                Codec.INT.optionalFieldOf("charges", 0).forGetter(Brew::charges),
                Codec.INT.optionalFieldOf("max_charges", 0).forGetter(Brew::maxCharges),
                Codec.LONG.optionalFieldOf("seed", 0L).forGetter(Brew::seed),
                Codec.FLOAT.optionalFieldOf("lasting", 1f).forGetter(Brew::lasting),
                Codec.BOOL.optionalFieldOf("keeps_strength", false).forGetter(Brew::keepsStrength)
        ).apply(i, Brew::new));
        public static final StreamCodec<RegistryFriendlyByteBuf, Brew> STREAM = ByteBufCodecs.fromCodecWithRegistries(CODEC);

        public Brew {
            effects = List.copyOf(effects);
            finishes = List.copyOf(finishes);
            lasting = Math.max(1f, lasting);
        }

        /** A vial no skill lengthened (shop wares, tests, recipe pages). */
        public Brew(String kind, String map, List<BrewEffect> effects, boolean sludge, boolean masterwork,
                    List<String> finishes, int charges, int maxCharges, long seed) {
            this(kind, map, effects, sludge, masterwork, finishes, charges, maxCharges, seed, 1f);
        }

        /** A vial its brewer's {@code alchemy.brew_strength} lengthened, before any finish. */
        public Brew(String kind, String map, List<BrewEffect> effects, boolean sludge, boolean masterwork,
                    List<String> finishes, int charges, int maxCharges, long seed, float lasting) {
            this(kind, map, effects, sludge, masterwork, finishes, charges, maxCharges, seed, lasting, false);
        }

        /** What its finishes do to it, with Volatile Mastery when its finisher had it. */
        public AlchemyFinish.Stats stats() { return AlchemyFinish.stats(finishList(), keepsStrength); }

        public BrewKind brewKind() { return BrewKind.byId(kind).orElse(BrewKind.DRAUGHT); }

        public List<AlchemyFinish> finishList() {
            List<AlchemyFinish> out = new ArrayList<>();
            for (String f : finishes) AlchemyFinish.byId(f).ifPresent(out::add);
            return out;
        }

        public Brew lastingBy(float factor) {
            return new Brew(kind, map, effects, sludge, masterwork, finishes, charges, maxCharges, seed,
                    lasting * factor, keepsStrength);
        }

        public Brew withCharges(int c) {
            return new Brew(kind, map, effects, sludge, masterwork, finishes, Math.max(0, Math.min(maxCharges, c)), maxCharges, seed,
                    lasting, keepsStrength);
        }

        /** With one more finish; {@code volatileMastery} is the finisher's perk, kept once any finisher had it. */
        public Brew withFinish(AlchemyFinish f, List<BrewEffect> newEffects, int newCharges, int newMax, boolean volatileMastery) {
            List<String> fs = new ArrayList<>(finishes);
            fs.add(f.id());
            return new Brew(kind, map, newEffects, sludge, masterwork, fs, newCharges, newMax, seed, lasting,
                    keepsStrength || volatileMastery);
        }
    }

    /** A coating on a weapon: one per weapon, worn off hit by hit. */
    public record Coating(String effect, int grade, int hits, int maxHits) {
        public static final Codec<Coating> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("effect").forGetter(Coating::effect),
                Codec.INT.fieldOf("grade").forGetter(Coating::grade),
                Codec.INT.fieldOf("hits").forGetter(Coating::hits),
                Codec.INT.fieldOf("max_hits").forGetter(Coating::maxHits)
        ).apply(i, Coating::new));
        public static final StreamCodec<RegistryFriendlyByteBuf, Coating> STREAM = ByteBufCodecs.fromCodecWithRegistries(CODEC);
    }

    /** A recipe card: the base's map, the encoded steps, and what it makes. */
    public record Card(String map, List<String> steps, String kind, List<String> effects) {
        public static final Codec<Card> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("map").forGetter(Card::map),
                Codec.STRING.listOf().fieldOf("steps").forGetter(Card::steps),
                Codec.STRING.fieldOf("kind").forGetter(Card::kind),
                Codec.STRING.listOf().fieldOf("effects").forGetter(Card::effects)
        ).apply(i, Card::new));
        public static final StreamCodec<RegistryFriendlyByteBuf, Card> STREAM = ByteBufCodecs.fromCodecWithRegistries(CODEC);

        public Card {
            steps = List.copyOf(steps);
            effects = List.copyOf(effects);
        }
    }
}
