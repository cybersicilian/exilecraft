package com.cybersicilian.exile_core.alchemy;

import com.cybersicilian.exile.rules.alchemy.KeystoneBloom;
import com.cybersicilian.exile.rules.alchemy.KeystoneBloom.Moment;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.world.RoomClimates;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A keystone herb (design doc 06-alchemy, "Keystone herbs"; #1310): one class, eight plants, each opening only at its
 * moment ({@link KeystoneBloom}). The moment is read on random ticks and whenever someone reaches for the plant. Picking
 * an open flower (use) gives its bloom, the cauldron's ingredient, and leaves the plant spent until its moment has
 * passed and come again; breaking it gives the plant back to replant on its soil (#exile_core:keystone_soil/&lt;herb&gt;),
 * with the bloom if it was open. Bone meal sets a new plant beside it. A coaxing draught ({@link #coax}) opens a plant
 * whatever the hour or weather, and a coaxed flower stays open until it is picked.
 */
public final class KeystoneHerbBlock extends BushBlock implements BonemealableBlock {
    /** The instant the coaxing draught names (alchemy_more.py). */
    public static final String COAX = "coax";
    /** Cinderbloom's lava must be within this many blocks across (and one up or down). */
    private static final int LAVA_REACH = 2;
    private static final VoxelShape SHAPE = box(3.0, 0.0, 3.0, 13.0, 13.0, 13.0);

    /** The seven keystone herbs and their moments. */
    public enum Herb implements StringRepresentable {
        SUNWORT(Moment.NOON_SUN), NIGHTLACE(Moment.NIGHT), FLICKERROOT(Moment.BLINK), RAINLEAF(Moment.RAIN),
        FROSTSPINE(Moment.FROST_MORNING), GRAVEBELL(Moment.FULL_MOON), CINDERBLOOM(Moment.DAY_BY_LAVA),
        /** The eighth (docs/sky-life.md): a sky plant, opening under a thunderstorm high up. */
        STORMBLOOM(Moment.STORM_ALOFT);

        public static final Codec<Herb> CODEC = StringRepresentable.fromEnum(Herb::values);
        public final Moment moment;
        /** The ground it roots in. */
        public final TagKey<Block> soil;

        Herb(Moment moment) {
            this.moment = moment;
            this.soil = TagKey.create(Registries.BLOCK,
                    ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "keystone_soil/" + getSerializedName()));
        }

        @Override
        public String getSerializedName() { return name().toLowerCase(Locale.ROOT); }
    }

    /** Where the flower is: closed in bud, open, picked (spent until its moment comes again), or held open by coaxing. */
    public enum Bloom implements StringRepresentable {
        BUD, OPEN, SPENT, COAXED;

        public boolean open() { return this == OPEN || this == COAXED; }

        /** Its moment came or went: a bud opens, an open flower closes, a spent plant waits; coaxing holds it open. */
        Bloom tick(boolean moment) {
            return switch (this) {
                case BUD, OPEN -> moment ? OPEN : BUD;
                case SPENT -> moment ? SPENT : BUD;
                case COAXED -> COAXED;
            };
        }

        @Override
        public String getSerializedName() { return name().toLowerCase(Locale.ROOT); }
    }

    public static final EnumProperty<Bloom> BLOOM = EnumProperty.create("bloom", Bloom.class);
    public static final MapCodec<KeystoneHerbBlock> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Herb.CODEC.fieldOf("herb").forGetter(b -> b.herb), propertiesCodec()).apply(i, KeystoneHerbBlock::new));

    private final Herb herb;

    public KeystoneHerbBlock(Herb herb, Properties properties) {
        super(properties);
        this.herb = herb;
        registerDefaultState(stateDefinition.any().setValue(BLOOM, Bloom.BUD));
    }

    public Herb herb() { return herb; }

    @Override
    protected MapCodec<KeystoneHerbBlock> codec() { return CODEC; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(BLOOM); }

    @Override
    protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) { return state.is(herb.soil); }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        Vec3 offset = state.getOffset(level, pos);
        return SHAPE.move(offset.x, offset.y, offset.z);
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) { refresh(level, pos); }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level instanceof ServerLevel server)) return state.getValue(BLOOM).open() ? InteractionResult.SUCCESS : InteractionResult.PASS;
        return pick(server, pos) ? InteractionResult.CONSUME : InteractionResult.PASS;
    }

    /** True when this plant's moment is now at {@code pos}. */
    boolean momentNow(Level level, BlockPos pos) {
        Moment m = herb.moment;
        double celsius = m == Moment.FROST_MORNING ? RoomClimates.outdoor(level, pos).tempC() : 0;
        boolean storm = m == Moment.STORM_ALOFT;
        boolean thundering = storm && com.cybersicilian.exile_core.world.weather.Sky.thunderingAt(level, pos);
        boolean aloft = thundering && com.cybersicilian.exile_core.world.SkyGround.skywardHere(level, pos, level.getBlockState(pos));
        return KeystoneBloom.blooms(m, new KeystoneBloom.Sky(level.getDayTime(), level.getGameTime(),
                Math.floorMod(Mth.getSeed(pos), 2 * KeystoneBloom.BLINK_TICKS), level.getMoonPhase(), com.cybersicilian.exile_core.world.weather.Sky.rainingNear(level, pos),
                level.canSeeSky(pos), celsius, m.needsLava() && lavaNear(level, pos), thundering, aloft));
    }

    private static boolean lavaNear(Level level, BlockPos pos) {
        for (BlockPos p : BlockPos.betweenClosed(pos.offset(-LAVA_REACH, -1, -LAVA_REACH), pos.offset(LAVA_REACH, 1, LAVA_REACH))) {
            if (level.getFluidState(p).is(FluidTags.LAVA)) return true;
        }
        return false;
    }

    /** Opens or closes the herb at {@code pos} by its moment now; its bloom afterwards (BUD when there is no herb). */
    static Bloom refresh(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof KeystoneHerbBlock b)) return Bloom.BUD;
        Bloom was = state.getValue(BLOOM), now = was.tick(b.momentNow(level, pos));
        if (now != was) level.setBlock(pos, state.setValue(BLOOM, now), Block.UPDATE_CLIENTS);
        return now;
    }

    /** Picks the open flower at {@code pos}: its bloom drops and the plant is spent. False when it isn't open. */
    static boolean pick(ServerLevel level, BlockPos pos) {
        if (!refresh(level, pos).open()) return false;
        KeystoneHerbBlock b = (KeystoneHerbBlock) level.getBlockState(pos).getBlock();
        popResource(level, pos, new ItemStack(AlchemyRegistry.HERB_BLOOMS.get(b.herb).get()));
        level.setBlock(pos, level.getBlockState(pos).setValue(BLOOM, Bloom.SPENT), Block.UPDATE_CLIENTS);
        level.playSound(null, pos, SoundEvents.SWEET_BERRY_BUSH_PICK_BERRIES, SoundSource.BLOCKS, 1f, 1.2f);
        return true;
    }

    /**
     * The coaxing draught (#1029): every keystone herb within {@code r} of {@code at} that isn't already held open opens
     * now and stays open until picked. Returns how many it opened.
     */
    static int coax(ServerLevel level, BlockPos at, int r) {
        int n = 0;
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-r, -r, -r), at.offset(r, r, r))) {
            BlockState s = level.getBlockState(p);
            if (!(s.getBlock() instanceof KeystoneHerbBlock) || s.getValue(BLOOM) == Bloom.COAXED) continue;
            level.setBlock(p, s.setValue(BLOOM, Bloom.COAXED), Block.UPDATE_CLIENTS);
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, p.getX() + 0.5, p.getY() + 0.6, p.getZ() + 0.5, 6, 0.3, 0.3, 0.3, 0);
            n++;
        }
        return n;
    }

    @Override
    public boolean isValidBonemealTarget(LevelReader level, BlockPos pos, BlockState state) { return true; }

    @Override
    public boolean isBonemealSuccess(Level level, RandomSource random, BlockPos pos, BlockState state) { return true; }

    /** Bone meal sets a new plant (in bud) on open soil beside this one, the way a line is grown out. */
    @Override
    public void performBonemeal(ServerLevel level, RandomSource random, BlockPos pos, BlockState state) {
        BlockState young = defaultBlockState();
        for (int i = 0; i < 8; i++) {
            BlockPos p = pos.offset(random.nextInt(5) - 2, random.nextInt(3) - 1, random.nextInt(5) - 2);
            if (level.isEmptyBlock(p) && young.canSurvive(level, p)) {
                level.setBlockAndUpdate(p, young);
                return;
            }
        }
    }
}
