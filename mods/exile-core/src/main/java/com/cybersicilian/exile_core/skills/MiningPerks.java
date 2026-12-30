package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.chemistry.Makeup;
import com.cybersicilian.exile_core.chemistry.MakeupData;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.mine.DeepMine;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.ItemStackedOnOtherEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;

/**
 * Mining's hand perks: Stone Stairs (crouch-dig a step down), Clean Break (stone comes out cut), Tap Test (knock on
 * stone and listen), Assayer (ore tooltips show grade), Lamp Hook (fit a lamp onto any helmet for hands-free cave
 * light), and Masonry's Hollow Knock (knock on a built stone wall for the rooms behind it). Pebble Drop is in
 * {@link ThrownStones}. Tunneler, Dust Mask and Stoneheart live in {@link SettlePerks}; Float, Cave Sense and Gas Nose
 * in {@link MiningSense}; Vein Chaser, Blast Charges and Survey Stakes in {@link MiningVeins}; Dowsing in
 * {@link Dowsing}; Shoring in {@link Shoring} (all started from {@link #init}).
 */
public final class MiningPerks {
    public static final String STONE_STAIRS = "mining.stone_stairs", CLEAN_BREAK = "mining.clean_break", TAP_TEST = "mining.tap_test",
            ASSAYER = "mining.assayer", LAMP_HOOK = "mining.lamp_hook", HOLLOW_KNOCK = "masonry.hollow_knock";
    static final String HELMET_LAMP_KEY = "exile_helmet_lamp";
    /** How deep a knock carries into the rock. */
    static final int TAP_DEPTH = 6, TAP_EVERY = 10;
    /** What Clean Break turns rubble into, where the name alone doesn't say (see {@link #cut}). */
    static final Map<Item, Item> CUT = Map.of(Items.COBBLESTONE, Items.STONE_BRICKS, Items.BLACKSTONE, Items.POLISHED_BLACKSTONE_BRICKS);

    private static final Map<Player, Long> LAST_TAP = new WeakHashMap<>();
    /** Set while Stone Stairs cuts its extra blocks, so they don't cut more. */
    private static boolean cutting;

