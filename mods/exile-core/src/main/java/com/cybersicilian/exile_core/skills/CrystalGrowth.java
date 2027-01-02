package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.spellcraft.School;
import com.cybersicilian.exile.rules.spellcraft.Vessel;
import com.cybersicilian.exile_core.chemistry.ShardBath;
import com.cybersicilian.exile_core.shop.ShopPrice;
import com.cybersicilian.exile_core.spellcraft.Spellcraft;
import com.cybersicilian.exile_core.spellcraft.deck.Tomes;
import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.level.BlockDropsEvent;

import static com.cybersicilian.exile_core.skills.ArcanaCraftPerks.*;
import static com.cybersicilian.exile_core.skills.PerkAction.*;

/** The bed saves the actual seed and paid cards, so growth survives chunk unload and a change of owner. */
final class CrystalGrowth {
    static final String SITE = "crystal_bed", CORE = "exile_crystal", ONE = "first", TWO = "second";
    private static final int STEP = 800, MANA = 10;
    private CrystalGrowth() {}

    static boolean chip(ItemStack s) {
        return s.is(Items.AMETHYST_SHARD) || s.is(Items.ECHO_SHARD) || name(s).equals("starglass")
                || name(s).equals("shardglass") || ShardBath.school(s).isPresent();
    }

    static School school(ItemStack s) {
        return ShardBath.school(s).orElseGet(() -> s.is(Items.ECHO_SHARD) ? School.ELDRITCH
                : name(s).equals("shardglass") ? School.ICE : s.is(Items.AMETHYST_SHARD) ? School.LIGHTNING : School.EVOCATION);
    }

    static Vessel.Crystal stats(CompoundTag core) {
        var schools = EnumSet.of(School.byId(core.getString("school")).orElse(School.EVOCATION));
        School.byId(core.getString(BICHROME_KEY)).ifPresent(schools::add);
        int slots = core.getBoolean(FUSION_2_KEY) ? 2 : 1;
        return new Vessel.Crystal(slots, core.getBoolean("fracture") ? 1 : slots, schools);
    }

    static boolean bed(BlockState s) {
        return s.is(Blocks.AMETHYST_BLOCK) || s.is(Blocks.BUDDING_AMETHYST) || s.is(Blocks.CALCITE);
    }

    static boolean plant(ServerPlayer p, BlockPos base, ItemStack seed) {
        int cost = ExileSkills.has(p, SEED_SHARD) ? MANA - 2 : MANA;
        if (!chip(seed) || tag(seed).contains(CORE) || ShopPrice.marked(seed) || Spellcraft.body().mana(p) < cost) return false;
        ServerLevel l = p.serverLevel();
        if (!start(p, base, seed)) return false;
        if (ExileSkills.has(p, TWINNED_GROWTH)) {
            for (var d : Direction.Plane.HORIZONTAL) {
                var next = base.relative(d);
                if (l.hasChunkAt(next) && start(p, next, seed)) break;
            }
        }
        Spellcraft.body().addMana(p, -cost);
        seed.consume(1, p);
        p.displayClientMessage(Component.literal("Add cards and a second colour while the bud is small or medium."), true);
        return true;
    }

    private static boolean start(ServerPlayer p, BlockPos base, ItemStack seed) {
        ServerLevel l = p.serverLevel();
        BlockPos pos = base.above();
        if (!bed(l.getBlockState(base)) || !allowed(p, base) || !l.isEmptyBlock(pos)
                || !FieldSites.mark(p, pos, SITE)) return false;
        var map = FieldMarks.get(l);
        if (!l.setBlockAndUpdate(pos, Blocks.SMALL_AMETHYST_BUD.defaultBlockState())) {
            map.sites.remove(pos.asLong());
            return false;
        }
        var site = map.sites.get(pos.asLong());
        // Never copy an inventory or unrelated custom data into a twin.
        ItemStack clean = new ItemStack(seed.getItem());
        ShardBath.carry(seed, clean);
        site.put("seed", clean.save(l.registryAccess()));
        site.putLong("start", l.getGameTime());
        var core = new CompoundTag();
        core.putString("school", school(seed).id());
        // Every new crystal holds two cards. The perks extend the working window through the large bud.
        core.putBoolean(FUSION_2_KEY, true);
        core.putBoolean("fracture", l.random.nextInt(5) == 0);
        site.put(CORE, core);
        return true;
    }

