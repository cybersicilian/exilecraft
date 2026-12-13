package com.cybersicilian.exile_frontier.boss.echoes;

import com.cybersicilian.exile_frontier.ExileFrontier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The Echoes' fight block (docs/bosses/21-echoes.md § Summon and arena; #3111): shard stone, the Hollow Star's shell,
 * which the three shards and the First Voice's sounding boards are made of. It cannot be mined, pushed or blown up, has
 * no item and drops nothing; {@link EchoShard} lays it and takes it away.
 */
public final class EchoRegistry {
    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileFrontier.MOD_ID);

    public static final DeferredBlock<Block> SHARD_STONE = BLOCKS.registerSimpleBlock("echo_shard_stone",
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(-1.0F, 3_600_000.0F).noLootTable()
                    .sound(SoundType.DEEPSLATE).pushReaction(PushReaction.BLOCK));

    private EchoRegistry() {
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
    }
}
