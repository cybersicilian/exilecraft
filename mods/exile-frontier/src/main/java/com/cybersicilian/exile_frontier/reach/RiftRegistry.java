package com.cybersicilian.exile_frontier.reach;

import com.cybersicilian.exile_frontier.ExileFrontier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.RegisterEvent;

/**
 * What a rift leaves on the ground (#2377; eldritch-end.md § The rift): <b>rift matter</b>, spilled while it is open,
 * faintly lit and shedding motes, and <b>rift scar</b>, what that matter turns to when the rift closes, inert, so the
 * map remembers where the world broke. Neither spreads on its own ({@link RiftBlock#spill} does the spreading). Both
 * mine like stone and drop themselves. Their textures are vanilla stand-ins until the rift's look lands (#1572).
 */
@EventBusSubscriber(modid = ExileFrontier.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
public final class RiftRegistry {
    public static final DeferredHolder<Block, Block> RIFT_MATTER = DeferredHolder.create(Registries.BLOCK, ExileFrontier.id("rift_matter"));
    public static final DeferredHolder<Block, Block> RIFT_SCAR = DeferredHolder.create(Registries.BLOCK, ExileFrontier.id("rift_scar"));

    private RiftRegistry() {}

    /** Spilled matter: lit a little, motes rising off it while the rift is open. */
    static final class Matter extends Block {
        Matter(Properties properties) {
            super(properties);
        }

        @Override
        public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
            if (random.nextInt(4) != 0) return;
            level.addParticle(ParticleTypes.REVERSE_PORTAL, pos.getX() + random.nextDouble(), pos.getY() + 1.05,
                    pos.getZ() + random.nextDouble(), 0, 0.03, 0);
        }
    }

    @SubscribeEvent
    public static void register(RegisterEvent e) {
        e.register(Registries.BLOCK, h -> {
            h.register(ExileFrontier.id("rift_matter"), new Matter(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_MAGENTA).strength(1.5F, 6.0F).requiresCorrectToolForDrops()
                    .sound(SoundType.AMETHYST).lightLevel(s -> 5)));
            h.register(ExileFrontier.id("rift_scar"), new Block(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLACK).strength(1.5F, 6.0F).requiresCorrectToolForDrops()
                    .sound(SoundType.TUFF)));
        });
        e.register(Registries.ITEM, h -> {
            h.register(ExileFrontier.id("rift_matter"), new BlockItem(RIFT_MATTER.get(), new Item.Properties()));
            h.register(ExileFrontier.id("rift_scar"), new BlockItem(RIFT_SCAR.get(), new Item.Properties()));
        });
    }
}
