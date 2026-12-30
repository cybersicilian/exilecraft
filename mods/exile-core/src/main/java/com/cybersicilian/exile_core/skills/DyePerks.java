package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.company.Fellows;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.vanity.dye.CarriedDye;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.AbstractBannerBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.maps.MapBanner;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.AnvilUpdateEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Dyeing by colour name (#1819, #1821). A thing is dyeable when its id names a colour and the same id with another
 * colour exists ({@code red_wool} to {@code blue_wool}, {@code white_stained_glass_pane}, a mod's own
 * {@code <colour>_tiles}); a few undyed bases (terracotta, glass, glass pane, candle) take a colour too.
 * <ul>
 *   <li><b>Dyeing's Dip</b>: sneak-use a water cauldron (the dye vat) holding a dyeable stack, with a dye in the off
 *       hand: the whole stack takes the colour, one dye for every {@link #PER_DYE} items, and the vat loses a level.</li>
 *   <li><b>Tailoring's Dye Vats</b>: sneak-use a dyeable block in the world with a dye in hand and it takes the colour
 *       where it stands, one dye a block. Blocks that keep a block entity (beds, banners, boxes) are left alone.</li>
 *   <li><b>Dyeing's Banner Mark</b>: placing or sneak-using a banner pins its colour and name onto your
 *       and nearby or distant online allies' carried maps covering the spot.</li>
 *   <li><b>Dyeing's Camouflage</b>: wearing cloth dyed to the local biome's palette cuts hostile detection past 10
 *       blocks (especially when crouched).</li>
 *   <li><b>Dyeing's Colourfast</b>: gear you dye stamps its RGB into custom data and keeps its dye colour across every
 *       anvil repair, crafting repair, or reforge.</li>
 * </ul>
 */
public final class DyePerks {
    public static final String DIP = "dyeing.dip", DYE_VATS = "tailoring.dye_vats",
            BANNER_MARK = "dyeing.banner_mark", CAMOUFLAGE = "dyeing.camouflage", COLOURFAST = "dyeing.colourfast";
    static final int PER_DYE = 8;
    static final double CAMO_SAFE_DIST = 10.0;
    static final String COLOURFAST_RGB = "exile_colourfast_rgb";
    /** Vanilla's undyed bases and the stem their dyed kin share. */
    static final Map<String, String> UNDYED = Map.of("terracotta", "terracotta", "glass", "stained_glass",
            "glass_pane", "stained_glass_pane", "candle", "candle");

    private DyePerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(DyePerks::onUseBlock);
        NeoForge.EVENT_BUS.addListener(DyePerks::onPlaceBanner);
        NeoForge.EVENT_BUS.addListener(DyePerks::onTarget);
        NeoForge.EVENT_BUS.addListener(DyePerks::onAnvil);
        NeoForge.EVENT_BUS.addListener(DyePerks::onCraft);
        NeoForge.EVENT_BUS.addListener(DyePerks::onTick);
    }

    static @Nullable DyeColor dyeOf(ItemStack s) {
        return s.getItem() instanceof DyeItem d ? d.getDyeColor() : null;
    }

    /** The id of {@code id} in {@code colour}, when it names a colour (or is an undyed base) and that id exists. */
    static Optional<ResourceLocation> recoloured(ResourceLocation id, DyeColor colour, java.util.function.Predicate<ResourceLocation> exists) {
        String path = id.getPath(), stem = null;
        int longest = 0;
        for (DyeColor c : DyeColor.values()) {
            String prefix = c.getName() + "_";
            if (path.startsWith(prefix) && prefix.length() > longest) {
                longest = prefix.length();
                stem = path.substring(longest);
            }
        }
        if (stem == null && id.getNamespace().equals("minecraft")) stem = UNDYED.get(path);
        if (stem == null) return Optional.empty();
        ResourceLocation to = ResourceLocation.fromNamespaceAndPath(id.getNamespace(), colour.getName() + "_" + stem);
        return to.equals(id) || !exists.test(to) ? Optional.empty() : Optional.of(to);
    }

    static Optional<Item> recoloured(Item item, DyeColor colour) {
        return recoloured(BuiltInRegistries.ITEM.getKey(item), colour, BuiltInRegistries.ITEM::containsKey).map(BuiltInRegistries.ITEM::get);
    }

    static Optional<Block> recoloured(Block block, DyeColor colour) {
        return recoloured(BuiltInRegistries.BLOCK.getKey(block), colour, BuiltInRegistries.BLOCK::containsKey).map(BuiltInRegistries.BLOCK::get);
    }

    private static void onUseBlock(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getHand() != InteractionHand.MAIN_HAND || !p.isShiftKeyDown()
                || !NicheActs.real(p)) return;
        BlockPos pos = e.getPos();
        if (!PerkAction.allowed(p,pos) || com.cybersicilian.exile_core.lockpick.Locks.keepsOut(p.serverLevel(), pos, p)) return;
        BlockState state = p.level().getBlockState(pos);
        if (state.is(Blocks.WATER_CAULDRON)) {
            if (dip(p, pos, state)) done(e, p, pos);
        } else if (state.getBlock() instanceof AbstractBannerBlock && ExileSkills.has(p, BANNER_MARK)) {
            if (markBanner(p, pos) > 0) {
                e.setCanceled(true);
                e.setCancellationResult(InteractionResult.SUCCESS);
            }
        } else if (inPlace(p, pos, state)) {
            done(e, p, pos);
        }
    }

    /** Banner Mark: placing a banner flies it on your and your allies' filled maps. */
    private static void onPlaceBanner(BlockEvent.EntityPlaceEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !(e.getPlacedBlock().getBlock() instanceof AbstractBannerBlock)
                || !NicheActs.real(p) || !ExileSkills.has(p, BANNER_MARK)) return;
        markBanner(p, e.getPos());
    }

    /** Marks {@code pos} on filled maps carried by {@code p} and their online party/house allies. */
    public static int markBanner(ServerPlayer p, BlockPos pos) {
        ServerLevel level = p.serverLevel();
        List<ServerPlayer> group = new ArrayList<>();
        group.add(p);
        for (ServerPlayer o : level.players()) {
            if (o != p && (Fellows.sameParty(p, o) || Fellows.housemate(p, Characters.id(o)))) group.add(o);
        }
        int marked = 0;
        var banner = MapBanner.fromWorld(level, pos);
        if (banner == null) return 0;
        var seen = new java.util.HashSet<MapItemSavedData>();
        for (ServerPlayer member : group) {
            for (int i = 0; i < member.getInventory().getContainerSize(); i++) {
                ItemStack stack = member.getInventory().getItem(i);
                if (!stack.is(Items.FILLED_MAP)) continue;
                MapItemSavedData data = MapItem.getSavedData(stack, level);
                if (data == null || !ChartPerks.covers(data, level, pos)) continue;
                // Copies share the map. A second toggle at the same banner would erase the rally point.
                if (seen.add(data) && (data.getBanners().contains(banner) || data.toggleBanner(level, pos))) marked++;
            }
        }
        if (marked > 0) {
            Cue.burst(level, pos.getCenter().add(0, 0.5, 0), SoundEvents.UI_LOOM_TAKE_RESULT, 0.6F, 1.1F,
                    ParticleTypes.WAX_ON, 4);
        }
        return marked;
    }

    /** Camouflage: dyed cloth matching the local biome hides you past 10 blocks. */
    private static void onTarget(LivingChangeTargetEvent e) {
        if (!(e.getNewAboutToBeSetTarget() instanceof ServerPlayer p) || e.getEntity().getType().is(Tags.EntityTypes.BOSSES)
                || !NicheActs.real(p) || !ExileSkills.has(p, CAMOUFLAGE)) return;
        if (e.getEntity().distanceToSqr(p) <= CAMO_SAFE_DIST * CAMO_SAFE_DIST) return;
        int matched = matchingDyedPieces(p);
        if (matched >= 2 || (matched >= 1 && p.isCrouching())) e.setCanceled(true);
    }

    /** How many worn armour pieces carry a dye colour harmonising with the player's current biome. */
    public static int matchingDyedPieces(ServerPlayer p) {
        Biome biome = p.level().getBiome(p.blockPosition()).value();
        float temp = biome.getBaseTemperature();
        int count = 0;
        for (EquipmentSlot slot : new EquipmentSlot[] { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET }) {
            ItemStack s = p.getItemBySlot(slot);
            if (s.isEmpty()) continue;
            DyedItemColor dyed = s.get(DataComponents.DYED_COLOR);
            int rgb = dyed != null ? dyed.rgb() & 0xffffff : carriedRgb(s);
            if (rgb >= 0 && matchesBiome(rgb, temp)) count++;
        }
        return count;
    }

    private static int carriedRgb(ItemStack s) {
        ItemStack dye = CarriedDye.of(s);
        DyeColor c = dyeOf(dye);
        return c != null ? c.getTextureDiffuseColor() & 0xffffff : -1;
    }

    static boolean matchesBiome(int rgb, float temp) {
        int r = (rgb >> 16) & 0xFF, g = (rgb >> 8) & 0xFF, b = rgb & 0xFF;
        if (temp < 0.25f) return (r + g + b) >= 420 || b >= r + 25;         // snow, ice, tundra: pale or cool blues
        if (temp >= 1.2f) return r >= 130 && r >= b + 25;                   // desert, badlands, savanna: warm earth/sand
        return g >= b - 10 && (g >= 70 || (r <= 140 && b <= 120));          // forest, plains, swamp: greens, browns, greys
    }

    /** Colourfast: keep dye colour on anvil repair/rename outputs. */
    private static void onAnvil(AnvilUpdateEvent e) {
        if (!(e.getPlayer() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        ItemStack left = e.getLeft(), out = e.getOutput();
        if (left.isEmpty() || out.isEmpty() || !left.is(out.getItem())) return;
        if (!ExileSkills.has(p, COLOURFAST) && !isColourfast(left)) return;
        DyedItemColor dyed = left.get(DataComponents.DYED_COLOR);
        if (dyed != null) {
            out.set(DataComponents.DYED_COLOR, dyed);
            stampColourfast(out, dyed.rgb());
        } else if (isColourfast(left)) {
            int rgb = left.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getInt(COLOURFAST_RGB);
            out.set(DataComponents.DYED_COLOR, new DyedItemColor(rgb, true));
            stampColourfast(out, rgb);
        }
    }

    /** Colourfast: stamp freshly dyed gear and preserve colour across crafting repairs. */
    private static void onCraft(PlayerEvent.ItemCraftedEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        ItemStack out = e.getCrafting();
        if (out.isEmpty()) return;
        DyedItemColor outDye = out.get(DataComponents.DYED_COLOR);
        if (outDye != null && ExileSkills.has(p, COLOURFAST)) {
            stampColourfast(out, outDye.rgb());
            return;
        }
        for (int i = 0; i < e.getInventory().getContainerSize(); i++) {
            ItemStack in = e.getInventory().getItem(i);
            if (!in.is(out.getItem()) || !isColourfast(in)) continue;
            int rgb = in.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getInt(COLOURFAST_RGB);
            out.set(DataComponents.DYED_COLOR, new DyedItemColor(rgb, true));
            stampColourfast(out, rgb);
            return;
        }
    }

    /** Colourfast: stamp dyed gear held/worn by the perk holder, and restore colour if a reforge ever strips it. */
    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % 40 != 13 || !NicheActs.real(p)) return;
        boolean hasPerk = ExileSkills.has(p, COLOURFAST);
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            ItemStack s = p.getInventory().getItem(i);
            if (s.isEmpty()) continue;
            DyedItemColor dyed = s.get(DataComponents.DYED_COLOR);
            if (dyed != null && hasPerk) {
                int saved = isColourfast(s)
                        ? s.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getInt(COLOURFAST_RGB)
                        : Integer.MIN_VALUE;
                if (saved != dyed.rgb()) stampColourfast(s, dyed.rgb());
            } else if (dyed == null && isColourfast(s)) {
                int rgb = s.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getInt(COLOURFAST_RGB);
                s.set(DataComponents.DYED_COLOR, new DyedItemColor(rgb, true));
            }
        }
    }

    public static boolean isColourfast(ItemStack s) {
        return !s.isEmpty() && s.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(COLOURFAST_RGB);
    }

    static final String LINING_RGB = "exile_lining_rgb";

    static void clearFinish(ItemStack stack) {
        stack.remove(DataComponents.DYED_COLOR);
        if (!stack.has(DataComponents.CUSTOM_DATA)) return;
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
            tag.remove(COLOURFAST_RGB);
            tag.remove(LINING_RGB);
        });
    }

    static int blend(int face, int dye) {
        return (face & dye & 0xffffff) + (((face ^ dye) & 0xfefefe) >> 1);
    }

    static int shade(ItemStack gear, DyeColor dye) {
        var face = gear.get(DataComponents.DYED_COLOR);
        int rgb = dye.getTextureDiffuseColor() & 0xffffff;
        return face == null ? rgb : blend(face.rgb(), rgb);
    }

    static boolean swatch(PerkAction c) {
        var dye = ((DyeItem)c.h.getItem()).getDyeColor();
        boolean paper = c.o.is(Items.PAPER);
        int rgb = shade(c.o, dye);
        var preview = paper ? new ItemStack(Items.LEATHER_CHESTPLATE) : c.o.copy();
        preview.set(DataComponents.DYED_COLOR, new DyedItemColor(rgb, true));
        c.show(preview);
        return c.say(matchesBiome(rgb, c.l.getBiome(c.p.blockPosition()).value().getBaseTemperature())
                ? "This shade blends in here." : "This shade stands out here.");
    }

    static boolean dyeCloth(PerkAction c) {
        var dye = ((DyeItem)c.o.getItem()).getDyeColor();
        var old = c.h.get(DataComponents.DYED_COLOR);
        int rgb = shade(c.h, dye);
        if (old != null && (old.rgb() & 0xffffff) == rgb) return false;
        if (ExileSkills.has(c.p, COLOURFAST)) {
            if (old != null) CustomData.update(DataComponents.CUSTOM_DATA, c.h,
                    tag -> tag.putInt(LINING_RGB, old.rgb() & 0xffffff));
            stampColourfast(c.h, rgb);
        }
        c.h.set(DataComponents.DYED_COLOR, new DyedItemColor(rgb,true));
        c.o.consume(1,c.p);
        return true;
    }

    static boolean reverse(ItemStack gear) {
        var face = gear.get(DataComponents.DYED_COLOR);
        var tag = PerkAction.tag(gear);
        if (face == null || !tag.contains(LINING_RGB)) return false;
        int next = tag.getInt(LINING_RGB);
        gear.set(DataComponents.DYED_COLOR, new DyedItemColor(next,true));
        CustomData.update(DataComponents.CUSTOM_DATA, gear, data -> {
            data.putInt(LINING_RGB,face.rgb() & 0xffffff);
            data.putInt(COLOURFAST_RGB,next);
        });
        return true;
    }

    public static void stampColourfast(ItemStack s, int rgb) {
        CustomData.update(DataComponents.CUSTOM_DATA, s, tag -> tag.putInt(COLOURFAST_RGB, rgb));
    }

    private static void done(PlayerInteractEvent.RightClickBlock e, ServerPlayer p, BlockPos pos) {
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        p.level().playSound(null, pos, SoundEvents.BUCKET_EMPTY, SoundSource.PLAYERS, 0.5f, 1.4f);
    }

    /** Dip: the stack in hand takes the off hand's colour in the vat. */
    private static boolean dip(ServerPlayer p, BlockPos pos, BlockState vat) {
        ItemStack stack = p.getMainHandItem(), dye = p.getOffhandItem();
        DyeColor colour = dyeOf(dye);
        if (colour == null || stack.isEmpty() || !ExileSkills.has(p, DIP)) return false;
        Optional<Item> to = recoloured(stack.getItem(), colour);
        int cost = (stack.getCount() + PER_DYE - 1) / PER_DYE;
        if (to.isEmpty() || dye.getCount() < cost) return false;
        ItemStack out = stack.transmuteCopy(to.get(), stack.getCount());
        clearFinish(out);
        p.setItemInHand(InteractionHand.MAIN_HAND, out);
        if (!p.getAbilities().instabuild) dye.shrink(cost);
        LayeredCauldronBlock.lowerFillLevel(vat, p.level(), pos);
        return true;
    }

    /** Dye Vats: the block takes the colour of the dye in hand where it stands. */
    private static boolean inPlace(ServerPlayer p, BlockPos pos, BlockState state) {
        ItemStack dye = p.getMainHandItem();
        DyeColor colour = dyeOf(dye);
        if (colour == null || state.hasBlockEntity() || !ExileSkills.has(p, DYE_VATS)) return false;
        Optional<Block> to = recoloured(state.getBlock(), colour);
        if (to.isEmpty()) return false;
        if (!p.level().setBlock(pos, to.get().withPropertiesOf(state), Block.UPDATE_ALL)) return false;
        if (!p.getAbilities().instabuild) dye.shrink(1);
        return true;
    }
}
