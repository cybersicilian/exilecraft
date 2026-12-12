package com.cybersicilian.exile_core.contamination;

import com.cybersicilian.exile.rules.world.Contamination;
import com.cybersicilian.exile.rules.world.Contamination.Kind;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.BabyEntitySpawnEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Game-bus side of land contamination (#2524): a player digging a contaminated chunk's topsoil scrapes it (the drop
 * carries the level off), placing that soil above Y 0 spreads it into the chunk it lands in (below Y 0 it is buried),
 * rain and sprinklers wash loaded chunks, and a scraped item's tooltip shows its load. What grows or grazes there
 * carries it ({@link HotHarvest}), into what is crafted from it, and doses whoever eats it; livestock on it slow and
 * breed poorly (#2767); clean fodder clears an animal's body load faster and a newborn takes part of its parents' (#2814).
 */
public final class ContaminationEvents {
    /** Ticks between washes (30 s). */
    static final int WASH_TICKS = 600;

    @SubscribeEvent
    public void onDrops(BlockDropsEvent e) {
        if (!(e.getBreaker() instanceof Player p) || p.isCreative() || e.getDrops().isEmpty()) return;
        ServerLevel level = e.getLevel();
        double taken = LandContamination.scrape(level, e.getPos(), e.getState());
        if (taken <= 0) return;
        List<ItemEntity> drops = e.getDrops();
        LandContamination.carry(drops.get(0).getItem(), taken);
    }

    /** Scraped soil set down again: buried below Y 0 it is gone; above, its load is the new chunk's. */
    @SubscribeEvent
    public void onPlace(BlockEvent.EntityPlaceEvent e) {
        if (!(e.getLevel() instanceof ServerLevel level) || !(e.getEntity() instanceof Player p)) return;
        if (e.getPos().getY() < 0) return;
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack held = p.getItemInHand(hand);
            if (!(held.getItem() instanceof BlockItem bi) || bi.getBlock() != e.getPlacedBlock().getBlock()) continue;
            double load = LandContamination.load(held);
            if (load > 0) LandContamination.add(level, e.getPos(), Kind.SPILL, load);
            return;
        }
    }

    @SubscribeEvent
    public void onLevelTick(LevelTickEvent.Post e) {
        if (!(e.getLevel() instanceof ServerLevel level) || level.getGameTime() % WASH_TICKS != 0) return;
        ContaminationData data = ContaminationData.get(level);
        long now = LandContamination.now(level);
        for (long chunk : data.chunks()) {
            LevelChunk c = level.getChunkSource().getChunkNow(ChunkPos.getX(chunk), ChunkPos.getZ(chunk));
            if (c == null) continue;
            double levelNow = data.level(chunk, now);
            LandContamination.graze(level, chunk, levelNow, WASH_TICKS + 40);
            LandContamination.irradiate(level, c, levelNow);
            if (LandContamination.wet(level, c)) LandContamination.wash(level, chunk, WASH_TICKS / 20.0);
        }
    }

    /** Eating something grown or butchered on hot land doses its load (#2767); iodine tablets guard against dose (#2889). */
    @SubscribeEvent
    public void onEat(LivingEntityUseItemEvent.Finish e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        if (e.getItem().is(IodineGuard.TABLETS)) IodineGuard.take(p);
        LandContamination.eat(p, e.getItem());
    }

    /** What is crafted from loaded things carries their load (hot wheat into bread, scraped soil into coarse dirt). */
    @SubscribeEvent
    public void onCrafted(PlayerEvent.ItemCraftedEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer)) return;
        List<ItemStack> in = new ArrayList<>();
        for (int i = 0; i < e.getInventory().getContainerSize(); i++) {
            ItemStack s = e.getInventory().getItem(i);
            if (!s.isEmpty()) in.add(s);
        }
        LandContamination.carryFrom(e.getCrafting(), in);
    }

    /**
     * Livestock on hot land breed poorly: a pairing there fails by {@link Contamination#barren} (#2767). A newborn of
     * loaded parents carries part of their load ({@link GrazeDose#inherit}, #2814).
     */
    @SubscribeEvent
    public void onBreed(BabyEntitySpawnEvent e) {
        if (!(e.getParentA().level() instanceof ServerLevel level)) return;
        double chance = Contamination.barren(LandContamination.at(level, e.getParentA().blockPosition()));
        if (chance > 0 && level.getRandom().nextDouble() < chance) {
            e.setCanceled(true);
            return;
        }
        if (GrazeDose.bodied(e.getChild()) && e.getChild() instanceof Mob child && e.getParentA() instanceof Mob a
                && e.getParentB() instanceof Mob b)
            GrazeDose.inherit(child, a, b, LandContamination.now(level));
    }

    /**
     * Feeding livestock what it takes (its breeding food, when it will eat: an adult ready to pair, or a young one) clears
     * its body load faster on clean fodder and loads it on hot fodder (#2814). Read before the animal eats the item. Food
     * that rule misses (a horse healing, mod livestock's own feeding) counts if the stack shrinks ({@link FeedWatch}, #2817).
     */
    @SubscribeEvent
    public void onFeed(PlayerInteractEvent.EntityInteract e) {
        if (!(e.getLevel() instanceof ServerLevel level) || !GrazeDose.bodied(e.getTarget()) || !(e.getTarget() instanceof Mob a))
            return;   // mod livestock too (#2822)
        FeedWatch.offer(level, e.getEntity(), a, e.getHand(), e.getItemStack());
    }

    /** The tick after an offer: did the animal take it ({@link FeedWatch#settle}, #2817)? */
    @SubscribeEvent
    public void onPlayerTick(PlayerTickEvent.Post e) {
        if (e.getEntity() instanceof ServerPlayer p) FeedWatch.settle(p);
    }

    /** Icon and figure: the trefoil and the load each item carries. */
    @SubscribeEvent
    public void onTooltip(ItemTooltipEvent e) {
        double load = LandContamination.load(e.getItemStack());
        if (load < Contamination.FLOOR) return;
        e.getToolTip().add(Component.translatable("exile_core.contamination.load",
                String.format(Locale.ROOT, "%.2f", load)).withStyle(ChatFormatting.YELLOW));
    }
}
