package com.cybersicilian.exile_wilderness.world.landmark;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_wilderness.ExileWilderness;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * The blade in the stone (#1181, thin spot 10): a rare wayside of Acts 1-2 where an Iteration of an earlier cycle fell
 * with their blade, still driven into a mossy boulder. It is a find, not a fight: a player strong enough to work it
 * loose (Construction {@link #LIFT_LEVEL}) or holding a bar to lever it ({@link #PRY_BARS}) draws it by using the stone.
 * What comes out is a legendary at the landmark's acts (rule 6): an Act 1 or 2 melee artefact while one is unclaimed on
 * the server, else a graded sword of rolled materials ({@link #FALLBACK}). The blade on show is an invisible marker
 * armour stand's (it never drops); the find is rolled when drawn, since artefacts are claimed on the live server.
 */
public final class BladeStone {
    /** The persistent-data mark on the stand that shows the blade. */
    static final String MARK = "exile_wilderness.blade_stone";
    /** Construction that works the blade loose by hand: a full chest's lift (Construction's own unlocks). */
    public static final int LIFT_LEVEL = 20;
    /** Bars that lever the blade out at any skill. */
    public static final TagKey<Item> PRY_BARS = TagKey.create(Registries.ITEM, ExileWilderness.id("pry_bars"));
    /** The finds tried in turn, a random one first: the Act 1 and 2 melee artefacts (each yields nothing once claimed). */
    static final List<ResourceLocation> ARTEFACTS = List.of(
            ResourceLocation.fromNamespaceAndPath("exile_tinkers", "artefacts/gelcutter"),
            ResourceLocation.fromNamespaceAndPath("exile_tinkers", "artefacts/silver_reaping_scythe"));
    /** The find when every artefact is claimed: a legendary-graded sword of rolled Act 1-2 materials. */
    static final ResourceLocation FALLBACK = ExileWilderness.id("landmark/blade_stone");

    private BladeStone() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(BladeStone::onUse);
    }

    /** The boulder, the moss about it, and the blade in its top. Facing-free: a stone is round. */
    static void build(LandmarkPiece piece, Placer pl, RandomSource rnd) {
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                boolean corner = Math.abs(x) + Math.abs(z) == 2;
                pl.footing(x, -1, z, Blocks.STONE.defaultBlockState(), 3);
                pl.set(x, 0, z, rock(rnd));
                if (!corner) pl.set(x, 1, z, x == 0 && z == 0 ? Blocks.MOSSY_COBBLESTONE.defaultBlockState() : rock(rnd));
            }
        }
        for (int i = 0; i < 6; i++) {
            int x = rnd.nextInt(7) - 3, z = rnd.nextInt(7) - 3;
            if (Math.abs(x) > 1 || Math.abs(z) > 1) pl.set(x, 0, z, Blocks.MOSS_CARPET.defaultBlockState());
        }
        BlockPos top = pl.world(0, 2, 0);
        if (!pl.inside(top)) return;
        ArmorStand stand = stand(pl.level.getLevel(), Vec3.atBottomCenterOf(top));
        if (stand != null) pl.level.addFreshEntity(stand);
    }

    private static BlockState rock(RandomSource rnd) {
        return switch (rnd.nextInt(4)) {
            case 0 -> Blocks.MOSSY_COBBLESTONE.defaultBlockState();
            case 1 -> Blocks.ANDESITE.defaultBlockState();
            default -> Blocks.STONE.defaultBlockState();
        };
    }

    /**
     * The stand that shows the blade: small, invisible, a marker (no hitbox, never hurt, never drops), its right arm
     * swung back so the sword it holds points down into the stone. The pose is to be checked by eye in a boot.
     */
    static ArmorStand stand(ServerLevel level, Vec3 top) {
        CompoundTag tag = new CompoundTag();
        tag.putString("id", "minecraft:armor_stand");
        tag.putBoolean("Invisible", true);
        tag.putBoolean("Marker", true);
        tag.putBoolean("Small", true);
        tag.putBoolean("NoGravity", true);
        tag.putBoolean("Invulnerable", true);
        tag.putBoolean("ShowArms", true);
        tag.putInt("DisabledSlots", 4144959);
        CompoundTag pose = new CompoundTag();
        ListTag arm = new ListTag();
        for (float f : new float[] {90F, 0F, 0F}) arm.add(FloatTag.valueOf(f));
        pose.put("RightArm", arm);
        tag.put("Pose", pose);
        ArmorStand stand = EntityType.create(tag, level).filter(e -> e instanceof ArmorStand).map(e -> (ArmorStand) e).orElse(null);
        if (stand == null) return null;
        stand.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(net.minecraft.world.item.Items.IRON_SWORD));
        stand.moveTo(top.x, top.y - 0.4, top.z - 0.3, 0F, 0F);
        stand.getPersistentData().putBoolean(MARK, true);
        return stand;
    }

    /** The blade's stand on or beside the used block, or null. */
    static ArmorStand bladeAt(ServerLevel level, BlockPos pos) {
        List<ArmorStand> found = level.getEntitiesOfClass(ArmorStand.class, new AABB(pos).inflate(1.5),
                s -> s.getPersistentData().getBoolean(MARK));
        return found.isEmpty() ? null : found.get(0);
    }

    /** Whether this player can draw the blade: strong enough, or holding a bar. */
    public static boolean canDraw(ServerPlayer player) {
        return ExileSkills.level(player, Skill.CONSTRUCTION) >= LIFT_LEVEL || player.getMainHandItem().is(PRY_BARS);
    }

    static void onUse(PlayerInteractEvent.RightClickBlock e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer player)
                || !(e.getLevel() instanceof ServerLevel level)) return;
        ArmorStand stand = bladeAt(level, e.getPos());
        if (stand == null) return;
        e.setCanceled(true);
        if (!canDraw(player)) {
            Cue.no(player, e.getPos(), Why.UNSKILLED);
            level.playSound(null, e.getPos(), SoundEvents.STONE_HIT, SoundSource.BLOCKS, 1F, 0.6F);
            return;
        }
        ItemStack blade = draw(level, player, stand.position());
        if (blade.isEmpty()) return;   // no Tinkers to make it: the blade stays where it is
        stand.discard();
        level.playSound(null, e.getPos(), SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, 1F, 0.8F);
        if (!player.getInventory().add(blade)) player.drop(blade, false);
    }

    /** Rolls the find: each artefact in a random order, the first that yields; else the fallback sword. */
    static ItemStack draw(ServerLevel level, ServerPlayer player, Vec3 at) {
        List<ResourceLocation> order = new ArrayList<>(ARTEFACTS);
        java.util.Collections.shuffle(order, new java.util.Random(level.random.nextLong()));
        order.add(FALLBACK);
        LootParams params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, at)
                .withParameter(LootContextParams.THIS_ENTITY, (Entity) player).withLuck(player.getLuck())
                .create(LootContextParamSets.CHEST);
        for (ResourceLocation id : order) {
            LootTable table = level.getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, id));
            for (ItemStack s : table.getRandomItems(params)) if (!s.isEmpty()) return s;
        }
        return ItemStack.EMPTY;
    }
}
