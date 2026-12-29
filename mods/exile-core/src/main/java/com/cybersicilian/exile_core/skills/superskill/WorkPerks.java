package com.cybersicilian.exile_core.skills.superskill;

import com.cybersicilian.exile.rules.Stockpiles;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.house.HouseData;
import com.cybersicilian.exile_core.storage.StockpileData;
import com.cybersicilian.exile_core.storage.StockpileService;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.item.ItemTossEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * Artisan's perks (a sitting at the bench), Architect's (your home), Industrialist's (machines, containers and blasts)
 * and Collector's (things on the ground). Builder's Reach is an attribute: {@code SkillEffects} sets it.
 */
public final class WorkPerks {
    /** Harm from falling blocks and moving machinery. */
    static final TagKey<DamageType> MACHINERY = TagKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "machinery"));
    static final int SWING = 5, QUICK = 1200, HOUR = 72_000;
    static final double SITTING = 4, WORKSHOP = 8, HOME = 64;
    /** A house's scan holds its rooms' insides; its walls, floor and roof stand this far out. */
    static final int WALLS = 2;

    // ---- Artisan ------------------------------------------------------------------------------------------------

    /** Things made in a row without walking off. */
    private record Sitting(BlockPos at, int made) {}

    private static final Map<ServerPlayer, Sitting> SITTINGS = new java.util.WeakHashMap<>();

    @SubscribeEvent
    public void checkStation(net.neoforged.neoforge.event.tick.PlayerTickEvent.Post event) {
        if (SITTINGS.isEmpty() || !(event.getEntity() instanceof ServerPlayer p)) return;
        var s = SITTINGS.get(p);
        if (s != null && !s.at.closerThan(p.blockPosition(), SITTING)) SITTINGS.remove(p);
    }

    @SubscribeEvent
    public void changeLevel(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerChangedDimensionEvent event) {
        SITTINGS.remove(event.getEntity());
    }

    static void listen() {
        com.cybersicilian.exile_core.character.CharacterVerbs.sight(WorkPerks::newFinds);
        ExileXp.onTrained((p, skill) -> {
            if (!FolkPerks.under(skill, "artisan") || !SuperPerks.has(p, "artisan.in_the_swing")) return;
            Sitting s = SITTINGS.get(p);
            int made = s != null && s.at.closerThan(p.blockPosition(), SITTING) ? s.made + 1 : 1;
            if (made < SWING) {
                SITTINGS.put(p, new Sitting(made == 1 ? p.blockPosition() : s.at, made));
                return;
            }
            SITTINGS.remove(p);
            quicken(p);
            if (!SuperPerks.has(p, "artisan.full_workshop")) return;
            for (Player other : p.level().players()) if (other != p && other.distanceToSqr(p) <= WORKSHOP * WORKSHOP) quicken(other);
        });
    }

    private static void quicken(Player p) { p.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, QUICK, 0, false, false, true)); }

    // ---- Architect ----------------------------------------------------------------------------------------------

    /** Whether {@code pos} is part of the player's own home, walls and roof included. */
    static boolean home(ServerPlayer p, Level level, BlockPos pos) {
        HouseData.House h = HouseData.get(p.server).of(Characters.id(p));
        if (h == null || !h.found() || h.bounds.length < 6 || !level.dimension().location().toString().equals(h.dimension)) return false;
        int[] b = h.bounds;
        return pos.getX() >= b[0] - WALLS && pos.getX() <= b[3] + WALLS && pos.getY() >= b[1] - WALLS
                && pos.getY() <= b[4] + WALLS && pos.getZ() >= b[2] - WALLS && pos.getZ() <= b[5] + WALLS;
    }

    /** Taken Down Whole: the block itself, when it would have dropped something else or nothing. */
    @SubscribeEvent
    public void onHomeBroken(BlockDropsEvent e) {
        BlockState s = e.getState();
        if (e.getBlockEntity() != null || s.is(Tags.Blocks.ORES) || s.getPistonPushReaction() == PushReaction.DESTROY
                || s.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF) || s.hasProperty(BlockStateProperties.BED_PART)
                || !(s.getBlock().asItem() instanceof BlockItem item) || item.getBlock() != s.getBlock()
                || !SuperPerks.has(e.getBreaker(), "architect.taken_down_whole")
                || !home((ServerPlayer) e.getBreaker(), e.getLevel(), e.getPos())) return;
        for (ItemEntity d : e.getDrops()) if (d.getItem().is(item)) return;
        e.getDrops().clear();
        e.setDroppedExperience(0);
        BlockPos at = e.getPos();
        e.getDrops().add(new ItemEntity(e.getLevel(), at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, new ItemStack(item)));
    }

    /** Built to Last and Controlled Blast: what a blast near these players leaves standing. */
    @SubscribeEvent
    public void onBlast(ExplosionEvent.Detonate e) {
        if (!(e.getLevel() instanceof ServerLevel level)) return;
        var at = e.getExplosion().center();
        for (ServerPlayer p : level.players()) {
            if (p.distanceToSqr(at) <= HOME * HOME && SuperPerks.has(p, "architect.built_to_last")) {
                e.getAffectedBlocks().removeIf(b -> home(p, level, b));
            }
            if (p.distanceToSqr(at) <= SuperPerks.COMPANY * SuperPerks.COMPANY && SuperPerks.has(p, "industrialist.controlled_blast")) {
                e.getAffectedBlocks().removeIf(b -> level.getBlockEntity(b) != null);
                e.getAffectedEntities().removeIf(x -> x instanceof ItemEntity);
            }
        }
    }

    // ---- Industrialist ------------------------------------------------------------------------------------------

    @SubscribeEvent
    public void onCrushed(LivingIncomingDamageEvent e) {
        if (e.getSource().is(MACHINERY) && SuperPerks.has(e.getEntity(), "industrialist.hard_hat")) e.setCanceled(true);
    }

    /**
     * Straight in the Bin: what you break goes into the store you stand on; what doesn't fit drops. Chests are
     * items-only, so the container under your feet takes items first. The yard can pile blocks or crate loose goods.
     */
    @SubscribeEvent(priority = EventPriority.LOW)
    public void onBroken(BlockDropsEvent e) {
        if (e.getDrops().isEmpty() || e.getBreaker() == null || !SuperPerks.has(e.getBreaker(), "industrialist.straight_in_the_bin")) return;
        ServerLevel level = e.getLevel();
        var bin = level.getCapability(Capabilities.ItemHandler.BLOCK, e.getBreaker().getOnPos(), Direction.UP);
        StockpileData piles = StockpileData.get(level);
        Stockpiles.Area pile = piles.containing(e.getBreaker().blockPosition());
        if (bin == null && pile == null) return;
        for (ItemEntity d : List.copyOf(e.getDrops())) {
            ItemStack left = d.getItem();
            if (bin != null) left = ItemHandlerHelper.insertItemStacked(bin, left, false);
            if (pile != null && !left.isEmpty()) {
                int top = pile.y() + Math.max(piles.cap(pile), pile.height()) - 1;
                left = StockpileService.INSTANCE.put(level, new BlockPos(pile.minX(), pile.y(), pile.minZ()),
                        new BlockPos(pile.maxX(), top, pile.maxZ()), left, false);
            }
            if (left.isEmpty()) e.getDrops().remove(d);
            else d.setItem(left);
        }
    }

    // ---- Collector ----------------------------------------------------------------------------------------------

    /** The same drop may be a first discovery for just one of two onlookers. */
    private static List<ItemEntity> newFinds(ServerPlayer p) {
        if (!SuperPerks.has(p, "collector.eye_for_it")) return List.of();
        double range = SuperPerks.COMPANY;
        return p.serverLevel().getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(range),
                drop -> drop.isAlive() && !drop.getItem().isEmpty() && p.distanceToSqr(drop) <= range * range
                        && p.getStats().getValue(Stats.ITEM_PICKED_UP.get(drop.getItem().getItem())) == 0);
    }

    /** Clear the Shelves: a chest's or barrel's contents go to whoever breaks it, as far as they can carry them. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onShelfBroken(BlockEvent.BreakEvent e) {
        if (!(e.getState().is(Tags.Blocks.CHESTS) || e.getState().is(Tags.Blocks.BARRELS))
                || !SuperPerks.has(e.getPlayer(), "collector.clear_the_shelves")
                || !(e.getLevel().getBlockEntity(e.getPos()) instanceof BaseContainerBlockEntity box) || !box.canOpen(e.getPlayer())) return;
        if (box instanceof RandomizableContainerBlockEntity loot) loot.unpackLootTable(e.getPlayer());
        for (int i = 0; i < box.getContainerSize(); i++) {
            ItemStack held = box.removeItemNoUpdate(i);
            if (held.isEmpty()) continue;
            e.getPlayer().getInventory().add(held);
            if (!held.isEmpty()) box.setItem(i, held);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public void onToss(ItemTossEvent e) {
        if (!SuperPerks.has(e.getPlayer(), "collector.handle_with_care")) return;
        e.getEntity().lifespan = HOUR;
        e.getEntity().setInvulnerable(true);
    }
}
