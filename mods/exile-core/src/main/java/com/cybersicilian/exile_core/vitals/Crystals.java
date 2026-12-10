package com.cybersicilian.exile_core.vitals;

import com.cybersicilian.exile.rules.Attribute;
import com.cybersicilian.exile_core.ExileCore;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.joml.Vector3f;

/**
 * The crystals as blocks. They come only from the world (Ian, 2026-12-09, by card: "Only from the world"; no chests,
 * no fallen stars, no growing): whole crystals generate where their kind belongs, Life on deep cave floors, Stamina
 * high on mountains, Mana hanging from cave roofs in the middle depths (Ian, 2026-12-10: not surface common;
 * {@code tools/vitals/gen_crystals.py}), and one broken drops its crystal.
 * A finite thing to explore for, as Terraria's Life Crystals are.
 * <p>
 * A crystal item sneak-used on a face stands as the same block (Ian: "we'll want placeables for such crystals"), and
 * by card it gives a small aura: every {@link #AURA_TICKS} ticks each player within {@link #AURA_RADIUS} blocks takes a
 * little of its pool back ({@link CrystalAura}); one crystal of a kind counts per player. Each kind has its own shape
 * (Ian: "They should have distinct visual profiles"), all cut crystal points (2026-12-10): Life a squat V of blunt
 * points, Stamina tall needles leaning in a wind, Mana an upright point with smaller ones splayed out, each with its
 * own ambient motes.
 */
public final class Crystals {
    /** A crystal kind: its pool, its colour (its palette ramp's middle, for motes), its glow and its model's height
     * in texels, which sizes its outline ({@link PlacedCrystal}). */
    public enum Kind {
        LIFE(Attribute.VITALITY, 0xE84A58, 8, 7),
        STAMINA(Attribute.STAMINA, 0x5CC86A, 6, 13),
        MANA(Attribute.FOCUS, 0x4F86E6, 9, 13);

        public final Attribute pool;
        public final int colour;
        final int light;
        final int height;

        Kind(Attribute pool, int colour, int light, int height) {
            this.pool = pool;
            this.colour = colour;
            this.light = light;
            this.height = height;
        }

        public String id() { return name().toLowerCase(Locale.ROOT); }

        public static Kind of(Attribute pool) {
            for (Kind k : values()) if (k.pool == pool) return k;
            throw new IllegalArgumentException(pool.name());
        }
    }

    public static final int AURA_RADIUS = 6;
    public static final int AURA_TICKS = 40;
    /** What one aura pulse gives: limb health knit, stamina, mana. */
    public static final float AURA_HEAL = 0.25f, AURA_STAMINA = 4f, AURA_MANA = 2f;

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileCore.MODID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ExileCore.MODID);

    private static final Map<Kind, DeferredBlock<Block>> BLOCK = new EnumMap<>(Kind.class);
    /** When each player last took each kind's aura, so a crystal patch pulses no more than one crystal does. */
    private static final Map<UUID, long[]> PULSED = new HashMap<>();

    static {
        for (Kind k : Kind.values()) {
            BLOCK.put(k, BLOCKS.register(k.id() + "_crystal", () -> new PlacedCrystal(k,
                    BlockBehaviour.Properties.ofFullCopy(Blocks.AMETHYST_CLUSTER).lightLevel(st -> k.light))));
        }
    }

    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CrystalAura>> AURA = BLOCK_ENTITIES.register("crystal_aura",
            () -> BlockEntityType.Builder.of(CrystalAura::new, BLOCK.values().stream().map(DeferredBlock::get).toArray(Block[]::new)).build(null));

    private Crystals() {}

    static void init(IEventBus modBus) {
        BLOCKS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
    }

    public static Block block(Kind kind) { return BLOCK.get(kind).get(); }

    /**
     * Each kind's own air, shown while it stands (client, from {@code animateTick}): Life beats, a red mote rising
     * slowly from its heart; Stamina sheds ash blown the way its needles lean; Mana's points spark.
     */
    static void ambient(Kind kind, Level level, BlockPos pos, RandomSource r) {
        if (r.nextFloat() > 0.35f) return;
        double x = pos.getX() + .5, y = pos.getY() + .5, z = pos.getZ() + .5;
        switch (kind) {
            case LIFE -> {
                if (level.getGameTime() % 30 < 6) level.addParticle(new DustParticleOptions(new Vector3f(.95f, .3f, .35f), 1.2f),
                        x + (r.nextDouble() - .5) * .3, y, z + (r.nextDouble() - .5) * .3, 0, .02, 0);
            }
            case STAMINA -> level.addParticle(ParticleTypes.WHITE_ASH, x, y + .4, z, 0, 0, -.05);
            case MANA -> level.addParticle(ParticleTypes.END_ROD, x + (r.nextDouble() - .5) * .6, y + .3, z + (r.nextDouble() - .5) * .6,
                    0, .005, 0);
        }
    }

    /** Whether {@code player} may take {@code kind}'s aura now (once per pulse, however many crystals are near). */
    static boolean pulse(ServerPlayer player, Kind kind, long now) {
        long[] last = PULSED.computeIfAbsent(player.getUUID(), u -> new long[Kind.values().length]);
        if (now - last[kind.ordinal()] < AURA_TICKS - 1) return false;
        last[kind.ordinal()] = now;
        return true;
    }
}
