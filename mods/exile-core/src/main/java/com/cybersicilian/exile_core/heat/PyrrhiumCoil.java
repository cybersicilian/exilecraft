package com.cybersicilian.exile_core.heat;

import com.cybersicilian.exile_core.progress.CreativeSections;
import com.cybersicilian.exile.rules.HeatLevel;
import com.cybersicilian.exile.rules.Shell;
import com.cybersicilian.exile_core.ExileCore;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Pyrrhium coils (#448): Pyrrhium's one verb, heat without fuel, built as a block. A coil gives heat only as part of
 * a ring: eight coil blocks closed around one centre block on one layer. Each coil of a closed ring is a
 * {@link Heat.Source} at the best rung the whole ring holds ({@link Shell#heat} with an empty fuel input), so a forge,
 * a crucible, a workshop appliance or a furnace shell standing on the ring reads Starfire with nothing burning. A
 * broken ring gives no heat at all.
 *
 * <p>Which blocks count as coils is data, not this class: the block tags {@code #exile_core:coils/<rung>}
 * ({@link Shell#coilTagPath}). The Pyrrhium coil carries {@code coils/blazing} and {@code coils/starfire}; a later
 * coil of a lower rung joins a ring by its tag, and the ring holds the rung its weakest coils still reach.
 */
public final class PyrrhiumCoil extends Block implements Heat.Source {
    /** Coil blocks a ring needs: the eight around one centre. */
    public static final int RING = 8;

    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileCore.MODID);
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCore.MODID);

    public static final DeferredBlock<PyrrhiumCoil> BLOCK = BLOCKS.registerBlock("pyrrhium_coil", PyrrhiumCoil::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).strength(5f, 12f).sound(SoundType.COPPER)
                    .requiresCorrectToolForDrops().lightLevel(s -> 9));
    public static final DeferredItem<BlockItem> ITEM = ITEMS.registerSimpleBlockItem(BLOCK);

    private static final HeatLevel[] RUNGS = HeatLevel.values();
    @SuppressWarnings("unchecked")
    private static final TagKey<Block>[] COIL_TAGS = new TagKey[RUNGS.length];
    static {
        for (HeatLevel rung : RUNGS) {
            COIL_TAGS[rung.ordinal()] = TagKey.create(Registries.BLOCK,
                    ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, Shell.coilTagPath(rung)));
        }
    }

    public PyrrhiumCoil(BlockBehaviour.Properties props) {
        super(props);
    }

    public static void init(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeSections.POWER) e.accept(ITEM);
        });
        modBus.addListener((net.neoforged.neoforge.event.RegisterGameTestsEvent e) -> e.register(PyrrhiumCoilGameTest.class));
    }

    /** The coil tag for one rung: {@code #exile_core:coils/starfire}. */
    public static TagKey<Block> coilTag(HeatLevel rung) {
        return COIL_TAGS[rung.ordinal()];
    }

    /** The best rung this block gives as a coil, or empty when it is in no coil tag. */
    public static Optional<HeatLevel> coilRung(BlockState state) {
        for (int i = RUNGS.length - 1; i >= 0; i--) if (state.is(COIL_TAGS[i])) return Optional.of(RUNGS[i]);
        return Optional.empty();
    }

    /**
     * The heat of the best closed ring this position is part of: each horizontal neighbour is tried as the ring's
     * centre, and the eight blocks around it must all be coils. Empty when no ring through this position is closed.
     */
    public static Optional<HeatLevel> ringHeat(BlockGetter level, BlockPos pos) {
        Optional<HeatLevel> best = Optional.empty();
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int cx = -1; cx <= 1; cx++) {
            for (int cz = -1; cz <= 1; cz++) {
                if (cx == 0 && cz == 0) continue;
                List<HeatLevel> coils = ring(level, pos.offset(cx, 0, cz), at);
                if (coils.size() < RING) continue;
                Optional<HeatLevel> heat = Shell.heat(Optional.empty(), coils, RING);
                if (heat.isPresent() && (best.isEmpty() || heat.get().reaches(best.get()))) best = heat;
            }
        }
        return best;
    }

    /** The coil rungs of the eight blocks around {@code centre}; stops early at the first block that is no coil. */
    private static List<HeatLevel> ring(BlockGetter level, BlockPos centre, BlockPos.MutableBlockPos at) {
        List<HeatLevel> coils = new ArrayList<>(RING);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (dx == 0 && dz == 0) continue;
                Optional<HeatLevel> rung = coilRung(level.getBlockState(at.setWithOffset(centre, dx, 0, dz)));
                if (rung.isEmpty()) return coils;
                coils.add(rung.get());
            }
        }
        return coils;
    }

    @Override
    public Optional<HeatLevel> heat(Level level, BlockPos pos, BlockState state) {
        return ringHeat(level, pos);
    }

    /** A closed ring shimmers: heat haze and now and then a violet spark off its top. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextInt(4) != 0 || ringHeat(level, pos).isEmpty()) return;
        double x = pos.getX() + 0.2 + random.nextDouble() * 0.6, z = pos.getZ() + 0.2 + random.nextDouble() * 0.6;
        level.addParticle(random.nextInt(3) == 0 ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.SMALL_FLAME,
                x, pos.getY() + 1.02, z, 0, 0.01, 0);
    }
}
