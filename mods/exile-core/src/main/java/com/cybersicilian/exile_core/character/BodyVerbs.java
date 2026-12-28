package com.cybersicilian.exile_core.character;

import com.cybersicilian.exile.rules.character.TraitBalance;
import static com.cybersicilian.exile_core.character.CharacterVerbs.DRY;
import static com.cybersicilian.exile_core.character.CharacterVerbs.FED_BY_DEATH;
import static com.cybersicilian.exile_core.character.CharacterVerbs.GRAZER;
import static com.cybersicilian.exile_core.character.CharacterVerbs.MANDIBLES;
import static com.cybersicilian.exile_core.character.CharacterVerbs.NINE_LIVES;
import static com.cybersicilian.exile_core.character.CharacterVerbs.SET_PACE;
import static com.cybersicilian.exile_core.character.CharacterVerbs.STONE_FLESH;
import static com.cybersicilian.exile_core.character.CharacterVerbs.UNMENDABLE;

import com.cybersicilian.exile.rules.alchemy.BrewKind;
import com.cybersicilian.exile.rules.body.Sickness;
import com.cybersicilian.exile_core.alchemy.BrewItem;
import com.cybersicilian.exile_core.body.ExileBody;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.hints.ExileHints;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PotionItem;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.living.LivingHealEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/** The species verbs that change what a body takes and mends by ({@link CharacterVerbs} holds their ids). */
final class BodyVerbs {
    static final int LIVES = 9;
    /** What a life taken back leaves: one heart. */
    static final float LIFE_LEFT = 2f;
    /** A kill's mending: this share of the dead's health, at most three hearts. */
    static final float DEATH_SHARE = 0.2f, DEATH_MOST = 6f;
    /** How fast a Myrmid's bare hands dig: as stone, and once hardened as iron and as diamond. */
    static final float STONE_SPEED = 4f, IRON_SPEED = 6f, DIAMOND_SPEED = 8f;
    private static final List<Holder<MobEffect>> PACE = List.of(MobEffects.MOVEMENT_SPEED, MobEffects.MOVEMENT_SLOWDOWN,
            MobEffects.DIG_SPEED, MobEffects.DIG_SLOWDOWN);
    private static final List<TagKey<Item>> FLESH = List.of(ItemTags.MEAT, ItemTags.FISHES, Tags.Items.FOODS_RAW_MEAT,
            Tags.Items.FOODS_COOKED_MEAT, Tags.Items.FOODS_RAW_FISH, Tags.Items.FOODS_COOKED_FISH);

    /** Among the first, so no other listener (drops, kill cams, meters) acts on a death a cat's life takes back. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onDeath(LivingDeathEvent e) {
        if (e.isCanceled() || !(e.getEntity() instanceof ServerPlayer p) || p instanceof FakePlayer) return;
        if (!Characters.has(p, NINE_LIVES) || e.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        CharacterData d = p.getData(Characters.DATA);
        if (d.livesSpent >= LIVES || !RescuePolicy.available(e, p)) return;
        d.livesSpent++;
        RescuePolicy.save(e, p, LIFE_LEFT, RescuePolicy.Source.LIVES);
        Cue.burst(p.serverLevel(), p.position().add(0, 1, 0), SoundEvents.CAT_HISS, 0.8f, 0.9f, ParticleTypes.SOUL, 12 + LIVES - d.livesSpent);
        ExileHints.fire(p, "exile_core:character", d.livesSpent >= LIVES ? "last_life" : "nine_lives");
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onKill(LivingDeathEvent e) {
        if (e.isCanceled()) return;
        if (!(e.getSource().getEntity() instanceof ServerPlayer p) || p == e.getEntity() || !Characters.has(p, FED_BY_DEATH)) return;
        float heal = Math.min(DEATH_MOST, e.getEntity().getMaxHealth() * DEATH_SHARE);
        ExileBody.restore(p, heal);
        if (Characters.has(p, OddVerbs.IDLE_MENDING)) {
            CharacterData d = p.getData(Characters.DATA);
            d.deathReserve = TraitBalance.bank(d.deathReserve, heal);
        }
        Cue.motes(p.serverLevel(), p.position().add(0, 1, 0), ParticleTypes.SOUL, 4, 0.3);
    }

    /** One recovery pulse per recipient per two seconds, however many sources are nearby. */
    static boolean pulse(ServerPlayer p, boolean idle) {
        if (!StrikeVerbs.ready(p, "recovery_pulse")) return false;
        boolean needsKill = Characters.has(p, UNMENDABLE);
        if (needsKill && !idle) return false;
        CharacterData d = p.getData(Characters.DATA);
        float amount = TraitBalance.idlePulse(needsKill, d.deathReserve, idle && Characters.has(p, CharacterVerbs.KNITTING)
                && !CharacterVerbs.fed(p));
        if (amount <= 0) return false;
        double healed = needsKill ? ExileBody.restore(p, amount) : ExileBody.knit(p, amount);
        if (healed <= 0) return false;
        if (needsKill) d.deathReserve = Math.max(0, d.deathReserve - (float) healed);
        StrikeVerbs.spend(p, "recovery_pulse", 40);
        return true;
    }

