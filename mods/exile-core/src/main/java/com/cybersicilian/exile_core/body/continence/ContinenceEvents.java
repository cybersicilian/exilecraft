package com.cybersicilian.exile_core.body.continence;

import com.cybersicilian.exile.rules.Food;
import com.cybersicilian.exile.rules.body.Continence;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.food.FoodEvents;
import com.cybersicilian.exile_core.food.FoodStacks;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ComposterBlock;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Continence in play. Eating, drinking (anything drunk: water, milk, tea, flasks) and time fill the meter. To go,
 * sneak and use an empty hand on a composter (the composting toilet: the waste goes in as compost layers, and what
 * doesn't fit drops as night soil) or, once you need to, on open ground (night soil drops there). At full you have an
 * accident: night soil at your feet and Soiled until you wash in water or rain.
 */
public final class ContinenceEvents {
    public static final Continence.Config CFG = Continence.Config.DEFAULTS;
    static final ResourceLocation URGENT_ID = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "continence_urgent");
    /** The composter's last fillable level; at 7 it waits a moment and turns to bone meal (level 8). */
    static final int COMPOSTER_FULL = 7;

    public static ContinenceState state(ServerPlayer p) { return p.getData(ExileContinence.STATE); }

    @SubscribeEvent
    public void onConsumed(LivingEntityUseItemEvent.Finish event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        ItemStack used = event.getItem();
        Food food = FoodStacks.food(used);
        boolean drink = used.getUseAnimation() == UseAnim.DRINK;
        if (food == null && !drink) return;
        Continence meter = state(p).meter;
        if (food != null) meter.ate(food.calories(), CFG);
        if (drink) meter.drank(CFG);
        update(p);
    }

    @SubscribeEvent
    public void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || p.isCreative() || p.isSpectator()) return;
        if (p.tickCount % 20 != 0) return;
        state(p).meter.tick(1, CFG);
        if (p.hasEffect(ExileContinence.SOILED) && p.isInWaterRainOrBubble()) {
            p.removeEffect(ExileContinence.SOILED);
            p.displayClientMessage(Component.translatable("exile_core.continence.washed"), true);
        }
        update(p);
    }

    @SubscribeEvent
    public void onUse(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != InteractionHand.MAIN_HAND || !(event.getEntity() instanceof ServerPlayer p)) return;
        if (!p.isShiftKeyDown() || !p.getMainHandItem().isEmpty()) return;
        BlockPos pos = event.getPos();
        BlockState state = event.getLevel().getBlockState(pos);
        Continence meter = state(p).meter;
        if (state.is(Blocks.COMPOSTER)) {
            if (state.getValue(ComposterBlock.LEVEL) >= COMPOSTER_FULL) return;   // full or ready: vanilla's
            if (!meter.canGo(CFG)) {
                p.displayClientMessage(Component.translatable("exile_core.continence.not_yet"), true);
                return;
            }
            claim(event, p);
            goIntoComposter(p, pos, state);
        } else if (event.getFace() == Direction.UP && state.is(ExileContinence.GROUND)
                && meter.stage(CFG) != Continence.Stage.FINE && event.getLevel().getBlockState(pos.above()).canBeReplaced()) {
            claim(event, p);
            goOnGround(p, pos.above());
        }
    }

    private static void claim(PlayerInteractEvent.RightClickBlock event, ServerPlayer p) {
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        p.swing(InteractionHand.MAIN_HAND, true);
    }

    /** Goes into a composter below its full level; returns the layers added. Spare waste drops as night soil. */
    public static int goIntoComposter(ServerPlayer p, BlockPos pos, BlockState state) {
        ServerLevel level = p.serverLevel();
        int waste = state(p).meter.relieve(CFG);
        if (waste == 0) return 0;
        int was = state.getValue(ComposterBlock.LEVEL);
        int add = Math.max(0, Math.min(waste, COMPOSTER_FULL - was));
        if (add > 0) {
            BlockState next = state.setValue(ComposterBlock.LEVEL, was + add);
            level.setBlock(pos, next, Block.UPDATE_ALL);
            level.gameEvent(GameEvent.BLOCK_CHANGE, pos, GameEvent.Context.of(p, next));
            if (was + add == COMPOSTER_FULL) level.scheduleTick(pos, next.getBlock(), 20);
            level.levelEvent(LevelEvent.COMPOSTER_FILL, pos, 1);
        }
        if (waste > add) Block.popResource(level, pos.above(), nightSoil(waste - add));
        p.displayClientMessage(Component.translatable("exile_core.continence.relieved_composter"), true);
        update(p);
        return add;
    }

    /** Goes into a toilet; returns the night soil it now holds. What doesn't fit spills out of the front. */
    public static int goIntoToilet(ServerPlayer p, BlockPos pos, BlockState state) {
        if (!state(p).meter.canGo(CFG)) {
            p.displayClientMessage(Component.translatable("exile_core.continence.not_yet"), true);
            return state.getValue(ToiletBlock.NIGHT_SOIL);
        }
        ServerLevel level = p.serverLevel();
        int waste = state(p).meter.relieve(CFG);
        int was = state.getValue(ToiletBlock.NIGHT_SOIL);
        int now = Math.min(ToiletBlock.CAPACITY, was + waste);
        level.setBlock(pos, state.setValue(ToiletBlock.NIGHT_SOIL, now), Block.UPDATE_ALL);
        if (was + waste > now) {
            Block.popResourceFromFace(level, pos, state.getValue(ToiletBlock.FACING), nightSoil(was + waste - now));
        }
        level.playSound(null, pos, SoundEvents.DECORATED_POT_INSERT, SoundSource.BLOCKS, 1.0f, 0.7f);
        p.displayClientMessage(Component.translatable(was + waste > now
                ? "exile_core.continence.toilet_overflow" : "exile_core.continence.relieved_toilet"), true);
        update(p);
        return now;
    }

    /** Goes on open ground: the night soil lands at {@code at}. */
    public static void goOnGround(ServerPlayer p, BlockPos at) {
        int waste = state(p).meter.relieve(CFG);
        if (waste == 0) return;
        Block.popResource(p.serverLevel(), at, nightSoil(waste));
        p.serverLevel().playSound(null, at, SoundEvents.ROOTED_DIRT_PLACE, SoundSource.PLAYERS, 0.8f, 0.8f);
        p.displayClientMessage(Component.translatable("exile_core.continence.relieved_ground"), true);
        update(p);
    }

    /** An accident: the meter empties at your feet and you are soiled until you wash. */
    public static void accident(ServerPlayer p) {
        int waste = state(p).meter.accident(CFG);
        Block.popResource(p.serverLevel(), p.blockPosition(), nightSoil(waste));
        p.addEffect(new MobEffectInstance(ExileContinence.SOILED, (int) (CFG.soiledSeconds() * 20)));
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.MUD_STEP, SoundSource.PLAYERS, 1.0f, 0.6f);
        p.displayClientMessage(Component.translatable("exile_core.continence.accident"), true);
    }

    static ItemStack nightSoil(int count) { return new ItemStack(ExileContinence.NIGHT_SOIL.get(), count); }

    /** After any change: an accident at full, a warning when the stage rises, the urgent slowdown and the HUD. */
    public static void update(ServerPlayer p) {
        ContinenceState s = state(p);
        if (s.meter.full()) accident(p);
        Continence.Stage stage = s.meter.stage(CFG);
        if (stage.ordinal() > s.told.ordinal()) {
            p.displayClientMessage(Component.translatable("exile_core.continence." + stage.name().toLowerCase(Locale.ROOT)), true);
        }
        s.told = stage;
        FoodEvents.setModifier(p.getAttribute(Attributes.MOVEMENT_SPEED), URGENT_ID, -s.meter.slowdown(CFG),
                AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        float fill = (float) s.meter.fill();
        if (!(p instanceof FakePlayer) && Math.abs(fill - s.synced) >= 0.01f) {
            s.synced = fill;
            PacketDistributor.sendToPlayer(p, new ContinenceSync(fill));
        }
    }
}