    static boolean tick(ServerLevel l, BlockPos b, CompoundTag site) {
        int grade = flawGrade(l.getBlockState(b));
        if (grade == 0 || !bed(l.getBlockState(b.below()))) return false;
        int next = (int)Math.min(3, Math.max(0, l.getGameTime() - site.getLong("start")) / STEP);
        if (next >= grade) {
            Block grown = switch (next) {
                case 1 -> Blocks.MEDIUM_AMETHYST_BUD;
                case 2 -> Blocks.LARGE_AMETHYST_BUD;
                default -> Blocks.AMETHYST_CLUSTER;
            };
            l.setBlockAndUpdate(b, grown.defaultBlockState());
        }
        return true;
    }

    enum Work { PASS, DONE, LATE }

    static Work work(ServerPlayer p, BlockPos pos, ItemStack held) {
        ServerLevel l = p.serverLevel();
        if (!FieldMarks.markedAt(l, pos, SITE) || !allowed(p, pos)) return Work.PASS;
        var map = FieldMarks.get(l);
        var site = map.sites.get(pos.asLong());
        var core = site.getCompound(CORE);
        var stats = stats(core);
        if (held.isEmpty() && ExileSkills.has(p, FLAW_READING)) {
            p.displayClientMessage(Component.literal("Slots " + stats.capacity() + "  ·  Draw " + stats.draw()
                    + (core.getBoolean("fracture") ? "  ·  Fractured" : "  ·  Flawless")), true);
            return Work.DONE;
        }
        int stage = flawGrade(l.getBlockState(pos));
        if (!site.hasUUID("owner") || !site.getUUID("owner").equals(com.cybersicilian.exile_core.character.Characters.id(p))
                || stage < 1 || stage >= 4 || ShopPrice.marked(held)) return Work.PASS;
        if (Tomes.takes(held) && !tag(held).contains(CORE)) {
            String pitch = GemcuttingPerks.resonantPitch(held);
            if (!pitch.isEmpty() && stats.schools().stream().noneMatch(s -> s.id().equals(pitch))) return Work.PASS;
            boolean second = core.contains(ONE);
            if (second) {
                if (core.contains(TWO)) return Work.PASS;
                if (stage == 3 && !ExileSkills.has(p, SECOND_FUSION)) return Work.LATE;
                // Beds planted before both slots were standard grow the same way.
                core.putBoolean(FUSION_2_KEY, true);
            }
            core.put(second ? TWO : ONE, held.copyWithCount(1).save(l.registryAccess()));
        } else if (chip(held) && !tag(held).contains(CORE)
                && stats.schools().size() == 1 && !stats.schools().contains(school(held))) {
            if (stage == 3 && !ExileSkills.has(p, BICHROME)) return Work.LATE;
            core.putString(BICHROME_KEY, school(held).id());
        } else return Work.PASS;
        held.consume(1, p);
        map.setDirty();
        return Work.DONE;
    }

    static void harvest(ServerLevel l, BlockDropsEvent e) {
        var map = FieldMarks.get(l);
        var site = map.sites.remove(e.getPos().asLong());
        map.setDirty();
        if (flawGrade(e.getState()) == 0) return;
        var seed = ItemStack.parseOptional(l.registryAccess(), site.getCompound("seed"));
        if (seed.isEmpty()) return;
        var core = site.getCompound(CORE);
        e.getDrops().clear();
        if (flawGrade(e.getState()) == 4) {
            CustomData.update(DataComponents.CUSTOM_DATA, seed, t -> t.put(CORE, core.copy()));
            seed.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
            drop(l, e, seed);
        } else {
            // An interrupted cycle cannot be used to duplicate a chip.
            for (String key : new String[]{ONE, TWO})
                if (core.contains(key)) drop(l, e, ItemStack.parseOptional(l.registryAccess(), core.getCompound(key)));
        }
    }

    private static void drop(ServerLevel l, BlockDropsEvent e, ItemStack stack) {
        var pos = e.getPos().getCenter();
        if (!stack.isEmpty()) e.getDrops().add(new ItemEntity(l, pos.x, pos.y, pos.z, stack));
    }
}