    /** Nothing but a kill mends the dead: every other heal stops here (body treatments in {@link ExileBody}). */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onHeal(LivingHealEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && !ExileBody.knitting() && Characters.has(p, UNMENDABLE)) e.setCanceled(true);
    }

    @SubscribeEvent
    public void onEffect(MobEffectEvent.Applicable e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        Holder<MobEffect> fx = e.getEffectInstance().getEffect();
        boolean stone = (fx.is(MobEffects.POISON) || fx.is(MobEffects.WITHER)) && Characters.has(p, STONE_FLESH);
        boolean pace = PACE.stream().anyMatch(fx::is) && Characters.has(p, SET_PACE);
        if (stone || pace) e.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
    }

    @SubscribeEvent
    public void onTeleport(EntityTeleportEvent e) {
        if (e instanceof EntityTeleportEvent.TeleportCommand || e instanceof EntityTeleportEvent.SpreadPlayersCommand) return;
        if (!(e.getEntity() instanceof ServerPlayer p) || !Characters.has(p, SET_PACE)) return;
        e.setCanceled(true);
        Cue.no(p, Why.TURNED);
    }

    /** A dry throat takes no brew: the bottle knocks at the lips. */
    @SubscribeEvent
    public void onDrink(LivingEntityUseItemEvent.Start e) {
        if (!(e.getEntity() instanceof Player p) || !Characters.has(p, DRY) || !brew(e.getItem())) return;
        e.setCanceled(true);
        if (p instanceof ServerPlayer sp) Cue.no(sp, Why.TURNED);
    }

    private static boolean brew(ItemStack stack) {
        return stack.getItem() instanceof PotionItem
                || stack.getItem() instanceof BrewItem b && (b.kind() == BrewKind.FLASK || b.kind() == BrewKind.DRAUGHT);
    }

    @SubscribeEvent
    public void onEaten(LivingEntityUseItemEvent.Finish e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !Characters.has(p, GRAZER)) return;
        if (FLESH.stream().anyMatch(e.getItem()::is)) ExileBody.sicken(p, Sickness.FOOD_POISONING, 0.5);
    }

    /** How fast bare mandibles dig this, as the pick or shovel they have hardened to would; 0 when they can't. */
    private static float digs(Player p, BlockState state) {
        if (!p.getMainHandItem().isEmpty() || !state.is(BlockTags.MINEABLE_WITH_PICKAXE) && !state.is(BlockTags.MINEABLE_WITH_SHOVEL)
                || !Characters.has(p, MANDIBLES)) return 0;
        if (Characters.has(p, PeopleVerbs.DIAMOND_MANDIBLES)) return state.is(BlockTags.INCORRECT_FOR_DIAMOND_TOOL) ? 0 : DIAMOND_SPEED;
        if (Characters.has(p, PeopleVerbs.IRON_MANDIBLES)) return state.is(BlockTags.INCORRECT_FOR_IRON_TOOL) ? 0 : IRON_SPEED;
        return state.is(BlockTags.INCORRECT_FOR_STONE_TOOL) ? 0 : STONE_SPEED;
    }

    @SubscribeEvent
    public void onHarvest(PlayerEvent.HarvestCheck e) {
        if (digs(e.getEntity(), e.getTargetBlock()) > 0) e.setCanHarvest(true);
    }

    @SubscribeEvent
    public void onDig(PlayerEvent.BreakSpeed e) {
        float speed = digs(e.getEntity(), e.getState());
        if (speed > 0) e.setNewSpeed(e.getNewSpeed() * speed);
    }
}
