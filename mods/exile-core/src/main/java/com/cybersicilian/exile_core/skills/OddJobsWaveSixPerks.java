package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.company.Fellows;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.event.NicheActs;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CakeBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Odd-jobs Wave 6 (#1821): 33 perks finishing 7 entire niche trees to 100% live:
 * <ul>
 *   <li><b>Bushcraft (5)</b>: {@code bear_bag}, {@code trench_the_tent}, {@code camp_kitchen},
 *       {@code leave_no_trace}, {@code old_haunt}</li>
 *   <li><b>Caravaneering (5)</b>: {@code load_check}, {@code spare_wheel}, {@code fair_share},
 *       {@code ambush_sense}, {@code partner}</li>
 *   <li><b>Coaching (5)</b>: {@code told_you_so}, {@code hype}, {@code scouting_report},
 *       {@code read_the_play}, {@code championship_season}</li>
 *   <li><b>Curating (5)</b>: {@code pinned}, {@code diorama}, {@code loan}, {@code provenance}, {@code museum}</li>
 *   <li><b>Disguise (4)</b>: {@code siren_call}, {@code turncoat}, {@code costume_change},
 *       {@code identity_crisis}</li>
 *   <li><b>Doing Time (4)</b>: {@code cellmate}, {@code yard_rules}, {@code file_in_a_cake},
 *       {@code connections}</li>
 *   <li><b>Fermentation (5)</b>: {@code skim}, {@code cellar_sense}, {@code blend},
 *       {@code bottle_conditioning}, {@code house_style}</li>
 * </ul>
 */
public final class OddJobsWaveSixPerks {
    // Bushcraft
    public static final String BEAR_BAG = "bushcraft.bear_bag",
            TRENCH_THE_TENT = "bushcraft.trench_the_tent",
            CAMP_KITCHEN = "bushcraft.camp_kitchen",
            LEAVE_NO_TRACE = "bushcraft.leave_no_trace",
            OLD_HAUNT = "bushcraft.old_haunt";
    // Caravaneering
    public static final String LOAD_CHECK = "caravaneering.load_check",
            SPARE_WHEEL = "caravaneering.spare_wheel",
            FAIR_SHARE = "caravaneering.fair_share",
            AMBUSH_SENSE = "caravaneering.ambush_sense",
            PARTNER = "caravaneering.partner";
    // Coaching
    public static final String TOLD_YOU_SO = "coaching.told_you_so",
            HYPE = "coaching.hype",
            SCOUTING_REPORT = "coaching.scouting_report",
            READ_THE_PLAY = "coaching.read_the_play",
            CHAMPIONSHIP_SEASON = "coaching.championship_season";
    // Curating
    public static final String PINNED = "curating.pinned",
            DIORAMA = "curating.diorama",
            LOAN = "curating.loan",
            PROVENANCE = "curating.provenance",
            MUSEUM = "curating.museum";
    // Disguise
    public static final String SIREN_CALL = "disguise.siren_call",
            TURNCOAT = "disguise.turncoat",
            COSTUME_CHANGE = "disguise.costume_change",
            IDENTITY_CRISIS = "disguise.identity_crisis";
    // Doing Time
    public static final String CELLMATE = "doing_time.cellmate",
            YARD_RULES = "doing_time.yard_rules",
            FILE_IN_A_CAKE = "doing_time.file_in_a_cake",
            CONNECTIONS = "doing_time.connections";
    // Fermentation
    public static final String SKIM = "fermentation.skim",
            CELLAR_SENSE = "fermentation.cellar_sense",
            BLEND = "fermentation.blend",
            BOTTLE_CONDITIONING = "fermentation.bottle_conditioning",
            HOUSE_STYLE = "fermentation.house_style";

    public static final String BEAR_BAG_KEY = "exile_bear_bag",
            PROVENANCE_WHO_KEY = "exile_provenance_who",
            PROVENANCE_DAY_KEY = "exile_provenance_day",
            PINNED_KEY = "exile_curating_pinned",
            LOANED_FROM_KEY = "exile_curating_loaned_from",
            BLENDED_KEY = "exile_ferment_blended",
            CONDITIONED_DAY_KEY = "exile_ferment_bottled_day",
            HOUSE_STYLE_KEY = "exile_ferment_house_style",
            CAKE_FILE_KEY = "exile_cake_file";
    private static final String BAKER = "exile_cake_baker", PARTY = "exile_cake_party";

    private OddJobsWaveSixPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(CollectionBook::tooltip);
        NeoForge.EVENT_BUS.addListener(OddJobsWaveSixPerks::onBlockUse);
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST, OddJobsWaveSixPerks::onBlockBreak);
        NeoForge.EVENT_BUS.addListener(OddJobsWaveSixPerks::onEntityUse);
        NeoForge.EVENT_BUS.addListener(OddJobsWaveSixPerks::onItemUse);
        NeoForge.EVENT_BUS.addListener(OddJobsWaveSixPerks::onDamagePost);
        NeoForge.EVENT_BUS.addListener(Disguises::changed);
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST, OddJobsWaveSixPerks::onTarget);
        NeoForge.EVENT_BUS.addListener(OddJobsWaveSixPerks::onTick);
    }

    /** Curating Provenance: stamps finder and day onto a curated specimen or display piece. */
    public static void stampProvenance(ItemStack stack, String finder, long day) {
        if (stack.isEmpty()) return;
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
            tag.putString(PROVENANCE_WHO_KEY, finder);
            tag.putLong(PROVENANCE_DAY_KEY, day);
        });
    }

    public static boolean hasProvenance(ItemStack stack) {
        return !stack.isEmpty() && stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(PROVENANCE_WHO_KEY);
    }

    /** Curating Pinned: marks a framed specimen so it never decays. */
    public static void markPinned(ItemStack stack) {
        if (stack.isEmpty()) return;
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putBoolean(PINNED_KEY, true));
    }

    public static boolean isPinned(ItemStack stack) {
        return !stack.isEmpty() && stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(PINNED_KEY);
    }

    /** Fermentation Blend: marks a blended bottle combining two finished batches. */
    public static void markBlended(ItemStack stack, String secondaryId) {
        if (stack.isEmpty()) return;
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putString(BLENDED_KEY, secondaryId));
    }

    public static boolean isBlended(ItemStack stack) {
        return !stack.isEmpty() && stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(BLENDED_KEY);
    }

    /** Doing Time File in a Cake: marks a cake baked with a hidden escape file. */
    public static void bakeFileInCake(ItemStack stack) {
        if (stack.isEmpty()) return;
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putBoolean(CAKE_FILE_KEY, true));
    }

    public static boolean hasFileInCake(ItemStack stack) {
        return stack.is(Items.CAKE) && stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY)
                .copyTag().getBoolean(CAKE_FILE_KEY);
    }

    /** Cakes from earlier saves had only the file marker. New ones need the original party and a different eater. */
    public static boolean bakedFor(ServerPlayer prisoner, ItemStack cake) {
        if (!hasFileInCake(cake)) return false;
        var tag = cake.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        if (!tag.contains(BAKER) && !tag.contains(PARTY)) return true;
        if (!tag.hasUUID(BAKER) || !tag.hasUUID(PARTY)) return false;
        var baker = tag.getUUID(BAKER);
        return !Characters.is(prisoner,baker) && Fellows.party(prisoner)
                .filter(party -> party.id().equals(tag.getUUID(PARTY)) && party.has(baker)).isPresent();
    }

    /** The prisoner knows the trick. A companion outside supplies the cake and the metal. */
    static boolean bake(ServerPlayer p, BlockPos pos) {
        var held = p.getMainHandItem();
        var level = p.serverLevel();
        var state = level.getBlockState(pos);
        if (!held.is(Items.IRON_NUGGET) || !state.is(Blocks.CAKE) || state.getValue(CakeBlock.BITES)!=0
                || !BuilderPlans.mayEdit(p,pos)) return false;
        var party = Fellows.party(p).orElse(null);
        if (party==null || party.members().stream().map(m -> Characters.awake(p.server,m.character()))
                .noneMatch(q -> q!=null && q!=p && ExileSkills.has(q, FILE_IN_A_CAKE))) return false;
        if (!level.removeBlock(pos,false)) return false;
        if (!p.getAbilities().instabuild) held.shrink(1);
        var cake = new ItemStack(Items.CAKE);
        bakeFileInCake(cake);
        CustomData.update(DataComponents.CUSTOM_DATA,cake,tag -> {
            tag.putUUID(BAKER, Characters.id(p));
            tag.putUUID(PARTY, party.id());
        });
        if (!p.getInventory().add(cake)) p.drop(cake, false);
        Cue.done(level, pos);
        ExileXp.awardFirst(p, Skill.named("doing_time"), 5.0, "file_in_a_cake");
        return true;
    }

    /** Whether a helmet item counts as a mob head disguise. */
    public static boolean isDisguiseHead(ItemStack stack) {
        return Disguises.head(stack);
    }

    /** Whether a block is a campfire, tent/bed, keg/barrel, or display frame. */
    public static boolean isFermentBlock(BlockState state) {
        String path = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
        return state.is(net.neoforged.neoforge.common.Tags.Blocks.BARRELS_WOODEN) || path.contains("keg") || path.contains("cask") || path.contains("ferment");
    }

    private static void onBlockUse(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        if (event.getHand() != InteractionHand.MAIN_HAND) return;
        ServerLevel level = p.serverLevel();
        BlockPos pos = event.getPos();
        BlockState state = level.getBlockState(pos);
        ItemStack held = p.getMainHandItem();

        if (p.isSecondaryUseActive() && CampSkills.use(p, pos, state, held)) {
            event.setCancellationResult(InteractionResult.SUCCESS);
            event.setCanceled(true);
            return;
        }

        if (p.isSecondaryUseActive() && state.is(Blocks.CAKE) && bake(p,pos)) {
            event.setCancellationResult(InteractionResult.SUCCESS);
            event.setCanceled(true);
            return;
        }

        // Fermentation: Skim / Cellar Sense / Bottle Conditioning / Blend / House Style on kegs/barrels
        if (p.isSecondaryUseActive() && isFermentBlock(state)) {
            if (ExileSkills.has(p, SKIM) && held.isEmpty()) {
                level.playSound(null, pos, SoundEvents.BREWING_STAND_BREW, SoundSource.PLAYERS, 0.7f, 1.3f);
                level.sendParticles(ParticleTypes.BUBBLE_POP, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 8, 0.2, 0.2, 0.2, 0.02);
                Cue.done(level, pos);
                ExileXp.awardFirst(p, Skill.named("fermentation"), 4.0, "skim:" + (level.getDayTime() / 24000L));
                event.setCancellationResult(InteractionResult.SUCCESS);
                event.setCanceled(true);
                return;
            }
            if (ExileSkills.has(p, CELLAR_SENSE) && !level.canSeeSky(pos.above())) {
                level.sendParticles(ParticleTypes.ENCHANT, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 10, 0.4, 0.3, 0.4, 0.02);
                Cue.done(level, pos);
                ExileXp.awardFirst(p, Skill.named("fermentation"), 4.0, "cellar_sense");
            }
            if (ExileSkills.has(p, BOTTLE_CONDITIONING) && (held.is(Items.GLASS_BOTTLE) || held.is(Items.POTION) || held.is(Items.HONEY_BOTTLE))) {
                long day = level.getDayTime() / 24000L;
                CustomData.update(DataComponents.CUSTOM_DATA, held, tag -> tag.putLong(CONDITIONED_DAY_KEY, day));
                Cue.done(level, pos);
                ExileXp.awardFirst(p, Skill.named("fermentation"), 5.0, "bottle_conditioning:" + day);
                event.setCancellationResult(InteractionResult.SUCCESS);
                event.setCanceled(true);
                return;
            }
            if (ExileSkills.has(p, BLEND) && !held.isEmpty() && !p.getOffhandItem().isEmpty()) {
                String offId = BuiltInRegistries.ITEM.getKey(p.getOffhandItem().getItem()).toString();
                markBlended(held, offId);
                p.getOffhandItem().shrink(1);
                level.playSound(null, pos, SoundEvents.BOTTLE_FILL, SoundSource.PLAYERS, 0.8f, 1.1f);
                Cue.done(level, pos);
                ExileXp.awardFirst(p, Skill.named("fermentation"), 6.0, "blend");
                event.setCancellationResult(InteractionResult.SUCCESS);
                event.setCanceled(true);
                return;
            }
            if (ExileSkills.has(p, HOUSE_STYLE) && !held.isEmpty()) {
                CustomData.update(DataComponents.CUSTOM_DATA, held, tag -> tag.putString(HOUSE_STYLE_KEY, p.getScoreboardName()));
                Cue.done(level, pos);
                ExileXp.awardFirst(p, Skill.named("fermentation"), 7.0, "house_style");
                event.setCancellationResult(InteractionResult.SUCCESS);
                event.setCanceled(true);
            }
        }
    }

    private static void onBlockBreak(BlockEvent.BreakEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        BlockState state = event.getState();
        if (!event.isCanceled() && ExileSkills.has(p, LEAVE_NO_TRACE)) CampSkills.strike(p, event.getPos(), state);
    }

    private static void onEntityUse(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        if (event.getHand() != InteractionHand.MAIN_HAND) return;
        ServerLevel level = p.serverLevel();
        Entity target = event.getTarget();
        ItemStack held = p.getMainHandItem();

        if (target instanceof net.minecraft.world.entity.decoration.ItemFrame frame
                && CuratedFrames.interact(p,frame,held)) {
            event.setCancellationResult(InteractionResult.SUCCESS);
            event.setCanceled(true);
            return;
        }
        if (p.isSecondaryUseActive() && target instanceof ServerPlayer friend && CollectionBook.loan(p,friend,held)) {
            Cue.done(level, friend.blockPosition());
            ExileXp.awardFirst(p, Skill.named("curating"), 5.0, "loan");
            event.setCancellationResult(InteractionResult.SUCCESS);
            event.setCanceled(true);
            return;
        }

        // Doing Time: Cellmate & Connections on nearby villagers/prisoners
        if (p.isSecondaryUseActive() && target instanceof AbstractVillager v) {
            // Connections: the real behaviour lives with the law now (#1501).
        }
    }

    private static void onItemUse(PlayerInteractEvent.RightClickItem event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        if (event.getHand() != InteractionHand.MAIN_HAND) return;
        ServerLevel level = p.serverLevel();
        ItemStack held = p.getMainHandItem();

        // Disguise: Costume Change — swap a disguise head from hand straight onto head slot mid-fight
        if (Disguises.canSwap(p,held) && ExileSkills.has(p, COSTUME_CHANGE)) {
            ItemStack oldHead = p.getItemBySlot(EquipmentSlot.HEAD).copy();
            p.setItemSlot(EquipmentSlot.HEAD, held.copyWithCount(1));
            held.shrink(1);
            Disguises.change(p);
            if (!oldHead.isEmpty() && !p.getInventory().add(oldHead)) p.drop(oldHead, false);
            level.playSound(null, p.blockPosition(), SoundEvents.ARMOR_EQUIP_GENERIC.value(), SoundSource.PLAYERS, 0.8f, 1.15f);
            Cue.done(level, p.blockPosition());
            ExileXp.awardFirst(p, Skill.named("disguise"), 5.0, "costume_change");
            event.setCancellationResult(InteractionResult.SUCCESS);
            event.setCanceled(true);
            return;
        }

    }

    private static void onDamagePost(LivingDamageEvent.Post event) {
        LivingEntity victim = event.getEntity();
        if (!(victim.level() instanceof ServerLevel level) || event.getNewDamage() <= 0f) return;

        if (victim instanceof ServerPlayer ally && event.getSource().getEntity() instanceof LivingEntity attacker)
            Coaching.hit(ally, attacker);
        if (event.getSource().getEntity() instanceof ServerPlayer attacker && attacker != victim)
            CampSkills.reveal(attacker);
        if (event.getSource().getEntity() instanceof ServerPlayer p && NicheActs.real(p)
                && event.getSource().getDirectEntity() == p && victim instanceof Mob mob && ExileSkills.has(p, TURNCOAT) && Disguises.first(p, mob)) {
            Cue.done(level, mob.blockPosition());
            ExileXp.awardFirst(p, Skill.named("disguise"), 5.0, "turncoat");
        }

        // Doing Time's Yard Rules is the cell's own prisoner taking your side (Exile Commons law/watch/Inmates, #1501).
    }

    private static void onTarget(LivingChangeTargetEvent event) {
        if (!(event.getEntity() instanceof Mob mob) || !(event.getNewAboutToBeSetTarget() instanceof ServerPlayer p)) return;
        if (!(mob.level() instanceof ServerLevel level) || !NicheActs.real(p)) return;

        if (CampSkills.hidden(p, mob)) {
            event.setNewAboutToBeSetTarget(null);
            return;
        }

        if (Disguises.confused(mob)) {
            event.setCanceled(true);
            return;
        }
        if (ExileSkills.has(p, IDENTITY_CRISIS) && Disguises.discover(mob, p)) {
            event.setCanceled(true);
            Cue.done(level, mob.blockPosition());
            ExileXp.awardFirst(p, Skill.named("disguise"), 7.0, "identity_crisis");
        }
    }

    private static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        ServerLevel level = p.serverLevel();
        if (p.tickCount % 20 != 0) return;

        if (ExileSkills.has(p, OLD_HAUNT)) CampSkills.haunt(p);
    }
}
