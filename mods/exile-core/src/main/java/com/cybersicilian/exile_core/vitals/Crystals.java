package com.cybersicilian.exile_core.vitals;

import com.cybersicilian.exile.rules.Attribute;
import com.cybersicilian.exile_core.ExileCore;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The crystals as blocks (Ian, 2026-12-09: "we'll want placeables for such crystals as well; and maybe distinct
 * mechanics for how each are crafted and constructed"; by card: wild growth and a craft of each kind's own, and a
 * placed crystal gives a small aura). Each kind grows like amethyst through four stages, shard, bud, cluster,
 * crystal, every stage facing the way it was set:
 * <ul>
 *   <li><b>Life</b> grows deep below ground, out of the sky, and is fed by death: a creature dying within
 *       {@link #FEED_RADIUS} blocks may grow it a stage.</li>
 *   <li><b>Stamina</b> grows high in open wind, from y {@link #WIND_HEIGHT}, twice as fast in rain and four times in a
 *       storm. A Stamina Shard carried also charges as you spend stamina, and becomes a crystal at {@link #CHARGE}.</li>
 *   <li><b>Mana</b> grows under a clear night sky and drinks fallen stars: a star dropped on it grows it a stage.</li>
 * </ul>
 * A grown crystal breaks into its crystal item and a shard, so a crystal patch can be grown again. A crystal set
 * as a block (sneak and use it on a face) glows and pulses its pool every two seconds to players within
 * {@link #AURA_RADIUS} blocks; one crystal of a kind counts per player. Wild grown crystals generate where each kind
 * grows (worldgen data: {@code tools/vitals/gen_crystals.py}).
 */
public final class Crystals {
    /** A crystal kind: its pool, its item and its colour (tints the stand-in amethyst art until #3108). */
    public enum Kind {
        LIFE(Attribute.VITALITY, 0xE8475F, () -> Vitals.LIFE_CRYSTAL.get()),
        STAMINA(Attribute.STAMINA, 0x9BD94A, () -> Vitals.STAMINA_CRYSTAL.get()),
        MANA(Attribute.FOCUS, 0x6F86FF, () -> Vitals.MANA_CRYSTAL.get());

        public final Attribute pool;
        public final int colour;
        private final Supplier<Item> crystal;

        Kind(Attribute pool, int colour, Supplier<Item> crystal) {
            this.pool = pool;
            this.colour = colour;
            this.crystal = crystal;
        }

        public String id() { return name().toLowerCase(Locale.ROOT); }

        public Item crystal() { return crystal.get(); }

        public static Kind of(Attribute pool) {
            for (Kind k : values()) if (k.pool == pool) return k;
            throw new IllegalArgumentException(pool.name());
        }
    }

    /** The growing stages, sized as vanilla's amethyst buds; the last is the grown crystal. */
    public enum Stage {
        SHARD(3, 4, 1), BUD(4, 3, 2), CLUSTER(5, 3, 4), CRYSTAL(7, 3, 6);

        final float height, offset;
        final int light;

        Stage(float height, float offset, int light) {
            this.height = height;
            this.offset = offset;
            this.light = light;
        }

        public String id() { return name().toLowerCase(Locale.ROOT); }
    }

    /** Chance a random tick grows a stage where the kind grows (a block is ticked about once a minute). */
    public static final float GROW_CHANCE = 0.05f;
    /** Chance a death nearby grows a Life stage. */
    public static final float DEATH_CHANCE = 0.25f;
    public static final int FEED_RADIUS = 6;
    /** Lowest block Stamina grows on in the open. */
    public static final int WIND_HEIGHT = 140;
    /** Stamina spent while carrying a Stamina Shard to charge it into a crystal (fifteen full base bars). */
    public static final float CHARGE = 1500f;
    public static final int AURA_RADIUS = 6;
    public static final int AURA_TICKS = 40;
    /** What one aura pulse gives: limb health knit, stamina, mana. */
    public static final float AURA_HEAL = 0.25f, AURA_STAMINA = 4f, AURA_MANA = 2f;

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileCore.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCore.MODID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ExileCore.MODID);

    private static final Map<Kind, Map<Stage, DeferredBlock<Block>>> BLOCK = new HashMap<>();
    private static final Map<Kind, DeferredItem<Item>> SHARD = new HashMap<>();
    /** When each player last took each kind's aura, so a crystal patch pulses no more than one crystal does. */
    private static final Map<UUID, long[]> PULSED = new HashMap<>();

    static {
        for (Kind k : Kind.values()) {
            Map<Stage, DeferredBlock<Block>> stages = new HashMap<>();
            for (Stage s : Stage.values()) {
                String id = k.id() + "_crystal_" + s.id();
                stages.put(s, s == Stage.CRYSTAL
                        ? BLOCKS.register(id, () -> new PlacedCrystal(k, s, properties(s)))
                        : BLOCKS.register(id, () -> new GrowingCrystal(k, s, properties(s).randomTicks())));
            }
            BLOCK.put(k, stages);
            SHARD.put(k, ITEMS.register(k.id() + "_shard", () -> new ShardItem(k, block(k, Stage.SHARD), new Item.Properties())));
        }
    }

    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CrystalAura>> AURA = BLOCK_ENTITIES.register("crystal_aura",
            () -> BlockEntityType.Builder.of(CrystalAura::new,
                    BLOCK.values().stream().map(m -> m.get(Stage.CRYSTAL).get()).toArray(Block[]::new)).build(null));

    private Crystals() {}

    private static BlockBehaviour.Properties properties(Stage s) {
        return BlockBehaviour.Properties.ofFullCopy(Blocks.AMETHYST_CLUSTER).lightLevel(st -> s.light);
    }

    static void init(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.NATURAL_BLOCKS) for (Kind k : Kind.values()) e.accept(SHARD.get(k).get());
        });
        NeoForge.EVENT_BUS.addListener(Crystals::died);
        if (FMLEnvironment.dist.isClient()) com.cybersicilian.exile_core.vitals.client.CrystalTints.init(modBus);
    }

    public static Block block(Kind kind, Stage stage) { return BLOCK.get(kind).get(stage).get(); }

    public static Item shard(Kind kind) { return SHARD.get(kind).get(); }

    // ---- growth ------------------------------------------------------------------------------------------------

    /** How much faster than {@link #GROW_CHANCE} the kind grows here now; 0 where it doesn't grow. */
    static float growth(Kind kind, Level level, BlockPos pos) {
        boolean sky = level.canSeeSky(pos.above());
        return switch (kind) {
            case LIFE -> !sky && pos.getY() < level.getSeaLevel() - 20 ? 1f : 0f;
            case STAMINA -> !sky || pos.getY() < WIND_HEIGHT ? 0f : level.isThundering() ? 4f : level.isRaining() ? 2f : 1f;
            case MANA -> sky && level.isNight() && !level.isRaining() && level.dimensionType().hasSkyLight() ? 1f : 0f;
        };
    }

    /** Grows the crystal at {@code pos} one stage, keeping its facing; false when it is grown or no crystal. */
    static boolean advance(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof GrowingCrystal g)) return false;
        Stage next = Stage.values()[g.stage.ordinal() + 1];
        BlockState grown = block(g.kind, next).defaultBlockState()
                .setValue(AmethystClusterBlock.FACING, state.getValue(AmethystClusterBlock.FACING))
                .setValue(BlockStateProperties.WATERLOGGED, state.getValue(BlockStateProperties.WATERLOGGED));
        if (next == Stage.CRYSTAL) grown = grown.setValue(PlacedCrystal.GROWN, true);
        level.setBlock(pos, grown, Block.UPDATE_ALL);
        level.playSound(null, pos, SoundEvents.AMETHYST_CLUSTER_PLACE, SoundSource.BLOCKS, 0.8f, 1.2f);
        level.sendParticles(ParticleTypes.WAX_ON, pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5, 6, .3, .3, .3, 0);
        return true;
    }

    /** Life feeds on death: each growing Life crystal near a creature that dies may grow a stage. */
    private static void died(LivingDeathEvent e) {
        if (!(e.getEntity().level() instanceof ServerLevel level)) return;
        RandomSource r = level.getRandom();
        for (BlockPos p : BlockPos.betweenClosed(e.getEntity().blockPosition().offset(-FEED_RADIUS, -FEED_RADIUS, -FEED_RADIUS),
                e.getEntity().blockPosition().offset(FEED_RADIUS, FEED_RADIUS, FEED_RADIUS))) {
            if (level.getBlockState(p).getBlock() instanceof GrowingCrystal g && g.kind == Kind.LIFE && r.nextFloat() < DEATH_CHANCE) {
                advance(level, p.immutable());
            }
        }
    }

    /**
     * Mana drinks fallen stars: a star item lying on or beside a growing Mana crystal is used up and grows it a stage
     * ({@code FallenStars} asks once a second). Returns whether it was drunk.
     */
    public static boolean drinkStar(ServerLevel level, ItemEntity star) {
        for (BlockPos p : BlockPos.betweenClosed(star.blockPosition().offset(-1, -1, -1), star.blockPosition().offset(1, 1, 1))) {
            if (level.getBlockState(p).getBlock() instanceof GrowingCrystal g && g.kind == Kind.MANA && advance(level, p.immutable())) {
                star.getItem().shrink(1);
                if (star.getItem().isEmpty()) star.discard();
                return true;
            }
        }
        return false;
    }

    /** Stamina spent charges the first Stamina Shard carried; a full one turns into a Stamina Crystal. */
    public static void spent(ServerPlayer player, float amount) {
        if (amount <= 0) return;
        var inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack stack = inv.getItem(i);
            if (!(stack.getItem() instanceof ShardItem s) || s.kind != Kind.STAMINA) continue;
            float charge = ShardItem.charge(stack) + amount;
            if (charge < CHARGE) {
                ShardItem.setCharge(stack, charge);
                return;
            }
            stack.shrink(1);
            ItemStack crystal = new ItemStack(Kind.STAMINA.crystal());
            if (!inv.add(crystal)) player.drop(crystal, false);
            player.level().playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1f, 1.3f);
            return;
        }
    }

    /**
     * Each kind's own air, shown while it stands (client, from {@code animateTick}): Life beats, a red mote rising
     * slowly from its heart; Stamina sheds wisps blown the way its needles lean; Mana's hanging gem sparks motes.
     * {@code size} is the stage's share of a whole crystal, so a shard barely stirs.
     */
    static void ambient(Kind kind, Level level, BlockPos pos, RandomSource r, float size) {
        if (r.nextFloat() > size * 0.35f) return;
        double x = pos.getX() + .5, y = pos.getY() + .5 * size, z = pos.getZ() + .5;
        switch (kind) {
            case LIFE -> {
                if (level.getGameTime() % 30 < 6) level.addParticle(new net.minecraft.core.particles.DustParticleOptions(
                        new org.joml.Vector3f(.95f, .25f, .35f), 1.2f), x + (r.nextDouble() - .5) * .3, y, z + (r.nextDouble() - .5) * .3, 0, .02, 0);
            }
            case STAMINA -> level.addParticle(ParticleTypes.WHITE_ASH, x, y + .4 * size, z, 0, 0, -.05);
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
