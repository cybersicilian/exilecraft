package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.event.NicheActs;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.AbstractCandleBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.ComposterBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Odd-jobs and ladder perks done with a hand and what is in it (#3461). Each answers through the world ({@link Cue}),
 * never on-screen text:
 * <ul>
 *   <li><b>Test the Gold</b> ({@code bartering.bite_the_coin}): crouch and use a gold thing; real gold shows a nugget,
 *       gilt is refused.</li>
 *   <li><b>Test Pit</b> ({@code digging.test_pit}): crouch and use a shovel on the ground: the layers beneath show in
 *       turn, and no hole is dug.</li>
 *   <li><b>Blow on It</b> ({@code emberskin.blow_on_it}): crouch and use an empty hand on a dead campfire to bring it
 *       back to flame.</li>
 *   <li><b>Singe</b> ({@code emberskin.singe}): put an empty hand into a fire to burn off webs, leeches and burrs
 *       (slowness, poison, weaving, infestation, ooze), for a small burn.</li>
 *   <li><b>Snuff</b> ({@code sneaking.snuff}): crouch and pinch out a candle, or pocket a torch, without a sound.</li>
 *   <li><b>Listen at the Door</b> ({@code lockpicking.listen_at_the_door}): crouch and put an empty hand to a closed
 *       door: whatever moves behind it is marked.</li>
 *   <li><b>Shake It</b> ({@code rummaging.shake_it}): crouch and use an empty hand on a container: what it holds shows
 *       without it opening.</li>
 *   <li><b>Water Level</b> ({@code precision.water_level}): set a water bottle on a block: a dial shows how far the row
 *       ahead runs flat, and the first step is marked.</li>
 *   <li><b>Plumb Bob</b> ({@code precision.plumb_bob}): crouch with string in hand and a weight in the other: the line
 *       drops and the block straight below is marked.</li>
 *   <li><b>Dress Stone</b> ({@code masonry.dress_stone}): a chisel on a rough stone block dresses its face smooth where
 *       it stands.</li>
 *   <li><b>Compost</b> ({@code waste_management.compost}): bury scraps in worn or coarse ground and it turns to soil.</li>
 *   <li><b>Tie It Off</b> ({@code antivenom.tie_it_off}): use cord on yourself while poisoned and the poison waits
 *       (the arm is weak while tied). Crouch-use an empty hand to release it.</li>
 *   <li><b>Savour</b> ({@code eating.savour}): eat crouched and each ingredient of the dish shows in turn.</li>
 *   <li><b>Flour Dust</b> ({@code trapfinding.flour_dust}): throw flour ahead and every tripwire and plate there is
 *       marked.</li>
 * </ul>
 */
public final class HandVerbPerks {
    public static final String BITE_THE_COIN = "bartering.bite_the_coin", TEST_PIT = "digging.test_pit",
            BLOW_ON_IT = "emberskin.blow_on_it", SINGE = "emberskin.singe", SNUFF = "sneaking.snuff",
            LISTEN = "lockpicking.listen_at_the_door", SHAKE_IT = "rummaging.shake_it",
            WATER_LEVEL = "precision.water_level", PLUMB_BOB = "precision.plumb_bob", DRESS_STONE = "masonry.dress_stone",
            COMPOST = "waste_management.compost", TIE_IT_OFF = "antivenom.tie_it_off", SAVOUR = "eating.savour",
            FLOUR_DUST = "trapfinding.flour_dust";

    static final TagKey<Item> CORDAGE = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("exile_core", "cordage"));
    static final TagKey<Item> CHISELS = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("exile_core", "tools/chisels"));
    static final TagKey<Item> NUGGETS = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "nuggets"));
    static final TagKey<Item> PEBBLES = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("exile_core", "pebbles"));
    /** Tags whose members are real gold for Bite the Coin. */
    static final List<TagKey<Item>> REAL_GOLD = List.of(
            c("ingots/gold"), c("nuggets/gold"), c("raw_materials/gold"), c("storage_blocks/gold"), c("storage_blocks/raw_gold"));
    /** Tie It Off: where the waiting poison is kept on the player. */
    static final String TIED = "exile_tied_poison";
    /** Reaches, in blocks: how deep a test pit reads, how far a door is listened through, how far a level runs, how far
     *  a plumb line drops and how far thrown flour shows a trap. */
    static final int PIT_DEPTH = 12, LISTEN_REACH = 8, LEVEL_RUN = 16, PLUMB_DROP = 128, FLOUR_REACH = 10;
    /** What Singe burns off: things stuck to the skin. */
    static final List<Holder<MobEffect>> STUCK_ON = List.of(
            MobEffects.MOVEMENT_SLOWDOWN, MobEffects.POISON, MobEffects.WEAVING, MobEffects.INFESTED, MobEffects.OOZING);
    /** Dress Stone: each rough block and the dressed block it becomes. */
    static final Map<Block, Block> DRESSED = new LinkedHashMap<>();

    static {
        DRESSED.put(Blocks.COBBLESTONE, Blocks.STONE);
        DRESSED.put(Blocks.STONE, Blocks.SMOOTH_STONE);
        DRESSED.put(Blocks.COBBLED_DEEPSLATE, Blocks.POLISHED_DEEPSLATE);
        DRESSED.put(Blocks.ANDESITE, Blocks.POLISHED_ANDESITE);
        DRESSED.put(Blocks.DIORITE, Blocks.POLISHED_DIORITE);
        DRESSED.put(Blocks.GRANITE, Blocks.POLISHED_GRANITE);
        DRESSED.put(Blocks.TUFF, Blocks.POLISHED_TUFF);
        DRESSED.put(Blocks.BLACKSTONE, Blocks.POLISHED_BLACKSTONE);
        DRESSED.put(Blocks.BASALT, Blocks.POLISHED_BASALT);
        DRESSED.put(Blocks.SANDSTONE, Blocks.SMOOTH_SANDSTONE);
        DRESSED.put(Blocks.RED_SANDSTONE, Blocks.SMOOTH_RED_SANDSTONE);
        DRESSED.put(Blocks.QUARTZ_BLOCK, Blocks.SMOOTH_QUARTZ);
    }

    private HandVerbPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(HandVerbPerks::onBlockUse);
        NeoForge.EVENT_BUS.addListener(HandVerbPerks::onItemUse);
        NeoForge.EVENT_BUS.addListener(HandVerbPerks::onEaten);
    }

    private static TagKey<Item> c(String path) {
        return TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", path));
    }

    static String path(ItemStack s) { return BuiltInRegistries.ITEM.getKey(s.getItem()).getPath(); }

    static boolean chisel(ItemStack s) { return !s.isEmpty() && (s.is(CHISELS) || path(s).contains("chisel")); }

    static boolean flour(ItemStack s) { return !s.isEmpty() && path(s).contains("flour"); }

    static boolean goldish(ItemStack s) {
        String p = path(s);
        return s.is(ItemTags.PIGLIN_LOVED) || p.contains("gold") || p.contains("gilded") || p.contains("gilt");
    }

    static boolean realGold(ItemStack s) {
        if (REAL_GOLD.stream().anyMatch(s::is)) return true;
        String p = path(s);
        return BuiltInRegistries.ITEM.getKey(s.getItem()).getNamespace().equals("minecraft")
                && (p.startsWith("golden_") || p.startsWith("gold_") || p.equals("raw_gold"));
    }

    /** Only deliberately offered, plain worn gold equipment. A named heirloom or a full container stays put. */
    static boolean scrapGold(ItemStack item) {
        if (item.getCount()!=1 || !item.isDamaged() || item.isEnchanted() || !realGold(item)
                || item.has(net.minecraft.core.component.DataComponents.CUSTOM_NAME)
                || item.has(net.minecraft.core.component.DataComponents.CONTAINER)
                || item.has(net.minecraft.core.component.DataComponents.CUSTOM_DATA)) return false;
        return item.getItem() instanceof net.minecraft.world.item.TieredItem
                || item.getItem() instanceof net.minecraft.world.item.ArmorItem;
    }

    private static void ok(PlayerInteractEvent e) {
        if (e instanceof PlayerInteractEvent.RightClickBlock b) {
            b.setCanceled(true);
            b.setCancellationResult(InteractionResult.SUCCESS);
        } else if (e instanceof PlayerInteractEvent.RightClickItem i) {
            i.setCanceled(true);
            i.setCancellationResult(InteractionResult.SUCCESS);
        }
    }

    // ---- Items used in the air ------------------------------------------------------------------------------

    private static void onItemUse(PlayerInteractEvent.RightClickItem e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        ItemStack held = p.getMainHandItem();
        ServerLevel level = p.serverLevel();
        if (p.isSecondaryUseActive() && goldish(held) && ExileSkills.has(p, BITE_THE_COIN)) {
            level.playSound(null, p.blockPosition(), SoundEvents.GENERIC_EAT, SoundSource.PLAYERS, 0.4f, 1.8f);
            if (realGold(held)) Cue.show(p, Cue.hands(p), new ItemStack(Items.GOLD_NUGGET));
            else Cue.no(p);
            ExileXp.awardFirst(p, Skill.named("bartering"), 2.0, "bite:" + path(held));
            ok(e);
        } else if ((held.is(CORDAGE) || held.isEmpty() && p.isSecondaryUseActive() && p.getPersistentData().contains(TIED))
                && (p.getPersistentData().contains(TIED) || ExileSkills.has(p,TIE_IT_OFF)) && tieOff(p,held)) {
            ok(e);
        } else if (p.isSecondaryUseActive() && held.is(Items.STRING) && weight(p.getOffhandItem())
                && ExileSkills.has(p, FieldcraftPerks.SOUNDING_LINE) && FieldcraftPerks.sound(p, "fishing")) {
            ok(e);   // Fishing's Sounding Line: the weighted line dropped into water reads its depth
        } else if (p.isSecondaryUseActive() && held.is(Items.STRING) && ExileSkills.has(p, PLUMB_BOB)) {
            plumb(p, level);
            ok(e);
        } else if (flour(held) && ExileSkills.has(p, FLOUR_DUST)) {
            flourDust(p, level, held);
            ok(e);
        }
    }

    /** Tie It Off: the poison lifted and kept while the cord is tied (the arm weak), and given back when untied. */
    static boolean tieOff(ServerPlayer p, ItemStack cord) {
        CompoundTag data = p.getPersistentData();
        if (data.contains(TIED)) {
            CompoundTag t = data.getCompound(TIED);
            data.remove(TIED);
            MobEffectInstance tied = p.getEffect(MobEffects.WEAKNESS);
            if (tied != null && tied.isInfiniteDuration()) p.removeEffect(MobEffects.WEAKNESS);   // only the tie's own
            p.addEffect(new MobEffectInstance(MobEffects.POISON, t.getInt("duration"), t.getInt("amplifier")));
            // Old saves only recorded the poison. Never create a copy of the item used to untie it.
            ItemStack back = t.contains("cord") ? ItemStack.parseOptional(p.registryAccess(),t.getCompound("cord"))
                    : t.getBoolean("creative") ? ItemStack.EMPTY : new ItemStack(Items.STRING);
            if (!back.isEmpty()) PerkAction.give(p,back);
            p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.LEASH_KNOT_BREAK, SoundSource.PLAYERS, 0.6f, 1.2f);
            return true;
        }
        MobEffectInstance poison = p.getEffect(MobEffects.POISON);
        if (poison == null || cord.isEmpty() || p.hasEffect(MobEffects.WEAKNESS)) return false;
        CompoundTag t = new CompoundTag();
        t.putInt("duration", poison.getDuration());
        t.putInt("amplifier", poison.getAmplifier());
        if (p.getAbilities().instabuild) t.putBoolean("creative",true);
        else t.put("cord",cord.copyWithCount(1).save(p.registryAccess()));
        data.put(TIED, t);
        p.removeEffect(MobEffects.POISON);
        p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, MobEffectInstance.INFINITE_DURATION, 0, false, false, true));
        if (!p.getAbilities().instabuild) cord.shrink(1);
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.LEASH_KNOT_PLACE, SoundSource.PLAYERS, 0.6f, 1.0f);
        ExileXp.awardFirst(p, Skill.named("antivenom"), 4.0, "tie_it_off");
        return true;
    }

    /** Plumb Bob: with a weight in the off hand, a line straight down to the first solid block, which is marked. */
    private static void plumb(ServerPlayer p, ServerLevel level) {
        if (!weight(p.getOffhandItem())) {
            Cue.want(p, Cue.hands(p), new ItemStack(Items.IRON_NUGGET), new ItemStack(Items.COBBLESTONE));
            return;
        }
        BlockPos from = p.blockPosition();
        BlockPos at = from.below();
        int drop = 0;
        while (drop < PLUMB_DROP && at.getY() > level.getMinBuildHeight()
                && level.getBlockState(at).getCollisionShape(level, at).isEmpty()) {
            at = at.below();
            drop++;
        }
        for (int i = 0; i <= drop; i += 2) {
            level.sendParticles(p, ParticleTypes.END_ROD, true, from.getX() + 0.5, from.getY() - i, from.getZ() + 0.5, 1, 0, 0, 0, 0);
        }
        Cue.mark(p, at);
        level.playSound(null, from, SoundEvents.TRIPWIRE_ATTACH, SoundSource.PLAYERS, 0.5f, 0.8f);
        ExileXp.awardFirst(p, Skill.named("precision"), 3.0, "plumb_bob");
    }

    /** Flour Dust: one flour thrown ahead; every tripwire, plate and known trap in front is marked. */
    private static void flourDust(ServerPlayer p, ServerLevel level, ItemStack flour) {
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        BlockPos c = p.blockPosition();
        int marked = 0;
        for (BlockPos pos : BlockPos.betweenClosed(c.offset(-FLOUR_REACH, -3, -FLOUR_REACH), c.offset(FLOUR_REACH, 3, FLOUR_REACH))) {
            if (marked >= 16) break;
            BlockState s = level.getBlockState(pos);
            if (!(s.is(Blocks.TRIPWIRE) || s.is(Blocks.TRIPWIRE_HOOK) || s.is(BlockTags.PRESSURE_PLATES) || s.is(NicheActs.TRAPS))) continue;
            Vec3 to = Vec3.atCenterOf(pos).subtract(eye);
            if (to.lengthSqr() > FLOUR_REACH * FLOUR_REACH || to.normalize().dot(look) < 0.3) continue;
            Cue.mark(p, pos.immutable());
            marked++;
        }
        if (!p.getAbilities().instabuild) flour.shrink(1);
        Vec3 out = eye.add(look.scale(2));
        level.sendParticles(ParticleTypes.WHITE_ASH, out.x, out.y, out.z, 40, 1.5, 0.6, 1.5, 0.02);
        level.playSound(null, p.blockPosition(), SoundEvents.SAND_BREAK, SoundSource.PLAYERS, 0.4f, 1.6f);
        if (marked > 0) ExileXp.awardFirst(p, Skill.named("trapfinding"), 4.0, "flour_dust");
    }

    // ---- Items used on blocks ------------------------------------------------------------------------------

    private static void onBlockUse(PlayerInteractEvent.RightClickBlock e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        ServerLevel level = p.serverLevel();
        BlockPos pos = e.getPos();
        BlockState state = level.getBlockState(pos);
        ItemStack held = p.getMainHandItem();
        boolean crouch = p.isSecondaryUseActive();
        boolean done = false;
        if (crouch && held.is(Items.STRING)) {
            // Before vanilla lays a tripwire: Sounding Line toward water, else Plumb Bob from the edge.
            if (weight(p.getOffhandItem()) && ExileSkills.has(p, FieldcraftPerks.SOUNDING_LINE) && FieldcraftPerks.sound(p, "fishing")) {
                done = true;
            } else if (ExileSkills.has(p, PLUMB_BOB)) {
                plumb(p, level);
                done = true;
            }
        } else if (held.isEmpty()) {
            done = crouch ? crouchedHand(p, level, pos, state) : singe(p, level, pos, e.getFace());
        } else if (crouch && held.canPerformAction(ItemAbilities.SHOVEL_DIG) && state.is(BlockTags.MINEABLE_WITH_SHOVEL)
                && ExileSkills.has(p, TEST_PIT)) {
            testPit(p, level, pos);
            done = true;
        } else if (isWaterBottle(held) && !state.is(BlockTags.CONVERTABLE_TO_MUD) && ExileSkills.has(p, WATER_LEVEL)) {
            waterLevel(p, level, pos);
            done = true;
        } else if (chisel(held) && DRESSED.containsKey(state.getBlock()) && ExileSkills.has(p, DRESS_STONE)) {
            done = dress(p, level, pos, state, held);
        } else if (ComposterBlock.COMPOSTABLES.containsKey(held.getItem()) && ExileSkills.has(p, COMPOST)
                && (state.is(Blocks.COARSE_DIRT) || state.is(Blocks.ROOTED_DIRT) || state.is(Blocks.DIRT_PATH))) {
            compost(p, level, pos, held);
            done = true;
        }
        if (done) ok(e);
    }

    /** A weight for a plumb bob or a sounding line: a nugget or a pebble. */
    static boolean weight(ItemStack s) { return s.is(NUGGETS) || s.is(PEBBLES); }

    static boolean isWaterBottle(ItemStack s) {
        return s.is(Items.POTION) && s.getOrDefault(net.minecraft.core.component.DataComponents.POTION_CONTENTS,
                net.minecraft.world.item.alchemy.PotionContents.EMPTY).is(net.minecraft.world.item.alchemy.Potions.WATER);
    }

    /** The crouched empty hand: Blow on It, Snuff, Listen at the Door, Shake It, whichever fits the block. */
    private static boolean crouchedHand(ServerPlayer p, ServerLevel level, BlockPos pos, BlockState state) {
        if (CampfireBlock.canLight(state) && ExileSkills.has(p, BLOW_ON_IT)) {
            level.setBlock(pos, state.setValue(CampfireBlock.LIT, true), Block.UPDATE_ALL_IMMEDIATE);
            level.playSound(null, pos, SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 0.4f, 1.6f);
            level.sendParticles(ParticleTypes.FLAME, pos.getX() + 0.5, pos.getY() + 0.4, pos.getZ() + 0.5, 6, 0.2, 0.1, 0.2, 0.01);
            ExileXp.awardFirst(p, Skill.named("emberskin"), 3.0, "blow_on_it");
            return true;
        }
        if (ExileSkills.has(p, SNUFF) && snuff(p, level, pos, state)) return true;
        if (state.getBlock() instanceof DoorBlock door && !door.isOpen(state) && ExileSkills.has(p, LISTEN)) {
            listen(p, level, pos);
            return true;
        }
        BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof Container box && !(be instanceof com.cybersicilian.exile_core.loot.find.FindBlockEntity)
                && ExileSkills.has(p, SHAKE_IT)) {
            shake(p, level, pos, be, box);
            return true;
        }
        return false;
    }

    /** Snuff: a lit candle goes out with only a wisp; a torch comes off the wall into the pack. Not a sound. */
    private static boolean snuff(ServerPlayer p, ServerLevel level, BlockPos pos, BlockState state) {
        if (state.getBlock() instanceof AbstractCandleBlock && state.hasProperty(AbstractCandleBlock.LIT)
                && state.getValue(AbstractCandleBlock.LIT)) {
            level.setBlock(pos, state.setValue(AbstractCandleBlock.LIT, false), Block.UPDATE_ALL_IMMEDIATE);
        } else if (state.is(Blocks.TORCH) || state.is(Blocks.WALL_TORCH) || state.is(Blocks.SOUL_TORCH) || state.is(Blocks.SOUL_WALL_TORCH)) {
            if (!level.mayInteract(p, pos)) return false;
            ItemStack torch = new ItemStack(state.is(Blocks.SOUL_TORCH) || state.is(Blocks.SOUL_WALL_TORCH) ? Items.SOUL_TORCH : Items.TORCH);
            level.removeBlock(pos, false);
            if (!p.getInventory().add(torch)) p.drop(torch, false);
        } else {
            return false;
        }
        level.sendParticles(p, ParticleTypes.SMOKE, false, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5, 2, 0.02, 0.05, 0.02, 0.0);
        ExileXp.awardFirst(p, Skill.named("sneaking"), 2.0, "snuff");
        return true;
    }

    /** Listen at the Door: each living thing within reach on the door's far side is marked. */
    private static void listen(ServerPlayer p, ServerLevel level, BlockPos door) {
        Vec3 centre = Vec3.atCenterOf(door), through = centre.subtract(p.getEyePosition()).normalize();
        AABB near = new AABB(door).inflate(LISTEN_REACH);
        int heard = 0;
        for (LivingEntity x : level.getEntitiesOfClass(LivingEntity.class, near, m -> m != p && m.isAlive())) {
            if (x.position().subtract(centre).dot(through) <= 0) continue;
            Cue.mark(p, x.blockPosition());
            if (++heard >= 8) break;
        }
        p.playNotifySound(SoundEvents.WOODEN_DOOR_CLOSE, SoundSource.BLOCKS, 0.15f, 0.5f);
        if (heard == 0) Cue.no(p, door, Why.EMPTY);
        ExileXp.awardFirst(p, Skill.named("lockpicking"), 3.0, "listen:" + door.asLong());
    }

    /** Shake It: a rattle, and the box's biggest stacks shown over it; it does not open. */
    private static void shake(ServerPlayer p, ServerLevel level, BlockPos pos, BlockEntity be, Container box) {
        if (be instanceof RandomizableContainerBlockEntity loot && loot.getLootTable() != null) loot.unpackLootTable(p);
        Map<Item, Integer> held = new LinkedHashMap<>();
        for (int i = 0; i < box.getContainerSize(); i++) {
            ItemStack s = box.getItem(i);
            if (!s.isEmpty()) held.merge(s.getItem(), s.getCount(), Integer::sum);
        }
        level.playSound(null, pos, SoundEvents.BUNDLE_INSERT, SoundSource.BLOCKS, 0.6f, 0.8f);
        if (held.isEmpty()) {
            Cue.no(p, pos, Why.EMPTY);
        } else {
            List<ItemStack> load = new ArrayList<>();
            held.entrySet().stream().sorted(Map.Entry.<Item, Integer>comparingByValue().reversed()).limit(8)
                    .forEach(en -> load.add(new ItemStack(en.getKey(), en.getValue())));
            Cue.showLoad(p, pos, load);
        }
        ExileXp.awardFirst(p, Skill.named("rummaging"), 2.0, "shake:" + pos.asLong());
    }

    /** Singe: a hand passed through fire burns off what clings, for a small burn. Only when something clings. */
    private static boolean singe(ServerPlayer p, ServerLevel level, BlockPos pos, Direction face) {
        BlockPos fire = face == null ? pos : pos.relative(face);
        if (!level.getBlockState(fire).is(BlockTags.FIRE) && !level.getBlockState(pos.above()).is(BlockTags.FIRE)) return false;
        if (!ExileSkills.has(p, SINGE) || STUCK_ON.stream().noneMatch(p::hasEffect)) return false;
        STUCK_ON.forEach(p::removeEffect);
        p.hurt(level.damageSources().inFire(), 1.0f);
        level.sendParticles(ParticleTypes.SMALL_FLAME, p.getX(), p.getY() + 1.0, p.getZ(), 8, 0.3, 0.4, 0.3, 0.01);
        ExileXp.awardFirst(p, Skill.named("emberskin"), 3.0, "singe");
        return true;
    }

    /** Test Pit: the distinct layers under the spot, top down, shown in turn; nothing is dug. */
    private static void testPit(ServerPlayer p, ServerLevel level, BlockPos pos) {
        List<ItemStack> layers = new ArrayList<>();
        Item last = Items.AIR;
        for (int d = 0; d < PIT_DEPTH && layers.size() < 8; d++) {
            Item layer = level.getBlockState(pos.below(d)).getBlock().asItem();
            if (layer == Items.AIR || layer == last) continue;
            layers.add(new ItemStack(layer));
            last = layer;
        }
        level.playSound(null, pos, SoundEvents.ROOTED_DIRT_HIT, SoundSource.BLOCKS, 0.6f, 0.9f);
        Cue.show(p, pos, layers.toArray(ItemStack[]::new));
        ExileXp.awardFirst(p, Skill.named("digging"), 3.0, "test_pit:" + BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock()));
    }

    /** Water Level: how far the row ahead runs flat at this height, as a dial; the first step up or down is marked. */
    private static void waterLevel(ServerPlayer p, ServerLevel level, BlockPos pos) {
        Direction ahead = p.getDirection();
        int run = 0;
        BlockPos step = null;
        for (int i = 1; i <= LEVEL_RUN; i++) {
            BlockPos next = pos.relative(ahead, i);
            boolean flat = level.getBlockState(next).isFaceSturdy(level, next, Direction.UP)
                    && level.getBlockState(next.above()).getCollisionShape(level, next.above()).isEmpty();
            if (!flat) {
                step = next;
                break;
            }
            run++;
        }
        Cue.glance(p, pos, Cue.Gauge.WATER, run / (double) LEVEL_RUN);
        if (step != null) Cue.mark(p, step);
        level.playSound(null, pos, SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 0.3f, 1.4f);
        ExileXp.awardFirst(p, Skill.named("precision"), 3.0, "water_level");
    }

    /** Dress Stone: the block becomes its dressed form in place; the chisel wears. */
    private static boolean dress(ServerPlayer p, ServerLevel level, BlockPos pos, BlockState state, ItemStack chisel) {
        if (!level.mayInteract(p, pos)) return false;
        BlockState dressed = DRESSED.get(state.getBlock()).defaultBlockState();
        if (state.hasProperty(RotatedPillarBlock.AXIS) && dressed.hasProperty(RotatedPillarBlock.AXIS)) {
            dressed = dressed.setValue(RotatedPillarBlock.AXIS, state.getValue(RotatedPillarBlock.AXIS));
        }
        level.setBlock(pos, dressed, Block.UPDATE_ALL);
        chisel.hurtAndBreak(1, p, EquipmentSlot.MAINHAND);
        level.playSound(null, pos, SoundEvents.STONE_HIT, SoundSource.BLOCKS, 0.8f, 1.3f);
        level.sendParticles(ParticleTypes.WHITE_ASH, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 10, 0.3, 0.1, 0.3, 0.01);
        ExileXp.awardFirst(p, Skill.named("masonry"), 3.0, "dress:" + BuiltInRegistries.BLOCK.getKey(state.getBlock()));
        return true;
    }

    /** Compost: one scrap buried; as often as a composter would take it, the ground turns to plain soil. */
    private static void compost(ServerPlayer p, ServerLevel level, BlockPos pos, ItemStack scrap) {
        float chance = ComposterBlock.COMPOSTABLES.getFloat(scrap.getItem());
        if (!p.getAbilities().instabuild) scrap.shrink(1);
        level.sendParticles(ParticleTypes.COMPOSTER, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 6, 0.3, 0.1, 0.3, 0.01);
        if (level.random.nextFloat() < chance) {
            level.setBlock(pos, Blocks.DIRT.defaultBlockState(), Block.UPDATE_ALL);
            level.playSound(null, pos, SoundEvents.COMPOSTER_FILL_SUCCESS, SoundSource.BLOCKS, 0.7f, 1.0f);
            ExileXp.awardFirst(p, Skill.named("waste_management"), 3.0, "compost");
        } else {
            level.playSound(null, pos, SoundEvents.COMPOSTER_FILL, SoundSource.BLOCKS, 0.7f, 1.0f);
        }
    }

    // ---- Eating ----------------------------------------------------------------------------------------------

    /** Savour: a dish eaten crouched shows what it was made from, from the first recipe that makes it. */
    private static void onEaten(LivingEntityUseItemEvent.Finish e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p) || !p.isShiftKeyDown()) return;
        ItemStack dish = e.getItem();
        if (!dish.has(net.minecraft.core.component.DataComponents.FOOD) || !ExileSkills.has(p, SAVOUR)) return;
        Optional<List<ItemStack>> found = ingredientsOf(p.serverLevel(), dish);
        if (found.isEmpty() || found.get().isEmpty()) return;
        Cue.show(p, Cue.hands(p), found.get().toArray(ItemStack[]::new));
        ExileXp.awardFirst(p, Skill.named("eating"), 2.0, "savour:" + path(dish));
    }

    static Optional<List<ItemStack>> ingredientsOf(ServerLevel level, ItemStack dish) {
        for (RecipeHolder<?> h : level.getRecipeManager().getRecipes()) {
            if (h.value().isSpecial() || !ItemStack.isSameItem(h.value().getResultItem(level.registryAccess()), dish)) continue;
            List<ItemStack> out = new ArrayList<>();
            List<Item> seen = new ArrayList<>();
            for (Ingredient in : h.value().getIngredients()) {
                ItemStack[] options = in.getItems();
                if (options.length == 0 || seen.contains(options[0].getItem())) continue;
                seen.add(options[0].getItem());
                out.add(options[0].copyWithCount(1));
                if (out.size() >= 8) break;
            }
            return Optional.of(out);
        }
        return Optional.empty();
    }
}
