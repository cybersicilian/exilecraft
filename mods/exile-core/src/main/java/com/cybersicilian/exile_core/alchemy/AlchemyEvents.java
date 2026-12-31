package com.cybersicilian.exile_core.alchemy;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.workshop.TextileRoom;
import com.cybersicilian.exile.rules.alchemy.BrewKind;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Alchemy's game events: brews ticking on players, flask charges refilled by kills (Alchemy tab: "charges, refilled
 * by kills, as in Path of Exile"), coatings worn off hit by hit, the Bramble flask, the removed brewing stand, and
 * the {@code /exile alchemy} debug commands.
 */
public final class AlchemyEvents {
    @SubscribeEvent
    public void onPlayerTick(PlayerTickEvent.Post e) {
        if (e.getEntity() instanceof ServerPlayer p) AlchemyEffects.tick(p);
    }

    /** A chunk reached a player: each Alchemist's Cauldron in it sends them their own fogged view (#2931). */
    @SubscribeEvent
    public void onChunkSent(net.neoforged.neoforge.event.level.ChunkWatchEvent.Sent e) {
        CauldronFog.onChunkSent(e);
    }

    @SubscribeEvent
    public void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) AlchemyEffects.restoreModifiers(p);
    }

    /** Death ends every active brew; the Ledger stays. */
    @SubscribeEvent
    public void onRespawn(PlayerEvent.PlayerRespawnEvent e) {
        if (!e.isEndConquered()) AlchemyEffects.data(e.getEntity()).clearActive();
        else if (e.getEntity() instanceof ServerPlayer p) AlchemyEffects.restoreModifiers(p);
    }

    /** Each kill of a hostile creature refills one charge in every flask the killer carries. */
    @SubscribeEvent
    public void onDeath(LivingDeathEvent e) {
        if (!(e.getSource().getEntity() instanceof ServerPlayer p) || !(e.getEntity() instanceof Enemy)) return;
        for (ItemStack s : p.getInventory().items) refill(s);
        for (ItemStack s : p.getInventory().offhand) refill(s);
    }

    private static void refill(ItemStack s) {
        if (!(s.getItem() instanceof BrewItem bi) || bi.kind() != BrewKind.FLASK) return;
        AlchemyComponents.Brew brew = BrewItem.brew(s);
        if (brew != null && brew.charges() < brew.maxCharges()) s.set(AlchemyRegistry.BREW.get(), brew.withCharges(brew.charges() + 1));
    }

    @SubscribeEvent
    public void onDamage(LivingDamageEvent.Post e) {
        LivingEntity victim = e.getEntity();
        if (victim.level().isClientSide()) return;
        if (e.getSource().is(DamageTypes.THORNS)) return;
        if (e.getSource().getEntity() instanceof LivingEntity attacker && e.getSource().getDirectEntity() == attacker) {
            ItemStack weapon = attacker.getMainHandItem();
            AlchemyComponents.Coating coating = weapon.get(AlchemyRegistry.COATING.get());
            if (coating != null) {
                AlchemyEffects.coatingHit(victim, coating);
                OilVerbs.hit(attacker, victim, coating);
                ProjectileCoatings.spend(weapon);   // a spent coating gives way to a Poisoner's second (#2929)
            }
            if (victim instanceof ServerPlayer p && !e.getSource().is(DamageTypeTags.IS_EXPLOSION)) {
                int bramble = AlchemyEffects.level(p, "bramble");
                if (bramble > 0) attacker.hurt(p.damageSources().thorns(p), bramble);
            }
        }
    }

    /** A dye on plain iron water belongs to the textile vat. An active brew and a clay pot stay in alchemy. */
    private static boolean mixingDye(PlayerInteractEvent.RightClickBlock e) {
        return e.getItemStack().getItem() instanceof DyeItem && !e.getEntity().isSecondaryUseActive()
                && BuiltInRegistries.BLOCK.getTagOrEmpty(TextileRoom.VATS).iterator().hasNext();
    }

    /** Let the normal dye interaction see the same measure of water even after placement converted the iron pot. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onDyeWater(PlayerInteractEvent.RightClickBlock e) {
        if (e.isCanceled() || e.getUseBlock() == TriState.FALSE || e.getUseItem() == TriState.FALSE
                || !(e.getLevel() instanceof ServerLevel level) || e.getEntity().isSpectator()
                || !level.getBlockState(e.getPos()).is(AlchemyRegistry.CAULDRON.get()) || !mixingDye(e)
                || !level.mayInteract(e.getEntity(), e.getPos())
                || !(level.getBlockEntity(e.getPos()) instanceof AlchemistCauldronBlockEntity be)
                || !be.plainWater()) return;
        level.setBlockAndUpdate(e.getPos(), Blocks.WATER_CAULDRON.defaultBlockState()
                .setValue(LayeredCauldronBlock.LEVEL, be.waterLevels()));
    }

    /**
     * Vanilla brewing is removed (Materials tab: one brewing method, the cauldron map). A vanilla cauldron (from an
     * old world, a structure or another mod) becomes the pack's Cauldron the first time it is used, keeping its water,
     * and the click goes on to the new block.
     */
    @SubscribeEvent
    public void onUseBlock(PlayerInteractEvent.RightClickBlock e) {
        BlockState state = e.getLevel().getBlockState(e.getPos());
        if (state.is(Blocks.BREWING_STAND)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.FAIL);
            if (e.getEntity() instanceof net.minecraft.server.level.ServerPlayer sp) Cue.no(sp, e.getPos(), Why.PLACE);   // brewing is the cauldron's
            return;
        }
        if (!state.is(BlockTags.CAULDRONS) || state.is(TextileRoom.VATS)) return;
        if (state.is(Blocks.WATER_CAULDRON) && mixingDye(e)) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        if (!(e.getLevel() instanceof ServerLevel level) || !(e.getEntity() instanceof ServerPlayer player)) return;
        BlockState now = convert(level, e.getPos(), state, player);
        ItemInteractionResult r = now.useItemOn(e.getItemStack(), level, player, e.getHand(), e.getHitVec());
        if (r == ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION && e.getHand() == InteractionHand.MAIN_HAND) {
            now.useWithoutItem(level, player, e.getHitVec());
        }
    }

    /** A vanilla cauldron placed by anything becomes the pack's Cauldron. */
    @SubscribeEvent
    public void onPlace(BlockEvent.EntityPlaceEvent e) {
        if (e.getLevel() instanceof ServerLevel level && e.getPlacedBlock().is(BlockTags.CAULDRONS)
                && !e.getPlacedBlock().is(TextileRoom.VATS)) {
            convert(level, e.getPos(), e.getPlacedBlock(), e.getEntity() instanceof ServerPlayer p ? p : null);
        }
    }

    /** Swaps a vanilla cauldron for the Cauldron; water stays (as many thirds as it had), lava and snow do not. */
    static BlockState convert(ServerLevel level, BlockPos pos, BlockState old, ServerPlayer player) {
        BlockState now = AlchemyRegistry.CAULDRON.get().defaultBlockState();
        level.setBlock(pos, now, Block.UPDATE_ALL);
        AlchemyTables.MapEntry water = AlchemyTables.map("water");
        if (old.is(Blocks.WATER_CAULDRON) && water != null && player != null
                && level.getBlockEntity(pos) instanceof AlchemistCauldronBlockEntity be) {
            be.fill(water, player);
            int thirds = old.getValue(LayeredCauldronBlock.LEVEL);
            for (int i = thirds; i < AlchemistCauldronBlockEntity.WATER_FULL; i++) be.drawWater();
        }
        return now;
    }

    @SubscribeEvent
    public void onCommands(RegisterCommandsEvent e) { register(e.getDispatcher()); }

    /** {@code /exile alchemy fill <map>} fills the cauldron you look at with any base (for testing bases not yet made). */
    static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("exile").then(Commands.literal("alchemy")
                .then(Commands.literal("fill").requires(s -> s.hasPermission(2))
                        .then(Commands.argument("map", StringArgumentType.word()).executes(ctx -> {
                            ServerPlayer p = ctx.getSource().getPlayerOrException();
                            String id = StringArgumentType.getString(ctx, "map");
                            AlchemyTables.MapEntry m = AlchemyTables.map(id);
                            if (m == null) {
                                ctx.getSource().sendFailure(Component.translatable("exile_core.alchemy.unknown_map", id));
                                return 0;
                            }
                            HitResult hit = p.pick(5, 0, false);
                            if (hit instanceof BlockHitResult bh
                                    && p.level().getBlockEntity(bh.getBlockPos()) instanceof AlchemistCauldronBlockEntity be) {
                                be.reset();
                                be.fill(m, p);
                                ctx.getSource().sendSuccess(() -> Component.translatable("exile_core.alchemy.filled",
                                        Component.translatable("exile_core.alchemy.map." + id)), false);
                                return 1;
                            }
                            ctx.getSource().sendFailure(Component.translatable("exile_core.alchemy.look_at_cauldron"));
                            return 0;
                        })))
                .then(Commands.literal("ledger").executes(ctx -> {
                    ServerPlayer p = ctx.getSource().getPlayerOrException();
                    AlchemyData data = AlchemyEffects.data(p);
                    ctx.getSource().sendSuccess(() -> Component.literal("Ledger: " + String.join(", ", data.ledger())
                            + "\nElements: " + String.join(", ", data.elements())), false);
                    return 1;
                }))));
    }
}
