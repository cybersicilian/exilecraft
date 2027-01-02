package com.cybersicilian.exile_core.alchemy;

import com.cybersicilian.exile_core.anim.Beats;
import com.cybersicilian.exile_core.anim.WorkBeat;
import com.cybersicilian.exile_core.compat.TreeTonics;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile.rules.alchemy.AlchemyFinish;
import com.cybersicilian.exile.rules.alchemy.AlchemyPotency;
import com.cybersicilian.exile.rules.alchemy.AlchemySkill;
import com.cybersicilian.exile.rules.alchemy.BrewKind;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.data.ExileXp;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * A bottled brew (Alchemy tab, "Three brews, one job each"). Flasks are drunk for a charge and refill from kills;
 * draughts are drunk once (tolerance-limited) or thrown when finished as splash or lingering; coatings are rubbed
 * on the weapon held in the other hand, one coating per weapon.
 */
public class BrewItem extends Item {
    private static final int FLASK_DRINK_TICKS = 24;
    private static final int DRAUGHT_DRINK_TICKS = 32;

    private final BrewKind kind;

    public BrewItem(BrewKind kind, Properties props) {
        super(props);
        this.kind = kind;
    }

    public BrewKind kind() { return kind; }

    public static AlchemyComponents.Brew brew(ItemStack stack) { return stack.get(AlchemyRegistry.BREW.get()); }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        AlchemyComponents.Brew brew = brew(stack);
        if (brew == null) return InteractionResultHolder.pass(stack);
        AlchemyFinish.Stats stats = brew.stats();
        switch (kind) {
            case FLASK -> {
                if (brew.charges() <= 0) {
                    if (player instanceof ServerPlayer sp) Cue.no(sp, Why.EMPTY);   // dry: the flask knocks hollow
                    return InteractionResultHolder.fail(stack);
                }
            }
            case DRAUGHT -> {
                if (stats.thrown()) {
                    if (player instanceof ServerPlayer sp) {
                        if (sp.isShiftKeyDown() && com.cybersicilian.exile_core.skills.ExileSkills.has(sp, "alchemy.underarm_lob")) {
                            if (!lob(sp, stack)) return InteractionResultHolder.fail(stack);
                        } else throwBrew(sp, brew, stats);
                    }
                    consume(player, stack);
                    return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
                }
                if (player instanceof ServerPlayer sp) {
                    int lvl = ExileXp.of(sp).level(Skill.ALCHEMY);
                    int used = AlchemyEffects.data(sp).toleranceUsed(level.getGameTime());
                    if (!AlchemySkill.canDrink(used, lvl, !stats.countsTolerance())) {
                        // too much in you already: your stomach turns it away (tolerance lives on the Ledger's Body page)
                        sp.playNotifySound(SoundEvents.PLAYER_BURP, SoundSource.PLAYERS, 0.5f, 0.6f);
                        Cue.no(sp, Why.FULL);
                        return InteractionResultHolder.fail(stack);
                    }
                }
            }
            case COATING -> {
                InteractionHand other = hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
                ItemStack weapon = player.getItemInHand(other);
                if (!coatable(weapon)) {
                    if (player instanceof ServerPlayer sp) Cue.no(sp, Why.WRONG_TOOL);   // a coating goes on a blade held in the other hand
                    return InteractionResultHolder.fail(stack);
                }
                if (!level.isClientSide()) {
                    coat(player, weapon, brew);
                    Beats.beat(player, WorkBeat.CLAMP, "apothecary");
                    level.playSound(null, player.blockPosition(), SoundEvents.HONEY_BLOCK_SLIDE, SoundSource.PLAYERS, 0.8f, 1.2f);
                }
                consume(player, stack);
                return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
            }
        }
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(stack);
    }

    static boolean coatable(ItemStack weapon) {
        return !weapon.isEmpty() && (weapon.isDamageableItem() || weapon.is(ItemTags.ARROWS) || ProjectileCoatings.launcher(weapon))
                && !(weapon.getItem() instanceof BrewItem);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        AlchemyComponents.Brew brew = brew(stack);
        if (brew == null) return stack;
        if (!level.isClientSide()) {
            AlchemyEffects.apply(entity, brew, false);
            if (brew.stats().shared()) AlchemyEffects.share(entity, brew);
            AlchemyPerks.applyCaskSide(entity, stack);
        }
        level.playSound(null, entity.blockPosition(), SoundEvents.GENERIC_DRINK, SoundSource.PLAYERS, 0.6f, 1.0f);
        if (kind == BrewKind.FLASK) {
            stack.set(AlchemyRegistry.BREW.get(), brew.withCharges(brew.charges() - 1));
            if (entity instanceof ServerPlayer sp) AlchemyPerks.secondFlask(sp, sp.getUsedItemHand());   // Grand Alchemist
            return stack;
        }
        if (entity instanceof Player p && p.getAbilities().instabuild) return stack;
        stack.shrink(1);
        if (stack.isEmpty()) return new ItemStack(Items.GLASS_BOTTLE);
        if (entity instanceof Player p && !p.getInventory().add(new ItemStack(Items.GLASS_BOTTLE))) p.drop(new ItemStack(Items.GLASS_BOTTLE), false);
        return stack;
    }

    private static void consume(Player player, ItemStack stack) {
        if (player.getAbilities().instabuild) return;
        stack.shrink(1);
        ItemStack bottle = new ItemStack(Items.GLASS_BOTTLE);
        if (!player.getInventory().add(bottle)) player.drop(bottle, false);
    }

    static void coat(Player player, ItemStack weapon, AlchemyComponents.Brew brew) {
        var e = brew.effects().getFirst();
        var spec = AlchemyTables.effect(e.id());
        int hits = AlchemyPotency.hits(spec == null ? 20 : spec.hits(), e.grade(), brew.stats().hitsMult(), AlchemyEffects.CFG);
        ProjectileCoatings.coat(player, weapon, new AlchemyComponents.Coating(e.id(), e.grade(), hits, hits));
    }

    // A potion moves once, then loses 1% of its velocity and .05 blocks/tick of vertical speed.
    static Vec3 launchVelocity(Vec3 delta, int ticks) {
        if (ticks < 1) throw new IllegalArgumentException("Flight must take at least one tick");
        double sum = (1.0 - Math.pow(.99, ticks)) / .01;
        return delta.add(0, 5 * (ticks - sum), 0).scale(1 / sum);
    }

    private static boolean lob(ServerPlayer p, ItemStack stack) {
        var potion = new net.minecraft.world.entity.projectile.ThrownPotion(p.serverLevel(), p);
        potion.setItem(stack.copyWithCount(1));
        var delta = p.pick(4, 0, false).getLocation().subtract(potion.position());
        potion.setDeltaMovement(launchVelocity(delta, 6 + (int)delta.length()));
        return p.serverLevel().addFreshEntity(potion);
    }

    static void impact(net.neoforged.neoforge.event.entity.ProjectileImpactEvent event) {
        if (!(event.getProjectile() instanceof net.minecraft.world.entity.projectile.ThrownPotion shot)
                || !(shot.level() instanceof ServerLevel) || !(shot.getItem().getItem() instanceof BrewItem)
                || !(shot.getOwner() instanceof ServerPlayer p) || p.level() != shot.level()) return;
        var brew = brew(shot.getItem());
        if (brew == null || !brew.stats().thrown()) return;
        event.setCanceled(true);
        shot.discard();
        splash(p, brew, brew.stats(), event.getRayTraceResult());
    }

    static void throwBrew(ServerPlayer player, AlchemyComponents.Brew brew, AlchemyFinish.Stats stats) {
        splash(player, brew, stats, player.pick(AlchemyEffects.THROW_RANGE, 0, false));
    }

    private static void splash(ServerPlayer player, AlchemyComponents.Brew brew, AlchemyFinish.Stats stats, HitResult hit) {
        ServerLevel level = player.serverLevel();
        Vec3 at = hit.getLocation();
        double r = AlchemyEffects.SPLASH_RADIUS * stats.radiusMult();
        level.sendParticles(ParticleTypes.SPLASH, at.x, at.y + 0.2, at.z, 30, r / 2, 0.2, r / 2, 0.1);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.SPLASH_POTION_BREAK, SoundSource.PLAYERS, 1f, 1f);
        for (AlchemyComponents.BrewEffect e : brew.effects()) {   // tree tonics run down the trunk to the roots (#809)
            AlchemyTables.EffectSpec spec = AlchemyTables.effect(e.id());
            if (spec != null && spec.instant() != null && TreeTonics.is(spec.instant())) {
                TreeTonics.splash(level, BlockPos.containing(at), (int) Math.ceil(r) + 1, spec.instant(), player);
            } else if (spec != null && KeystoneHerbBlock.COAX.equals(spec.instant())) {   // keystone herbs open where it lands
                KeystoneHerbBlock.coax(level, BlockPos.containing(at), (int) Math.ceil(r) + 1);
            }
        }
        // the reagent wave's place verbs act where it breaks (#2190): fumigate, fireproof, dissolve the struck block...
        ReagentBrews.splash(level, at, hit instanceof BlockHitResult b && b.getType() == HitResult.Type.BLOCK ? b.getBlockPos() : null,
                brew, player);
        if (stats.lingering()) {
            List<MobEffectInstance> effects = new ArrayList<>();
            for (AlchemyComponents.BrewEffect e : brew.effects()) {
                AlchemyTables.EffectSpec spec = AlchemyTables.effect(e.id());
                if (spec == null || spec.mobEffect() == null) continue;
                int ticks = AlchemyPotency.durationTicks(Math.max(1, spec.seconds()), stats.durationMult() * (brew.finishes().contains("decanted") ? .5 : 1), brew.masterwork(),
                        brew.lasting(), AlchemyEffects.CFG);
                AlchemyEffects.mobEffect(spec.mobEffect()).ifPresent(h -> effects.add(
                        new MobEffectInstance(h, ticks, AlchemyPotency.amplifier(e.grade(), stats.strengthMult()) + spec.amplifierBonus())));
            }
            if (!effects.isEmpty()) {
                AreaEffectCloud cloud = new AreaEffectCloud(level, at.x, at.y, at.z);
                cloud.setOwner(player);
                cloud.setRadius((float) r);
                cloud.setDuration((int) (stats.cloudSeconds() * 20));
                cloud.setPotionContents(new PotionContents(Optional.empty(), Optional.empty(), effects));
                level.addFreshEntity(cloud);
                return;
            }
        }
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(r))) {
            AlchemyEffects.apply(e, brew, true);
        }
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        AlchemyComponents.Brew brew = brew(stack);
        double mult = brew == null ? 1 : brew.stats().drinkTimeMult();
        return (int) Math.round((kind == BrewKind.FLASK ? FLASK_DRINK_TICKS : DRAUGHT_DRINK_TICKS) * mult);
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) { return UseAnim.DRINK; }

    @Override
    public Component getName(ItemStack stack) {
        AlchemyComponents.Brew brew = brew(stack);
        if (brew == null || brew.effects().isEmpty()) return super.getName(stack);
        Component name = Component.translatable("exile_core.alchemy.effect." + brew.effects().get(0).id());
        if (brew.effects().size() > 1) name = Component.translatable("exile_core.alchemy.name_more", name, brew.effects().size() - 1);
        if (brew.masterwork()) name = Component.translatable("exile_core.alchemy.masterwork", name);
        return name;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
        AlchemyComponents.Brew brew = brew(stack);
        if (brew == null) return;
        for (AlchemyComponents.BrewEffect e : brew.effects()) {
            lines.add(Component.translatable("exile_core.alchemy.effect_line",
                    Component.translatable("exile_core.alchemy.effect." + e.id()), roman(e.grade())).withStyle(ChatFormatting.BLUE));
            lines.add(Component.translatable("exile_core.alchemy.effect." + e.id() + ".desc").withStyle(ChatFormatting.GRAY));
        }
        if (kind == BrewKind.FLASK) {
            lines.add(Component.translatable("exile_core.alchemy.charges", brew.charges(), brew.maxCharges()).withStyle(ChatFormatting.GOLD));
        }
        for (String f : brew.finishes()) {
            lines.add(Component.translatable("exile_core.alchemy.finish." + f).withStyle(ChatFormatting.DARK_AQUA));
        }
        String caskSide = AlchemyPerks.caskSide(stack);
        if (!caskSide.isEmpty()) {
            lines.add(Component.translatable("exile_core.alchemy.cask_side." + caskSide).withStyle(ChatFormatting.GOLD));
        }
    }

    @Override
    public boolean isBarVisible(ItemStack stack) { return kind == BrewKind.FLASK && brew(stack) != null; }

    @Override
    public int getBarWidth(ItemStack stack) {
        AlchemyComponents.Brew brew = brew(stack);
        if (brew == null || brew.maxCharges() <= 0) return 0;
        return Mth.clamp(Math.round(13f * brew.charges() / brew.maxCharges()), 0, 13);
    }

    @Override
    public int getBarColor(ItemStack stack) { return 0xD04040; }

    static String roman(int g) {
        return switch (g) {
            case 1 -> "I";
            case 2 -> "II";
            case 3 -> "III";
            case 4 -> "IV";
            case 5 -> "V";
            default -> Integer.toString(g);
        };
    }

    /**
     * Brew colours: muted, one per main effect, so bottles of different brews read apart on a shelf (the vessel's
     * shape already says flask, draught or coating). Mid shades of palette.json ramps, multiplied over the liquid's
     * greys; none in Resonance's blue-white or ember's orange, which mean glow (tools/textures/README.md, Cohesion).
     */
    private static final int[] LIQUIDS = {
            0xA8562F,   // fired clay: madder
            0x99752F,   // brass: ochre
            0x7BA257,   // foliage: sage
            0x57937F,   // verdigris
            0x3F9A8F,   // platinum: teal
            0x5F6672,   // steel: slate
            0x8763CD,   // fluxite: violet
            0xA73FA4,   // energite: plum
            0x8F5A34,   // leather: umber
            0xB8913E,   // brass: honey
            0x6B9F5E,   // uranium: moss
            0xAC966E,   // parchment: straw
    };
    private static final int SLUDGE = 0x4A5A2A, WATER = 0x75A3AD;   // water: glass's mid shade

    /** The colour of a brew's liquid: its first effect's, sludge's, or water's when it has none; white when it holds no brew. */
    public static int liquid(AlchemyComponents.Brew brew) {
        if (brew == null) return 0xFFFFFF;
        if (brew.sludge()) return SLUDGE;
        if (brew.effects().isEmpty()) return WATER;
        return LIQUIDS[Math.floorMod(brew.effects().get(0).id().hashCode(), LIQUIDS.length)];
    }

    /** Tint for the liquid layer of the item, and of the bottles drawn on a shelf or set down. */
    public static int tint(ItemStack stack) {
        return 0xFF000000 | liquid(brew(stack));
    }
}