    private MiningPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(MiningPerks::onDrops);
        NeoForge.EVENT_BUS.addListener(MiningPerks::onKnock);
        NeoForge.EVENT_BUS.addListener(MiningPerks::onLampHook);
        SkinPerks.lightsWhile(p -> hasLamp(p.getItemBySlot(EquipmentSlot.HEAD)));
        if (FMLEnvironment.dist == Dist.CLIENT) {
            NeoForge.EVENT_BUS.addListener(MiningPerks::onTooltip);
        }
        MiningSense.init();
        MiningVeins.init();
        WayBack.init();
        Dowsing.init();
        Shoring.init();
    }

    /** Whether {@code helmet} has a lamp fitted on its hook ({@link #LAMP_HOOK}). */
    public static boolean hasLamp(ItemStack helmet) {
        return !helmet.isEmpty() && helmet.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(HELMET_LAMP_KEY);
    }

    /** Show the actual dominant compound and its approximate share, without inferring smelting yield. */
    public static String oreGrade(ItemStack stack) {
        Makeup m = MakeupData.of(stack);
        if (m.parts().isEmpty()) return m.elements().isEmpty() ? "?" : m.elements().getFirst();
        var main = m.parts().getFirst();
        long total = m.parts().stream().mapToLong(Makeup.Part::parts).sum();
        return main.compound().name() + " " + Math.round(100.0 * main.parts() / total) + "%";
    }

    /** Lamp Hook: right-click a lantern, torch, or Davy lamp onto a helmet in inventory to fit a headlamp. */
    private static void onLampHook(ItemStackedOnOtherEvent e) {
        if (!(e.getPlayer() instanceof ServerPlayer p) || e.getClickAction() != ClickAction.SECONDARY
                || !NicheActs.real(p) || !e.getSlot().allowModification(p) || !ExileSkills.has(p, LAMP_HOOK)) return;
        ItemStack helmet = e.getStackedOnItem();
        ItemStack lamp = e.getCarriedItem();
        if (!(helmet.getItem() instanceof ArmorItem a) || a.getType() != ArmorItem.Type.HELMET
                || helmet.getCount() != 1) return;
        if (lamp.is(Items.SHEARS) && hasLamp(helmet)) {
            var saved = PerkAction.tag(helmet);
            // Older hooks only recorded a boolean. Their fitted light can still be recovered as a torch.
            ItemStack fitted = saved.contains(HELMET_LAMP_KEY, net.minecraft.nbt.Tag.TAG_COMPOUND)
                    ? ItemStack.parseOptional(p.registryAccess(), saved.getCompound(HELMET_LAMP_KEY))
                    : new ItemStack(Items.TORCH);
            if (!isLamp(fitted)) return;
            e.setCanceled(true);
            CustomData.update(DataComponents.CUSTOM_DATA, helmet, tag -> tag.remove(HELMET_LAMP_KEY));
            e.getSlot().setChanged();
            p.getInventory().placeItemBackInInventory(fitted.copyWithCount(1));
            return;
        }
        if (!isLamp(lamp)) return;
        e.setCanceled(true);
        if (hasLamp(helmet)) {
            Cue.no(p, Why.DONE);
            return;
        }
        CustomData.update(DataComponents.CUSTOM_DATA, helmet, tag ->
                tag.put(HELMET_LAMP_KEY, lamp.copyWithCount(1).save(p.registryAccess())));
        if (!p.getAbilities().instabuild) lamp.shrink(1);
        e.getSlot().setChanged();
        ExileXp.awardFirst(p, Skill.MINING, 4.0, "lamp_hook:" + BuiltInRegistries.ITEM.getKey(helmet.getItem()));
        p.level().playSound(null, p.blockPosition(), SoundEvents.LANTERN_PLACE, SoundSource.PLAYERS, 0.7F, 1.2F);
    }

    static boolean isLamp(ItemStack stack) {
        return !stack.isEmpty() && (stack.is(Items.LANTERN) || stack.is(Items.SOUL_LANTERN)
                || stack.is(Items.TORCH) || stack.is(Items.SOUL_TORCH) || stack.is(DeepMine.DAVY_LAMP.get()));
    }

    /** Assayer and fitted lights in inventory. */
    private static void onTooltip(ItemTooltipEvent e) {
        ItemStack stack = e.getItemStack();
        if (stack.isEmpty()) return;
        if (hasLamp(stack)) {
            e.getToolTip().add(Component.translatable("exile_core.mining.lamp_hook").withStyle(ChatFormatting.YELLOW));
        }
        if (FightSync.clientHas(ASSAYER) && (stack.is(Tags.Items.ORES) || stack.is(Tags.Items.RAW_MATERIALS))) {
            Makeup m = MakeupData.of(stack);
            String els = m.elements().isEmpty() ? "?" : String.join(", ", m.elements());
            e.getToolTip().add(Component.translatable("exile_core.mining.assayer_grade", oreGrade(stack), els)
                    .withStyle(ChatFormatting.GOLD));
        }
    }

    private static boolean stone(BlockState s) { return s.is(BlockTags.BASE_STONE_OVERWORLD) || s.is(Tags.Blocks.STONES); }

    /** Stone Stairs: crouch-mining the stone ahead at your feet also cuts the block above it and the one below, a step down. */
    static void cutSingle(ServerPlayer p,BlockPos b) {
        boolean previous = cutting;
        cutting = true;
        try { p.gameMode.destroyBlock(b); } finally { cutting = previous; }
    }

    static boolean cuttingSingle() { return cutting; }

    /** Only step down through the next face, over a solid landing with headroom. */
    static java.util.List<BlockPos> additionalCuts(ServerPlayer p, BlockPos pos, BlockState state) {
        if (!p.isCrouching() || pos.getY() != p.getBlockY() || !stone(state)
                || pos.distManhattan(p.blockPosition()) != 1 || !p.hasCorrectToolForDrops(state)
                || !ExileSkills.has(p, STONE_STAIRS) || FieldMarks.scored(p, pos)) return java.util.List.of();
        var level = p.serverLevel();
        BlockPos floor = pos.below(2);
        if (!level.getBlockState(floor).isFaceSturdy(level, floor, Direction.UP)) return java.util.List.of();
        var cuts = new java.util.ArrayList<BlockPos>(2);
        for (BlockPos other : new BlockPos[]{pos.above(), pos.below()}) {
            var s = level.getBlockState(other);
            if (s.isAir()) continue;
            if (!stone(s) || s.hasBlockEntity() || !s.getFluidState().isEmpty()
                    || !p.hasCorrectToolForDrops(s) || s.getDestroySpeed(level, other) < 0) return java.util.List.of();
            cuts.add(other);
        }
        return cuts;
    }

    static void registerCuts() {
        PerkAction.add("mining.clean_break", "a pickaxe", "Switch between rubble and cut bricks when mining stone.",
                c -> c.h.canPerformAction(net.neoforged.neoforge.common.ItemAbilities.PICKAXE_DIG),
                c -> switchCut(c, CLEAN_BREAK));
        PerkAction.add("mining.tunneler", "a mining tool", "Switch between single cuts and a two-block passage through soft stone.",
                c -> c.h.isDamageableItem() && (c.h.canPerformAction(net.neoforged.neoforge.common.ItemAbilities.PICKAXE_DIG)
                        || c.h.canPerformAction(net.neoforged.neoforge.common.ItemAbilities.SHOVEL_DIG)),
                c -> switchCut(c, SettlePerks.TUNNELER));
    }

    private static boolean switchCut(PerkAction c, String key) {
        boolean paused = !c.data.getBoolean(key + ".paused");
        c.data.putBoolean(key + ".paused", paused);
        return c.say(PerkAction.displayName(key) + (paused ? " ×" : " ✓"));
    }

    /** Clean Break: rubble from stone you mine comes out as cut stone. */
    private static void onDrops(BlockDropsEvent e) {
        if (!(e.getBreaker() instanceof ServerPlayer p) || !NicheActs.real(p) || !stone(e.getState()) || !ExileSkills.has(p, CLEAN_BREAK)
                || PerkAction.state(p).getBoolean(CLEAN_BREAK + ".paused")) return;
        for (ItemEntity drop : e.getDrops()) {
            Item cut = cut(drop.getItem().getItem());
            if (cut != null) drop.setItem(new ItemStack(cut, drop.getItem().getCount()));
        }
    }

    /**
     * The cut block for a rubble item: the table first, then by name in the rubble's own namespace, so every rock of the
     * pack is covered ("cobbled_deepslate" and "x_cobblestone" or "x_cobble" become "x_bricks"). Null when none exists.
     */
    static Item cut(Item rubble) {
        Item known = CUT.get(rubble);
        if (known != null) return known;
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(rubble);
        String path = id.getPath(), rock = path.startsWith("cobbled_") ? path.substring(8)
                : path.endsWith("_cobblestone") ? path.substring(0, path.length() - 12)
                : path.endsWith("_cobble") ? path.substring(0, path.length() - 7) : null;
        if (rock == null) return null;
        return BuiltInRegistries.ITEM.getOptional(id.withPath(rock + "_bricks")).orElse(null);
    }

    /**
     * Tap Test: crouch and hit stone with an empty hand. A bright ring means ore lies behind it, a hollow knock an open
     * cave, a dull thud solid rock; the nearer it lies, the higher the note.
     */
    private static void onKnock(PlayerInteractEvent.LeftClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getAction() != PlayerInteractEvent.LeftClickBlock.Action.START
                || !p.isCrouching() || !p.getMainHandItem().isEmpty() || !NicheActs.real(p)) return;
        ServerLevel level = p.serverLevel();
        BlockPos pos = e.getPos();
        BlockState knocked = level.getBlockState(pos);
        // Tap Test reads natural rock for ore and caves; Hollow Knock reads built stone (anything that rings like stone
        // on a note block) for the rooms and passages behind it, never for ore.
        boolean tap = stone(knocked) && ExileSkills.has(p, TAP_TEST);
        boolean hollow = (stone(knocked) || knocked.instrument() == NoteBlockInstrument.BASEDRUM)
                && ExileSkills.has(p, HOLLOW_KNOCK);
        if (!tap && !hollow) return;
        long now = level.getGameTime();
        Long last = LAST_TAP.get(p);
        if (last != null && now - last < TAP_EVERY) return;
        LAST_TAP.put(p, now);
        Direction in = e.getFace() == null ? p.getDirection() : e.getFace().getOpposite();
        SoundEvent sound = SoundEvents.STONE_HIT;
        float pitch = 0.6F;
        for (int d = 1; d <= TAP_DEPTH; d++) {
            var at = pos.relative(in,d);
            if (!level.hasChunkAt(at)) break;
            BlockState s = level.getBlockState(at);
            float near = 2.0F - 1.2F * (d - 1) / (TAP_DEPTH - 1);
            if (tap && s.is(Tags.Blocks.ORES)) { sound = SoundEvents.NOTE_BLOCK_BELL.value(); pitch = near; break; }
            if (s.isAir() && (!hollow || level.isEmptyBlock(at.above()) || level.isEmptyBlock(at.below()))) { sound = SoundEvents.NOTE_BLOCK_BASEDRUM.value(); pitch = near * 0.6F; break; }
        }
        level.playSound(null, pos, sound, SoundSource.PLAYERS, 0.9F, pitch);
    }
}
