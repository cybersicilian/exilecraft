package com.cybersicilian.exile_core.spellcraft;

import com.cybersicilian.exile_core.event.EntityTicks;
import com.cybersicilian.exile.rules.spellcraft.Casting;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.alchemy.AlchemyEffects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Fallen stars and mana flasks (Terraria; docs/progression/spellcraft.md, Casting feel). On a clear night Resonium
 * motes fall in the open near players and fade at dawn. One, used, refills the bar a fixed amount
 * ({@link Casting#STAR_REFILL}); three make a mana flask in Core alchemy (the {@code fallen_star} ingredient leads to
 * the {@code mana_flask} nodes). A mana flask's Resonance waits in {@code AlchemyData} until this hands it to the bar,
 * and brings mana sickness: spells do {@link Casting#SICK_DAMAGE} of their damage for a while, so flasks don't chain.
 * One star in {@link #CRYSTAL_ONE_IN} lands as a Mana Crystal: used, it raises the bar for good, one Focus raise up to
 * {@link com.cybersicilian.exile.rules.Attribute#MOST} (Ian, 2026-12-09: the pools grow from items, never from levels;
 * {@code vitals/Vitals}). It fades at dawn like a star.
 */
public final class FallenStars {
    private FallenStars() {}

    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCore.MODID);
    static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, ExileCore.MODID);

    public static final DeferredItem<Item> STAR = ITEMS.registerItem("fallen_star", StarItem::new,
            new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON));
    public static final DeferredItem<Item> CRYSTAL = ITEMS.registerItem("mana_crystal", CrystalItem::new,
            new Item.Properties().stacksTo(16).rarity(Rarity.RARE));

    /** One fallen star in this many lands as a Mana Crystal. */
    public static final int CRYSTAL_ONE_IN = 20;

    public static final DeferredHolder<MobEffect, MobEffect> MANA_SICKNESS =
            EFFECTS.register("mana_sickness", () -> new StainEffects.StainEffect(MobEffectCategory.HARMFUL, 0x6E5BA8));

    /** Ticks between each player's chances at a star: Casting's chance is per minute. */
    private static final int MINUTE = 1200;
    /** How often a waiting mana flask's Resonance is handed to the bar. */
    private static final int DRAIN_EVERY = 10;

    static void init(IEventBus modBus) {
        ITEMS.register(modBus);
        EFFECTS.register(modBus);
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.INGREDIENTS) {
                e.accept(STAR.get());
                e.accept(CRYSTAL.get());
            }
        });
        NeoForge.EVENT_BUS.addListener(FallenStars::playerTick);
        EntityTicks.server(ItemEntity.class, FallenStars::starTick);
    }

    /** Whether spells cast by {@code e} are weakened by a mana flask. */
    public static boolean sick(LivingEntity e) { return e.hasEffect(MANA_SICKNESS); }

    /** A spell's damage after mana sickness. */
    public static float afterSickness(LivingEntity caster, float damage) {
        return caster == null ? damage : Casting.sickDamage(damage, sick(caster));
    }

    private static void playerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !(p.level() instanceof ServerLevel level)) return;
        if (p.tickCount % DRAIN_EVERY == 0) drainFlask(p);
        if ((p.tickCount + p.getId()) % MINUTE == 0) maybeDrop(level, p);
    }

    /** Hands a drunk mana flask's Resonance to the bar, with mana sickness. Without a bar the flask's store waits. */
    public static void drainFlask(ServerPlayer p) {
        if (Spellcraft.body() == SpellBody.NONE) return;
        double m = AlchemyEffects.data(p).takeMana();
        if (m <= 0) return;
        Spellcraft.body().addMana(p, (float) m);
        p.addEffect(new MobEffectInstance(MANA_SICKNESS, Casting.SICK_TICKS));
    }

    private static void maybeDrop(ServerLevel level, ServerPlayer p) {
        boolean clear = !level.isRaining() && !level.isThundering();
        boolean night = level.isNight() && level.dimensionType().hasSkyLight();
        boolean open = level.canSeeSky(p.blockPosition());
        RandomSource r = p.getRandom();
        if (r.nextDouble() >= Casting.starChancePerMinute(clear, night, open)) return;
        double a = r.nextDouble() * Math.PI * 2, d = 8 + r.nextDouble() * 16;
        BlockPos column = BlockPos.containing(p.getX() + Math.cos(a) * d, p.getY(), p.getZ() + Math.sin(a) * d);
        if (!level.isLoaded(column)) return;
        BlockPos at = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);
        drop(level, at, r.nextInt(CRYSTAL_ONE_IN) == 0);
    }

    /** A star lands at {@code at}: glowing, and it stays until dawn or a player picks it up. */
    public static ItemEntity drop(ServerLevel level, BlockPos at) { return drop(level, at, false); }

    /** {@link #drop}, as a Mana Crystal when {@code crystal}. */
    public static ItemEntity drop(ServerLevel level, BlockPos at, boolean crystal) {
        ItemEntity star = new ItemEntity(level, at.getX() + .5, at.getY() + .2, at.getZ() + .5,
                new ItemStack(crystal ? CRYSTAL.get() : STAR.get()));
        star.setUnlimitedLifetime();
        star.setGlowingTag(true);
        level.addFreshEntity(star);
        level.sendParticles(ParticleTypes.END_ROD, star.getX(), star.getY() + 1, star.getZ(), 12, .2, .8, .2, .02);
        level.playSound(null, at, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.AMBIENT, 1.2f, 1.6f);
        return star;
    }

    /** A star on the ground fades once it is day. */
    private static void starTick(ItemEntity item, ServerLevel level) {
        if (item.tickCount % 20 != 0 || !(item.getItem().is(STAR.get()) || item.getItem().is(CRYSTAL.get()))) return;
        if (fades(level)) {
            level.sendParticles(ParticleTypes.END_ROD, item.getX(), item.getY() + .3, item.getZ(), 6, .1, .2, .1, .01);
            item.discard();
        }
    }

    /** Whether stars on the ground here fade now: it is day under a sky. */
    public static boolean fades(Level level) {
        return level.dimensionType().hasSkyLight() && level.isDay();
    }

    /** A fallen star: used, it refills the bar by {@link Casting#STAR_REFILL}. */
    static final class StarItem extends Item {
        StarItem(Properties p) { super(p); }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            if (!(player instanceof ServerPlayer sp)) return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
            SpellBody body = Spellcraft.body();
            if (body == SpellBody.NONE || body.mana(sp) >= body.maxMana(sp) && !ManaOverflow.room(sp)) return InteractionResultHolder.pass(stack);
            body.addMana(sp, Casting.STAR_REFILL);
            stack.consume(1, player);
            level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1f, 1.4f);
            return InteractionResultHolder.consume(stack);
        }
    }

    /** A Mana Crystal: used, it raises the mana bar for good (one Focus raise); at the most it rings dull and stays. */
    static final class CrystalItem extends Item {
        CrystalItem(Properties p) { super(p); }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            if (!(player instanceof ServerPlayer sp)) return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
            if (!com.cybersicilian.exile_core.vitals.Vitals.takeIn(sp, com.cybersicilian.exile.rules.Attribute.FOCUS)) {
                sp.playNotifySound(SoundEvents.AMETHYST_BLOCK_HIT, SoundSource.PLAYERS, 0.6f, 0.5f);
                return InteractionResultHolder.fail(stack);
            }
            stack.consume(1, player);
            level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1f, 0.8f);
            if (level instanceof ServerLevel sl) {
                sl.sendParticles(ParticleTypes.END_ROD, player.getX(), player.getY() + 1, player.getZ(), 16, .3, .6, .3, .03);
            }
            return InteractionResultHolder.consume(stack);
        }
    }
}
