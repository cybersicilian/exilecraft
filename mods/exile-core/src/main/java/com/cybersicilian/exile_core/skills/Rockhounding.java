package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.alchemy.SenseVerbs;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.rockhound.Specimens;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BrushableBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

final class Rockhounding {
    private static final TagKey<Item> HAMMERS = TagKey.create(Registries.ITEM, ResourceLocation.parse("exile_tinkers:forging/hammers"));
    private static final TagKey<Item> FORMING = TagKey.create(Registries.ITEM, ResourceLocation.parse("exile_core:forming_hammers"));
    private Rockhounding() {}

    static void init() {
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, Rockhounding::protect);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, Rockhounding::open);
    }

    private static boolean fossil(BlockState state) {
        if (state.getBlock() instanceof BrushableBlock) return true;
        var id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        return id.getNamespace().equals("species") && (id.getPath().startsWith("fossilized_")
                || id.getPath().equals("red_suspicious_sand"));
    }

    static void sense(ServerPlayer p, int range, int max) {
        boolean geodes = ExileSkills.has(p, SensePerks.GEODE_SENSE);
        boolean digs = ExileSkills.has(p, GemcuttingPerks.FOSSIL_HUNTER);
        if (!geodes && !digs) return;
        var level = p.serverLevel();
        var eye = p.getEyePosition();
        for (BlockPos pos : BlockSense.near(level, p.blockPosition(), range,
                state -> geodes && (SensePerks.budding(state)
                        || state.is(Specimens.SPECIMENS.get("geode_nodule").get())) || digs && fossil(state), max)) {
            var glow = fossil(level.getBlockState(pos)) ? ParticleTypes.WAX_ON : ParticleTypes.END_ROD;
            SenseVerbs.veinGlint(p, eye, pos, glow);
        }
    }

    /** A brush striking the substrate cannot destroy its rolled find. */
    private static void protect(BlockEvent.BreakEvent e) {
        if (fossil(e.getState()) && e.getPlayer() instanceof ServerPlayer p
                && p.getMainHandItem().is(Items.BRUSH) && NicheActs.real(p)
                && ExileSkills.has(p, GemcuttingPerks.FOSSIL_HUNTER)) e.setCanceled(true);
    }

    /** Change the completed break's loot, leaving crystal beds to their own harvest. */
    private static void open(BlockDropsEvent e) {
        if (!(e.getBreaker() instanceof ServerPlayer p) || !NicheActs.real(p)
                || !ExileSkills.has(p, GemcuttingPerks.CRACK_GEODE)
                || !(e.getTool().is(HAMMERS) || e.getTool().is(FORMING))) return;
        var state = e.getState();
        if (!(state.is(Blocks.AMETHYST_CLUSTER) || state.is(Blocks.LARGE_AMETHYST_BUD)
                || state.is(Blocks.BUDDING_AMETHYST) || state.is(Specimens.SPECIMENS.get("geode_nodule").get()))
                || FieldMarks.markedAt(p.serverLevel(),e.getPos(),CrystalGrowth.SITE)) return;
        var at = e.getPos().getCenter();
        var crystal = state.is(Blocks.LARGE_AMETHYST_BUD) ? Blocks.LARGE_AMETHYST_BUD : Blocks.AMETHYST_CLUSTER;
        e.getDrops().removeIf(drop -> drop.getItem().is(Items.AMETHYST_SHARD) || drop.getItem().is(state.getBlock().asItem()));
        e.getDrops().add(new ItemEntity(p.serverLevel(), at.x, at.y, at.z, new ItemStack(crystal)));
        ExileXp.awardFirst(p, Skill.GEMCUTTING, 5, "geode:" + BuiltInRegistries.BLOCK.getKey(state.getBlock()));
    }
}
