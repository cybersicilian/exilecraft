package com.cybersicilian.exile_legends.emporium;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.artefact.Artefacts;
import com.cybersicilian.exile_core.cue.Talker;
import java.util.List;
import net.minecraft.world.item.ItemStack;
import javax.annotation.Nullable;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.LookAtTradingPlayerGoal;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.Level;

/**
 * Rhev Boul, a foul little gremlin who keeps the Emporium of Mystical Supplies and Sundries. He stands behind his
 * counter and never leaves it, talks fast, deals faster, and sells what the visit was stocked with
 * ({@link RhevStock}) through the pack's shop window. He never picks a fight. A player who tries to hurt him
 * gets one snap of his fingers ({@link RhevSnap}).
 */
public class RhevBoulEntity extends AbstractVillager implements Talker {
    public RhevBoulEntity(EntityType<? extends AbstractVillager> type, Level level) {
        super(type, level);
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 20).add(Attributes.MOVEMENT_SPEED, 0);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(1, new LookAtTradingPlayerGoal(this));
        goalSelector.addGoal(2, new LookAtPlayerGoal(this, Player.class, 10.0F));
    }

    /** The seed of the visit his shelves were stocked for; 0 before any. */
    long stockSeed;
    private List<ItemStack> gallery = List.of();
    private long nextPitch;
    private int nextLot;

    List<ItemStack> gallery() { return gallery; }

    void showStock(ServerLevel level) {
        if (gallery.isEmpty()) gallery = HeirloomGallery.collect(level.getServer(), stockSeed);
        for (MerchantOffer offer : getOffers()) {
            if (!offer.isOutOfStock() && Artefacts.refuses(level.getServer(), offer.getResult())) {
                offer.setToOutOfStock();
            }
        }
        EmporiumDisplays.sync(level, getOffers(), gallery);
    }

    void welcome() {
        Cue.say(this, line("again", 4));
        nextPitch = level().getGameTime() + 300;
    }

    void patter(long now) {
        if (nextPitch == 0) nextPitch = now + 400;
        if (isTrading() || now < nextPitch) return;
        nextPitch = now + 480 + getRandom().nextInt(241);
        var offers = getOffers();
        for (int i = 0; i < offers.size(); i++) {
            var offer = offers.get(Math.floorMod(nextLot++, offers.size()));
            if (!offer.isOutOfStock()) {
                Cue.say(this, RhevTalk.pitch(this, offer.getResult()));
                return;
            }
        }
    }

    /** Replaces the stock with a new visit's. */
    void restock(MerchantOffers stock, long seed) {
        MerchantOffers offers = getOffers();
        offers.clear();
        offers.addAll(stock);
        stockSeed = seed;
        gallery = List.of();
        nextPitch = 0;
        nextLot = 0;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putLong("StockSeed", stockSeed);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        stockSeed = tag.getLong("StockSeed");
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND || !isAlive() || isTrading()) return super.mobInteract(player, hand);
        if (player instanceof ServerPlayer sp && RhevTalk.current(this, sp)) {
            if (sp.isSecondaryUseActive()) RhevTalk.open(this, sp, line("greet", 8));
            else trade(sp);
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    void trade(ServerPlayer player) {
        if (isTrading()) {
            Cue.say(this, line("busy", 2));
            return;
        }
        if (getOffers().stream().allMatch(MerchantOffer::isOutOfStock)) {
            RhevTalk.open(this, player, line("sold_out", 8));
            return;
        }
        nextPitch = level().getGameTime() + 300;
        Cue.say(this, line("greet", 8));
        BoulMarket.send(this, player, -1, "");
    }

    @Override
    public void choose(ServerPlayer player, String option) {
        if (RhevTalk.current(this, player)) RhevTalk.answer(this, player, option);
    }

    /** One of a kind of Rhev's lines, at random: {@code message.exile_legends.rhev.<kind>.<n>}. */
    Component line(String kind, int variants) {
        return Component.translatable("message.exile_legends.rhev." + kind + "." + getRandom().nextInt(variants));
    }

    @Override
    protected void updateTrades() {
        // Stocked per visit by EmporiumVisits; nothing grows back between.
    }

    @Override
    protected void rewardTradeXp(MerchantOffer offer) {
        // No vanilla XP in this pack. He has something to say about it, though.
        if (level() instanceof ServerLevel shop) showStock(shop);
        nextPitch = level().getGameTime() + 380;
        Cue.say(this, line("sold", 6));
    }

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        return EmporiumRoom.inside(level()) || !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
    }

    private int snapStart = -100;

    @Override
    public void handleEntityEvent(byte event) {
        if (event == RhevSnap.RAISE_HAND) snapStart = tickCount;
        else super.handleEntityEvent(event);
    }

    float snapAge(float age) { return age - snapStart; }

    // An attack counts before the weapon rolls damage, even if the roll would be zero.
    @Override
    public boolean skipAttackInteraction(Entity attacker) {
        if (attacker instanceof ServerPlayer player) RhevSnap.attempt(this, player);
        return true;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        // For indirect hits getEntity is the shooter, not the projectile.
        if (source.getEntity() instanceof ServerPlayer player) {
            RhevSnap.attempt(this, player);
            return false;
        }
        return !isInvulnerableTo(source) && super.hurt(source, amount);
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public boolean showProgressBar() {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Nullable
    @Override
    public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob other) {
        return null;
    }

    @Override
    public SoundEvent getNotifyTradeSound() {
        return SoundEvents.WANDERING_TRADER_YES;
    }

    @Override
    protected SoundEvent getTradeUpdatedSound(boolean yes) {
        return yes ? SoundEvents.WANDERING_TRADER_YES : SoundEvents.WANDERING_TRADER_NO;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.WANDERING_TRADER_AMBIENT;
    }
}
