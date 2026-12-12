package com.cybersicilian.exile_frontier.world;

import com.cybersicilian.exile_frontier.ExileFrontier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * Scraping verdigris (#3395): the Verdigris Wilds' verb. Scrape the patina off one of the Wilds' boulders with an axe
 * (any tool that can {@code axe_scrape}: a Tinkers hand axe, or a vanilla axe where one exists) and the green crust
 * comes away as verdigris, the pigment (cyan dye) and verdigris alloy's ingredient. The block steps back one stage of
 * weathering, as vanilla scraping does, so a boulder gives one scrape now and another only once it has greened again.
 * Create's crusher is the bulk way, and eats the block; this is the hand way, and leaves it.
 *
 * <p>Which blocks shed it is the block tag {@code exile_frontier:verdigris_scrapeable} (the boulders' fully oxidized
 * copper); what they shed is the loot table {@code exile_frontier:gameplay/verdigris_scrape}, rolled with the block,
 * the tool and the player, so both stay data.
 *
 * <p>Listens at the lowest priority, after anything else that changes or cancels the scrape. NeoForge fires the event
 * before asking the block, so when no listener set a result the block is asked here, simulated, whether it scrapes
 * (the same pattern as Exile Tinkers' bark strips).
 *
 * <p>Registered on the game bus: {@code NeoForge.EVENT_BUS.register(VerdigrisScrape.class)}.
 */
public final class VerdigrisScrape {
    public static final TagKey<Block> SCRAPEABLE =
            TagKey.create(Registries.BLOCK, ExileFrontier.id("verdigris_scrapeable"));
    public static final ResourceKey<LootTable> LOOT =
            ResourceKey.create(Registries.LOOT_TABLE, ExileFrontier.id("gameplay/verdigris_scrape"));

    private VerdigrisScrape() {
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onToolModify(BlockEvent.BlockToolModificationEvent event) {
        if (event.isSimulated() || event.isCanceled() || event.getItemAbility() != ItemAbilities.AXE_SCRAPE) {
            return;
        }
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        BlockState state = event.getState();
        if (!state.is(SCRAPEABLE)) {
            return;
        }
        BlockState result = event.getFinalState();
        if (result == state) {
            result = state.getBlock().getToolModifiedState(state, event.getContext(), ItemAbilities.AXE_SCRAPE, true);
        }
        if (result == null || result == state) {
            return; // nothing comes off: waxed, or not copper after all
        }
        BlockPos pos = event.getPos();
        LootTable table = level.getServer().reloadableRegistries().getLootTable(LOOT);
        if (table == LootTable.EMPTY) {
            ExileFrontier.LOG.warn("Scraped verdigris at {}, but {} did not load", pos, LOOT.location());
            return;
        }
        ItemStack tool = event.getHeldItemStack();
        Player player = event.getPlayer();
        LootParams params = new LootParams.Builder(level)
                .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(pos))
                .withParameter(LootContextParams.BLOCK_STATE, state)
                .withParameter(LootContextParams.TOOL, tool == null ? ItemStack.EMPTY : tool)
                .withOptionalParameter(LootContextParams.THIS_ENTITY, player)
                .withLuck(player == null ? 0 : player.getLuck())
                .create(LootContextParamSets.BLOCK);
        boolean any = false;
        for (ItemStack drop : table.getRandomItems(params)) {
            Block.popResourceFromFace(level, pos, event.getContext().getClickedFace(), drop);
            any = true;
        }
        if (any) {
            level.playSound(null, pos, SoundEvents.BRUSH_GRAVEL, SoundSource.BLOCKS, 0.7F, 1.3F);
        }
    }
}
