package com.cybersicilian.exile_frontier.registry;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.CastCopyProjectile;
import com.cybersicilian.exile_frontier.boss.CrackedTuningForkItem;
import com.cybersicilian.exile_frontier.boss.FoundryKeeperEntity;
import com.cybersicilian.exile_frontier.boss.KindledCrucibleItem;
import com.cybersicilian.exile_frontier.boss.FlueJetProjectile;
import com.cybersicilian.exile_frontier.boss.MoltenGlobProjectile;
import com.cybersicilian.exile_frontier.boss.SlagRegentEntity;
import com.cybersicilian.exile_frontier.boss.GaleOrreryEntity;
import com.cybersicilian.exile_frontier.boss.LooseStormEntity;
import com.cybersicilian.exile_frontier.boss.OrreryPlanetEntity;
import com.cybersicilian.exile_frontier.boss.StormLensItem;
import com.cybersicilian.exile_frontier.boss.kaplan.KaplanEntity;
import com.cybersicilian.exile_frontier.boss.kaplan.SpanKey;
import com.cybersicilian.exile_frontier.boss.matriarch.EggSac;
import com.cybersicilian.exile_frontier.boss.matriarch.MatriarchGlob;
import com.cybersicilian.exile_frontier.boss.matriarch.MatriarchShard;
import com.cybersicilian.exile_frontier.boss.matriarch.SplinterMatriarchEntity;
import com.cybersicilian.exile_frontier.boss.matriarch.SplinterlingEntity;
import com.cybersicilian.exile_frontier.boss.matriarch.StrandPegEntity;
import com.cybersicilian.exile_frontier.boss.TollingBellEntity;
import com.cybersicilian.exile_frontier.boss.TollingRingEntity;
import com.cybersicilian.exile_frontier.boss.omen.BossOmenBlock;
import com.cybersicilian.exile_frontier.boss.omen.BossOmenBlockEntity;
import com.cybersicilian.exile_frontier.boss.vohr.CharonsObolItem;
import com.cybersicilian.exile_frontier.boss.vohr.VohrYmTeratEntity;
import com.cybersicilian.exile_frontier.boss.mossback.CogvineBlock;
import com.cybersicilian.exile_frontier.boss.mossback.MossbackEngineEntity;
import com.cybersicilian.exile_frontier.boss.ooze.OozeRegentEntity;
import com.cybersicilian.exile_frontier.boss.thrummother.GuardDroneEntity;
import com.cybersicilian.exile_frontier.boss.thrummother.ThrummotherEntity;
import com.cybersicilian.exile_frontier.boss.selenarch.AirLureItem;
import com.cybersicilian.exile_frontier.boss.anu.AnuEntity;
import com.cybersicilian.exile_frontier.boss.dreadlich.ColdSkull;
import com.cybersicilian.exile_frontier.boss.dreadlich.DreadLichEntity;
import com.cybersicilian.exile_frontier.boss.selenarch.SelenarchEntity;
import com.cybersicilian.exile_frontier.boss.selenarch.SelenarchSlab;
import com.cybersicilian.exile_frontier.boss.anu.AnuEntity;
import com.cybersicilian.exile_frontier.boss.dreadlich.ColdSkull;
import com.cybersicilian.exile_frontier.boss.dreadlich.DreadLichEntity;
import com.cybersicilian.exile_frontier.foundry.CaretakerEntity;
import com.cybersicilian.exile_frontier.foundry.CryopodBlockEntity;
import com.cybersicilian.exile_frontier.foundry.DescentGateBlock;
import com.cybersicilian.exile_frontier.foundry.FoundryBarrierBlock;
import com.cybersicilian.exile_frontier.foundry.KeepersCrucibleBlock;
import com.cybersicilian.exile_frontier.foundry.KeepersCrucibleItem;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class FrontierRegistries {
    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(Registries.ENTITY_TYPE, ExileFrontier.MOD_ID);
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileFrontier.MOD_ID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileFrontier.MOD_ID);
    public static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ExileFrontier.MOD_ID);

    // Entities
    public static final DeferredHolder<EntityType<?>, EntityType<TollingRingEntity>> TOLLING_RING = ENTITIES.register("tolling_ring",
            () -> EntityType.Builder.<TollingRingEntity>of(TollingRingEntity::new, MobCategory.MONSTER)
                    .sized(1.4F, 2.8F).fireImmune().clientTrackingRange(16).build(ExileFrontier.MOD_ID + ":tolling_ring"));
    public static final DeferredHolder<EntityType<?>, EntityType<TollingBellEntity>> TOLLING_BELL = ENTITIES.register("tolling_bell",
            () -> EntityType.Builder.<TollingBellEntity>of(TollingBellEntity::new, MobCategory.MONSTER)
                    .sized(0.9F, 1.5F).fireImmune().clientTrackingRange(10).build(ExileFrontier.MOD_ID + ":tolling_bell"));

    public static final DeferredHolder<EntityType<?>, EntityType<FoundryKeeperEntity>> FOUNDRY_KEEPER = ENTITIES.register("foundry_keeper",
            () -> EntityType.Builder.<FoundryKeeperEntity>of(FoundryKeeperEntity::new, MobCategory.MONSTER)
                    .sized(2.0F, 4.0F).fireImmune().clientTrackingRange(12).build(ExileFrontier.MOD_ID + ":foundry_keeper"));
    public static final DeferredHolder<EntityType<?>, EntityType<CastCopyProjectile>> CAST_COPY = ENTITIES.register("cast_copy",
            () -> EntityType.Builder.<CastCopyProjectile>of(CastCopyProjectile::new, MobCategory.MISC)
                    .sized(0.4F, 0.4F).clientTrackingRange(8).updateInterval(10).build(ExileFrontier.MOD_ID + ":cast_copy"));

    // The Slag Regent (rung 5, Nether side) and the molten globs it lobs.
    public static final DeferredHolder<EntityType<?>, EntityType<SlagRegentEntity>> SLAG_REGENT = ENTITIES.register("slag_regent",
            () -> EntityType.Builder.<SlagRegentEntity>of(SlagRegentEntity::new, MobCategory.MONSTER)
                    .sized(1.3F, 3.6F).fireImmune().clientTrackingRange(12).build(ExileFrontier.MOD_ID + ":slag_regent"));
    public static final DeferredHolder<EntityType<?>, EntityType<MoltenGlobProjectile>> MOLTEN_GLOB = ENTITIES.register("molten_glob",
            () -> EntityType.Builder.<MoltenGlobProjectile>of(MoltenGlobProjectile::new, MobCategory.MISC)
                    .sized(0.5F, 0.5F).fireImmune().clientTrackingRange(8).updateInterval(10).build(ExileFrontier.MOD_ID + ":molten_glob"));
    // The jets of fire the Regent's organ of flue stacks lobs (RegentOrgan): each flies its arc on both sides, on the world clock.
    public static final DeferredHolder<EntityType<?>, EntityType<FlueJetProjectile>> FLUE_JET = ENTITIES.register("flue_jet",
            () -> EntityType.Builder.<FlueJetProjectile>of(FlueJetProjectile::new, MobCategory.MISC)
                    .sized(0.6F, 0.6F).fireImmune().clientTrackingRange(8).updateInterval(5).build(ExileFrontier.MOD_ID + ":flue_jet"));
    // The Gale Orrery (#181), rung 5 sky boss, and the planets it sets spinning in its second phase.
    public static final DeferredHolder<EntityType<?>, EntityType<GaleOrreryEntity>> GALE_ORRERY = ENTITIES.register("gale_orrery",
            () -> EntityType.Builder.<GaleOrreryEntity>of(GaleOrreryEntity::new, MobCategory.MONSTER)
                    .sized(3.5F, 3.0F).fireImmune().clientTrackingRange(16).build(ExileFrontier.MOD_ID + ":gale_orrery"));
    public static final DeferredHolder<EntityType<?>, EntityType<OrreryPlanetEntity>> ORRERY_PLANET = ENTITIES.register("orrery_planet",
            () -> EntityType.Builder.<OrreryPlanetEntity>of(OrreryPlanetEntity::new, MobCategory.MONSTER)
                    .sized(0.9F, 0.9F).fireImmune().clientTrackingRange(10).build(ExileFrontier.MOD_ID + ":orrery_planet"));
    /** The Gale Orrery's storm, loose once its glass is broken: a drifting thundercloud, never saved (the Orrery lets it out again). */
    public static final DeferredHolder<EntityType<?>, EntityType<LooseStormEntity>> LOOSE_STORM = ENTITIES.register("loose_storm",
            () -> EntityType.Builder.<LooseStormEntity>of(LooseStormEntity::new, MobCategory.MISC)
                    .sized(3.5F, 1.75F).fireImmune().noSave().clientTrackingRange(10).updateInterval(2)
                    .build(ExileFrontier.MOD_ID + ":loose_storm"));
    // Vohr Ym Terat, Harlequin of Charon (Act 9 side, docs/bosses/24-vohr-ym-terat.md): six blocks tall and slim.
    public static final DeferredHolder<EntityType<?>, EntityType<VohrYmTeratEntity>> VOHR_YM_TERAT = ENTITIES.register("vohr_ym_terat",
            () -> EntityType.Builder.<VohrYmTeratEntity>of(VohrYmTeratEntity::new, MobCategory.MONSTER)
                    .sized(1.6F, 6.0F).fireImmune().clientTrackingRange(16).build(ExileFrontier.MOD_ID + ":vohr_ym_terat"));
    // Her gold spike in Pierce (#2065), carried down the lane and back by VohrAttacks; never saved.
    public static final DeferredHolder<EntityType<?>, EntityType<com.cybersicilian.exile_frontier.boss.vohr.VohrSpike>> VOHR_SPIKE =
            ENTITIES.register("vohr_spike", () -> EntityType.Builder.<com.cybersicilian.exile_frontier.boss.vohr.VohrSpike>of(
                    com.cybersicilian.exile_frontier.boss.vohr.VohrSpike::new, MobCategory.MISC)
                    .sized(0.5F, 0.5F).fireImmune().noSave().clientTrackingRange(10).updateInterval(1)
                    .build(ExileFrontier.MOD_ID + ":vohr_spike"));
    // The Selenarch, Weightless Juggernaut (Act 9's Moon boss, docs/bosses/26-selenarch.md): a ram nine blocks at the
    // shoulder, its plates and horns carried as parts, and the regolith slab it flings off its horns.
    public static final DeferredHolder<EntityType<?>, EntityType<SelenarchEntity>> SELENARCH = ENTITIES.register("selenarch",
            () -> EntityType.Builder.<SelenarchEntity>of(SelenarchEntity::new, MobCategory.MONSTER)
                    .sized(4.5F, 9.0F).fireImmune().clientTrackingRange(16).build(ExileFrontier.MOD_ID + ":selenarch"));
    public static final DeferredHolder<EntityType<?>, EntityType<SelenarchSlab>> SELENARCH_SLAB = ENTITIES.register("selenarch_slab",
            () -> EntityType.Builder.<SelenarchSlab>of(SelenarchSlab::new, MobCategory.MISC)
                    .sized(1.2F, 0.6F).fireImmune().clientTrackingRange(10).updateInterval(5).build(ExileFrontier.MOD_ID + ":selenarch_slab"));
    // The Prism Choir, Blinding Hymn (the Prism's Reach boss, docs/bosses/19-prism-choir.md): eight crystal bells on a
    // hoop round a hanging prism heart; its box is the heart's, the bells are parts.
    public static final DeferredHolder<EntityType<?>, EntityType<com.cybersicilian.exile_frontier.boss.prism.PrismChoirEntity>> PRISM_CHOIR =
            ENTITIES.register("prism_choir", () -> EntityType.Builder.<com.cybersicilian.exile_frontier.boss.prism.PrismChoirEntity>of(
                    com.cybersicilian.exile_frontier.boss.prism.PrismChoirEntity::new, MobCategory.MONSTER)
                    .sized(1.5F, 2.25F).fireImmune().clientTrackingRange(16).build(ExileFrontier.MOD_ID + ":prism_choir"));
    /** The Prism Choir's echo bells (#3199): small bronze-glass bells that fog a mirror and toll at the ground. */
    public static final DeferredHolder<EntityType<?>, EntityType<com.cybersicilian.exile_frontier.boss.prism.EchoBellEntity>> ECHO_BELL =
            ENTITIES.register("echo_bell", () -> EntityType.Builder.<com.cybersicilian.exile_frontier.boss.prism.EchoBellEntity>of(
                    com.cybersicilian.exile_frontier.boss.prism.EchoBellEntity::new, MobCategory.MONSTER)
                    .sized(0.75F, 0.75F).fireImmune().clientTrackingRange(10).build(ExileFrontier.MOD_ID + ":echo_bell"));
    // The Hollow Star, Starving Sun (the Dark Realm's boss, docs/bosses/20-hollow-star.md): a 24-block Nullium cube with
    // a face for each force; its plates, emblems and heart are parts.
    public static final DeferredHolder<EntityType<?>, EntityType<com.cybersicilian.exile_frontier.boss.hollowstar.HollowStarEntity>> HOLLOW_STAR =
            ENTITIES.register("hollow_star", () -> EntityType.Builder.<com.cybersicilian.exile_frontier.boss.hollowstar.HollowStarEntity>of(
                    com.cybersicilian.exile_frontier.boss.hollowstar.HollowStarEntity::new, MobCategory.MONSTER)
                    .sized(24.0F, 24.0F).fireImmune().clientTrackingRange(24).build(ExileFrontier.MOD_ID + ":hollow_star"));
    /** A star knocked loose from the Hollow Star's hoard: carried, thrown, delivered or taken back; never saved (#3102). */
    public static final DeferredHolder<EntityType<?>, EntityType<com.cybersicilian.exile_frontier.boss.hollowstar.HoardStarEntity>> HOARD_STAR =
            ENTITIES.register("hoard_star", () -> EntityType.Builder.<com.cybersicilian.exile_frontier.boss.hollowstar.HoardStarEntity>of(
                    com.cybersicilian.exile_frontier.boss.hollowstar.HoardStarEntity::new, MobCategory.MISC)
                    .sized(0.8F, 0.8F).fireImmune().noSave().clientTrackingRange(12).updateInterval(1)
                    .build(ExileFrontier.MOD_ID + ":hoard_star"));
    /** A pattern the Archon's Count took: a frost outline, broken by a hit (#3112). */
    public static final DeferredHolder<EntityType<?>, EntityType<com.cybersicilian.exile_frontier.boss.archon.ArchonPattern>> ARCHON_PATTERN =
            ENTITIES.register("archon_pattern", () -> EntityType.Builder.<com.cybersicilian.exile_frontier.boss.archon.ArchonPattern>of(
                    com.cybersicilian.exile_frontier.boss.archon.ArchonPattern::new, MobCategory.MISC)
                    .sized(0.6F, 1.8F).fireImmune().noSave().clientTrackingRange(12).updateInterval(2)
                    .build(ExileFrontier.MOD_ID + ":archon_pattern"));
    /** One of the Broken Chord's four notes (#3111). */
    public static final DeferredHolder<EntityType<?>, EntityType<com.cybersicilian.exile_frontier.boss.echoes.ChordNoteEntity>> CHORD_NOTE =
            ENTITIES.register("chord_note", () -> EntityType.Builder.<com.cybersicilian.exile_frontier.boss.echoes.ChordNoteEntity>of(
                    com.cybersicilian.exile_frontier.boss.echoes.ChordNoteEntity::new, MobCategory.MISC)
                    .sized(0.75F, 3.1F).fireImmune().noSave().clientTrackingRange(12).updateInterval(1)
                    .build(ExileFrontier.MOD_ID + ":chord_note"));
    /** One of the First Voice's answers (#3111). */
    public static final DeferredHolder<EntityType<?>, EntityType<com.cybersicilian.exile_frontier.boss.echoes.VoiceAnswerEntity>> VOICE_ANSWER =
            ENTITIES.register("voice_answer", () -> EntityType.Builder.<com.cybersicilian.exile_frontier.boss.echoes.VoiceAnswerEntity>of(
                    com.cybersicilian.exile_frontier.boss.echoes.VoiceAnswerEntity::new, MobCategory.MISC)
                    .sized(1.5F, 5.5F).fireImmune().noSave().clientTrackingRange(12).updateInterval(1)
                    .build(ExileFrontier.MOD_ID + ":voice_answer"));
    /** The Remembered Fall's ghost, three seconds ahead of it (#3111). */
    public static final DeferredHolder<EntityType<?>, EntityType<com.cybersicilian.exile_frontier.boss.echoes.FallGhostEntity>> FALL_GHOST =
            ENTITIES.register("fall_ghost", () -> EntityType.Builder.<com.cybersicilian.exile_frontier.boss.echoes.FallGhostEntity>of(
                    com.cybersicilian.exile_frontier.boss.echoes.FallGhostEntity::new, MobCategory.MISC)
                    .sized(2.25F, 5.0F).fireImmune().noSave().clientTrackingRange(16).updateInterval(1)
                    .build(ExileFrontier.MOD_ID + ":fall_ghost"));
    // The Echoes (Afterlight, docs/bosses/21-echoes.md): the Remembered Fall, the Broken Chord and the First Voice, one
    // class (boss/echoes/EchoEntity) by its EchoesRig.Echo.
    public static final DeferredHolder<EntityType<?>, EntityType<com.cybersicilian.exile_frontier.boss.echoes.EchoEntity>> REMEMBERED_FALL =
            echo(com.cybersicilian.exile_frontier.boss.echoes.EchoesRig.Echo.FALL);
    public static final DeferredHolder<EntityType<?>, EntityType<com.cybersicilian.exile_frontier.boss.echoes.EchoEntity>> BROKEN_CHORD =
            echo(com.cybersicilian.exile_frontier.boss.echoes.EchoesRig.Echo.CHORD);
    public static final DeferredHolder<EntityType<?>, EntityType<com.cybersicilian.exile_frontier.boss.echoes.EchoEntity>> FIRST_VOICE =
            echo(com.cybersicilian.exile_frontier.boss.echoes.EchoesRig.Echo.VOICE);
    // The Archon, Eternal (Afterlight's last, docs/bosses/22-archon.md): 2.75 blocks of coat and breather under the
    // pod's shell and the Count's lamps; the shell, its wings and the breather are parts.
    public static final DeferredHolder<EntityType<?>, EntityType<com.cybersicilian.exile_frontier.boss.archon.ArchonEntity>> ARCHON =
            ENTITIES.register("archon", () -> EntityType.Builder.<com.cybersicilian.exile_frontier.boss.archon.ArchonEntity>of(
                    com.cybersicilian.exile_frontier.boss.archon.ArchonEntity::new, MobCategory.MONSTER)
                    .sized(1.2F, 2.75F).fireImmune().clientTrackingRange(16).build(ExileFrontier.MOD_ID + ":archon"));

    private static DeferredHolder<EntityType<?>, EntityType<com.cybersicilian.exile_frontier.boss.echoes.EchoEntity>> echo(
            com.cybersicilian.exile_frontier.boss.echoes.EchoesRig.Echo echo) {
        return ENTITIES.register(echo.model, () -> EntityType.Builder.of(
                        com.cybersicilian.exile_frontier.boss.echoes.EchoEntity.factory(echo), MobCategory.MONSTER)
                .sized(echo.width, echo.height).fireImmune().clientTrackingRange(16).build(ExileFrontier.MOD_ID + ":" + echo.model));
    }
    // The Gleam Consort, Jilted Bride (Act 9, docs/bosses/12-gleam-consort.md, #3025): an enamel-veiled gel
    // cube 4.5 blocks across, its plates, doors and crown carried as parts, and the crystal shards it fans.
    public static final DeferredHolder<EntityType<?>, EntityType<com.cybersicilian.exile_frontier.boss.consort.GleamConsortEntity>> GLEAM_CONSORT =
            ENTITIES.register("gleam_consort", () -> EntityType.Builder.<com.cybersicilian.exile_frontier.boss.consort.GleamConsortEntity>of(
                    com.cybersicilian.exile_frontier.boss.consort.GleamConsortEntity::new, MobCategory.MONSTER)
                    .sized(4.0F, 5.5F).fireImmune().clientTrackingRange(16).build(ExileFrontier.MOD_ID + ":gleam_consort"));
    public static final DeferredHolder<EntityType<?>, EntityType<com.cybersicilian.exile_frontier.boss.consort.GleamShard>> GLEAM_SHARD =
            ENTITIES.register("gleam_shard", () -> EntityType.Builder.<com.cybersicilian.exile_frontier.boss.consort.GleamShard>of(
                    com.cybersicilian.exile_frontier.boss.consort.GleamShard::new, MobCategory.MISC)
                    .sized(0.3F, 0.3F).fireImmune().clientTrackingRange(10).updateInterval(2).build(ExileFrontier.MOD_ID + ":gleam_shard"));
    /** The Consort's gleamlets (#3147): small prism slimes hatched where its stars land. */
    public static final DeferredHolder<EntityType<?>, EntityType<com.cybersicilian.exile_frontier.boss.consort.GleamletEntity>> GLEAMLET =
            ENTITIES.register("gleamlet", () -> EntityType.Builder.<com.cybersicilian.exile_frontier.boss.consort.GleamletEntity>of(
                    com.cybersicilian.exile_frontier.boss.consort.GleamletEntity::new, MobCategory.MONSTER)
                    .sized(1.04F, 1.04F).fireImmune().clientTrackingRange(10).build(ExileFrontier.MOD_ID + ":gleamlet"));
    // The Escapement (Act 10's Reach, docs/bosses/16-escapement.md, #3103): a walking longcase clock ten blocks tall,
    // its hood, wheel and anchor arms carried as parts, and the wheel teeth it rolls out.
    public static final DeferredHolder<EntityType<?>, EntityType<com.cybersicilian.exile_frontier.boss.escapement.EscapementEntity>> ESCAPEMENT =
            ENTITIES.register("escapement", () -> EntityType.Builder.<com.cybersicilian.exile_frontier.boss.escapement.EscapementEntity>of(
                    com.cybersicilian.exile_frontier.boss.escapement.EscapementEntity::new, MobCategory.MONSTER)
                    .sized(2.5F, 9.8F).fireImmune().clientTrackingRange(16).build(ExileFrontier.MOD_ID + ":escapement"));
    public static final DeferredHolder<EntityType<?>, EntityType<com.cybersicilian.exile_frontier.boss.escapement.EscapementTooth>> ESCAPEMENT_TOOTH =
            ENTITIES.register("escapement_tooth", () -> EntityType.Builder.<com.cybersicilian.exile_frontier.boss.escapement.EscapementTooth>of(
                    com.cybersicilian.exile_frontier.boss.escapement.EscapementTooth::new, MobCategory.MISC)
                    .sized(0.5F, 0.5F).fireImmune().clientTrackingRange(10).updateInterval(2).build(ExileFrontier.MOD_ID + ":escapement_tooth"));
    // The Crucible Wyrm, Incandescent Serpent (Act 10's Reach, docs/bosses/17-crucible-wyrm.md, #3104): a sea serpent of
    // eighteen glass beads behind a crucible head, its bead shells carried as parts, and the kiln glass it spits.
    public static final DeferredHolder<EntityType<?>, EntityType<com.cybersicilian.exile_frontier.boss.wyrm.CrucibleWyrmEntity>> CRUCIBLE_WYRM =
            ENTITIES.register("crucible_wyrm", () -> EntityType.Builder.<com.cybersicilian.exile_frontier.boss.wyrm.CrucibleWyrmEntity>of(
                    com.cybersicilian.exile_frontier.boss.wyrm.CrucibleWyrmEntity::new, MobCategory.MONSTER)
                    .sized(3.0F, 3.5F).fireImmune().clientTrackingRange(20).build(ExileFrontier.MOD_ID + ":crucible_wyrm"));
    public static final DeferredHolder<EntityType<?>, EntityType<com.cybersicilian.exile_frontier.boss.wyrm.KilnGlob>> KILN_GLOB =
            ENTITIES.register("kiln_glob", () -> EntityType.Builder.<com.cybersicilian.exile_frontier.boss.wyrm.KilnGlob>of(
                    com.cybersicilian.exile_frontier.boss.wyrm.KilnGlob::new, MobCategory.MISC)
                    .sized(0.4F, 0.4F).fireImmune().clientTrackingRange(10).updateInterval(2).build(ExileFrontier.MOD_ID + ":kiln_glob"));
    /** The Crucible Wyrm's blown bubble of molten glass (#3145). */
    public static final DeferredHolder<EntityType<?>, EntityType<com.cybersicilian.exile_frontier.boss.wyrm.WyrmBubble>> WYRM_BUBBLE =
            ENTITIES.register("wyrm_bubble", () -> EntityType.Builder.<com.cybersicilian.exile_frontier.boss.wyrm.WyrmBubble>of(
                    com.cybersicilian.exile_frontier.boss.wyrm.WyrmBubble::new, MobCategory.MISC)
                    .sized(3.0F, 3.0F).fireImmune().noSave().clientTrackingRange(10).updateInterval(2)
                    .build(ExileFrontier.MOD_ID + ":wyrm_bubble"));
    // The Arc Tyrant, Crowned Thunder (Act 10's Reach, docs/bosses/18-arc-tyrant.md, #3105): a copper tyrant on a tail of
    // lightning, perched on spire caps; its coil, claws and crown segments carried as parts.
    public static final DeferredHolder<EntityType<?>, EntityType<com.cybersicilian.exile_frontier.boss.tyrant.ArcTyrantEntity>> ARC_TYRANT =
            ENTITIES.register("arc_tyrant", () -> EntityType.Builder.<com.cybersicilian.exile_frontier.boss.tyrant.ArcTyrantEntity>of(
                    com.cybersicilian.exile_frontier.boss.tyrant.ArcTyrantEntity::new, MobCategory.MONSTER)
                    .sized(2.0F, 7.5F).fireImmune().clientTrackingRange(20).build(ExileFrontier.MOD_ID + ":arc_tyrant"));
    /** The Arc Tyrant's ball lightning, thrown off a missed earthing (#3146). */
    public static final DeferredHolder<EntityType<?>, EntityType<com.cybersicilian.exile_frontier.boss.tyrant.ArcMote>> ARC_MOTE =
            ENTITIES.register("arc_mote", () -> EntityType.Builder.<com.cybersicilian.exile_frontier.boss.tyrant.ArcMote>of(
                    com.cybersicilian.exile_frontier.boss.tyrant.ArcMote::new, MobCategory.MISC)
                    .sized(0.75F, 0.75F).fireImmune().noSave().clientTrackingRange(10).updateInterval(2)
                    .build(ExileFrontier.MOD_ID + ":arc_mote"));
    // The Mossback Engine, the First Heresy (Act 3, docs/bosses/05-mossback-engine.md): a brass-cased woodlouse 6.1
    // blocks long; its monster parts carry the long body's hits.
    public static final DeferredHolder<EntityType<?>, EntityType<MossbackEngineEntity>> MOSSBACK_ENGINE = ENTITIES.register("mossback_engine",
            () -> EntityType.Builder.<MossbackEngineEntity>of(MossbackEngineEntity::new, MobCategory.MONSTER)
                    .sized(3.5F, 2.25F).fireImmune().clientTrackingRange(12).build(ExileFrontier.MOD_ID + ":mossback_engine"));
    // The Ooze Regent, the Ravenous Slime (Act 1 side, docs/bosses/02-ooze-regent.md): a three-tiered drop of island
    // gel 3.9 blocks across; its monster parts carry the gel tiers, the crown and the nucleus.
    public static final DeferredHolder<EntityType<?>, EntityType<OozeRegentEntity>> OOZE_REGENT = ENTITIES.register("ooze_regent",
            () -> EntityType.Builder.<OozeRegentEntity>of(OozeRegentEntity::new, MobCategory.MONSTER)
                    .sized(3.9F, 3.0F).clientTrackingRange(10).build(ExileFrontier.MOD_ID + ":ooze_regent"));
    // Anu, Exhumed Pharaoh (Act 5 side, docs/bosses/27-anu.md): a mummified piglin king seven blocks tall who floats
    // under a gold scale beam, a pan on each end; his mask, tusks and arms carried as parts.
    public static final DeferredHolder<EntityType<?>, EntityType<AnuEntity>> ANU = ENTITIES.register("anu",
            () -> EntityType.Builder.<AnuEntity>of(AnuEntity::new, MobCategory.MONSTER)
                    .sized(2.0F, 7.0F).fireImmune().clientTrackingRange(16).build(ExileFrontier.MOD_ID + ":anu"));
    // The Dread Lich (Act 6 side, docs/bosses/28-dread-lich.md): a hunched five-block skeleton in grave linen with a
    // lantern staff, his ribs, staff, lantern and arms carried as parts, and the Cold Skull he looses from the lantern.
    public static final DeferredHolder<EntityType<?>, EntityType<DreadLichEntity>> DREAD_LICH = ENTITIES.register("dread_lich",
            () -> EntityType.Builder.<DreadLichEntity>of(DreadLichEntity::new, MobCategory.MONSTER)
                    .sized(1.4F, 5.0F).fireImmune().clientTrackingRange(16).build(ExileFrontier.MOD_ID + ":dread_lich"));
    public static final DeferredHolder<EntityType<?>, EntityType<ColdSkull>> COLD_SKULL = ENTITIES.register("cold_skull",
            () -> EntityType.Builder.<ColdSkull>of(ColdSkull::new, MobCategory.MISC)
                    .sized(0.5F, 0.5F).fireImmune().clientTrackingRange(10).updateInterval(2).build(ExileFrontier.MOD_ID + ":cold_skull"));
    // The Dread Queen (Act 6 side, docs/bosses/29-dread-queen.md): a pale seneschal-queen on a dread-stone throne, her
    // crown, throne and sword arm carried as parts; four riders who carry her standards round the track, and her Crown Bolt.
    public static final DeferredHolder<EntityType<?>, EntityType<com.cybersicilian.exile_frontier.boss.dreadqueen.DreadQueenEntity>> DREAD_QUEEN = ENTITIES.register("dread_queen",
            () -> EntityType.Builder.<com.cybersicilian.exile_frontier.boss.dreadqueen.DreadQueenEntity>of(com.cybersicilian.exile_frontier.boss.dreadqueen.DreadQueenEntity::new, MobCategory.MONSTER)
                    .sized(2.4F, 5.0F).fireImmune().clientTrackingRange(16).build(ExileFrontier.MOD_ID + ":dread_queen"));
    public static final DeferredHolder<EntityType<?>, EntityType<com.cybersicilian.exile_frontier.boss.dreadqueen.DreadRiderEntity>> DREAD_RIDER = ENTITIES.register("dread_rider",
            () -> EntityType.Builder.<com.cybersicilian.exile_frontier.boss.dreadqueen.DreadRiderEntity>of(com.cybersicilian.exile_frontier.boss.dreadqueen.DreadRiderEntity::new, MobCategory.MONSTER)
                    .sized(1.6F, 3.2F).fireImmune().clientTrackingRange(16).build(ExileFrontier.MOD_ID + ":dread_rider"));
    public static final DeferredHolder<EntityType<?>, EntityType<com.cybersicilian.exile_frontier.boss.dreadqueen.CrownBolt>> CROWN_BOLT = ENTITIES.register("crown_bolt",
            () -> EntityType.Builder.<com.cybersicilian.exile_frontier.boss.dreadqueen.CrownBolt>of(com.cybersicilian.exile_frontier.boss.dreadqueen.CrownBolt::new, MobCategory.MISC)
                    .sized(0.5F, 0.5F).fireImmune().clientTrackingRange(10).updateInterval(2).build(ExileFrontier.MOD_ID + ":crown_bolt"));
    // The Thrummother (Act 2 side, docs/bosses/04-thrummother.md): a hive queen 5.4 blocks long under a comb mantle;
    // her monster parts follow the abdomen chain. Her guard drones are piped out of the chamber's wall cells.
    public static final DeferredHolder<EntityType<?>, EntityType<ThrummotherEntity>> THRUMMOTHER = ENTITIES.register("thrummother",
            () -> EntityType.Builder.<ThrummotherEntity>of(ThrummotherEntity::new, MobCategory.MONSTER)
                    .sized(2.0F, 2.25F).clientTrackingRange(12).build(ExileFrontier.MOD_ID + ":thrummother"));
    public static final DeferredHolder<EntityType<?>, EntityType<GuardDroneEntity>> GUARD_DRONE = ENTITIES.register("guard_drone",
            () -> EntityType.Builder.<GuardDroneEntity>of(GuardDroneEntity::new, MobCategory.MONSTER)
                    .sized(0.8F, 0.7F).clientTrackingRange(8).build(ExileFrontier.MOD_ID + ":guard_drone"));
    // Kaplan, Lieutenant of Einhar (Act 10, the Core's keep, docs/bosses/23-kaplan.md): 38 blocks tall, and the keys
    // pinning the bays of the Span under him.
    public static final DeferredHolder<EntityType<?>, EntityType<KaplanEntity>> KAPLAN = ENTITIES.register("kaplan",
            () -> EntityType.Builder.<KaplanEntity>of(KaplanEntity::new, MobCategory.MONSTER)
                    .sized(KaplanEntity.WIDTH, KaplanEntity.HEIGHT).fireImmune().clientTrackingRange(16)
                    .build(ExileFrontier.MOD_ID + ":kaplan"));
    public static final DeferredHolder<EntityType<?>, EntityType<SpanKey>> SPAN_KEY = ENTITIES.register("span_key",
            () -> EntityType.Builder.<SpanKey>of(SpanKey::new, MobCategory.MISC)
                    .sized(SpanKey.SIZE, SpanKey.HEIGHT).noSummon().clientTrackingRange(12).updateInterval(20)
                    .build(ExileFrontier.MOD_ID + ":span_key"));
    // The Splinter Matriarch (rung 2, docs/bosses/03-splinter-matriarch.md), the pegs of her web and her spires' shards.
    public static final DeferredHolder<EntityType<?>, EntityType<SplinterMatriarchEntity>> SPLINTER_MATRIARCH = ENTITIES.register("splinter_matriarch",
            () -> EntityType.Builder.<SplinterMatriarchEntity>of(SplinterMatriarchEntity::new, MobCategory.MONSTER)
                    .sized(2.0F, 1.5F).clientTrackingRange(12).build(ExileFrontier.MOD_ID + ":splinter_matriarch"));
    public static final DeferredHolder<EntityType<?>, EntityType<StrandPegEntity>> STRAND_PEG = ENTITIES.register("strand_peg",
            () -> EntityType.Builder.<StrandPegEntity>of(StrandPegEntity::new, MobCategory.MISC)
                    .sized(StrandPegEntity.SIZE, StrandPegEntity.SIZE).fireImmune().noSummon().clientTrackingRange(12)
                    .updateInterval(20).build(ExileFrontier.MOD_ID + ":strand_peg"));
    public static final DeferredHolder<EntityType<?>, EntityType<MatriarchShard>> MATRIARCH_SHARD = ENTITIES.register("matriarch_shard",
            () -> EntityType.Builder.<MatriarchShard>of(MatriarchShard::new, MobCategory.MISC)
                    .sized(0.3F, 0.3F).fireImmune().clientTrackingRange(8).updateInterval(5).build(ExileFrontier.MOD_ID + ":matriarch_shard"));
    // Her venom and web globs, her egg sacs and the splinterlings that hatch from them.
    public static final DeferredHolder<EntityType<?>, EntityType<MatriarchGlob>> MATRIARCH_GLOB = ENTITIES.register("matriarch_glob",
            () -> EntityType.Builder.<MatriarchGlob>of(MatriarchGlob::new, MobCategory.MISC)
                    .sized(0.4F, 0.4F).clientTrackingRange(8).updateInterval(5).build(ExileFrontier.MOD_ID + ":matriarch_glob"));
    public static final DeferredHolder<EntityType<?>, EntityType<EggSac>> EGG_SAC = ENTITIES.register("egg_sac",
            () -> EntityType.Builder.<EggSac>of(EggSac::new, MobCategory.MISC)
                    .sized(0.5F, 0.65F).noSummon().clientTrackingRange(10).build(ExileFrontier.MOD_ID + ":egg_sac"));
    public static final DeferredHolder<EntityType<?>, EntityType<SplinterlingEntity>> SPLINTERLING = ENTITIES.register("splinterling",
            () -> EntityType.Builder.<SplinterlingEntity>of(SplinterlingEntity::new, MobCategory.MONSTER)
                    .sized(0.7F, 0.45F).clientTrackingRange(8).build(ExileFrontier.MOD_ID + ":splinterling"));
    // Her splinters (#2047): the pieces she shatters into at half health and in her converge; never saved.
    public static final DeferredHolder<EntityType<?>, EntityType<com.cybersicilian.exile_frontier.boss.matriarch.SplinterEntity>> SPLINTER =
            ENTITIES.register("splinter", () -> EntityType.Builder.<com.cybersicilian.exile_frontier.boss.matriarch.SplinterEntity>of(
                            com.cybersicilian.exile_frontier.boss.matriarch.SplinterEntity::new, MobCategory.MISC)
                    .sized(0.45F, 0.6F).noSave().noSummon().fireImmune().clientTrackingRange(10).updateInterval(1)
                    .build(ExileFrontier.MOD_ID + ":splinter"));
    /** A parted mob's part hitbox (boss/parts, #890): Monster Expansion's part entity, sized per part, sent every tick, never saved. */
    public static final DeferredHolder<EntityType<?>, EntityType<com.cybersicilian.exile_frontier.boss.parts.BossPartEntity<?>>> BOSS_PART =
            ENTITIES.register("boss_part", () -> EntityType.Builder.<com.cybersicilian.exile_frontier.boss.parts.BossPartEntity<?>>of(
                            com.cybersicilian.exile_frontier.boss.parts.BossPartEntity::new, MobCategory.MISC)
                    .sized(1.0F, 1.0F).noSave().noSummon().fireImmune().clientTrackingRange(12).updateInterval(1)
                    .build(ExileFrontier.MOD_ID + ":boss_part"));

    /** The Wake Hall's Caretaker: a resident of the hall, so MISC, and nothing spawns it but the hall. */
    public static final DeferredHolder<EntityType<?>, EntityType<CaretakerEntity>> CARETAKER = ENTITIES.register("caretaker",
            () -> EntityType.Builder.<CaretakerEntity>of(CaretakerEntity::new, MobCategory.MISC)
                    .sized(0.8F, 1.9F).eyeHeight(1.6F).fireImmune().clientTrackingRange(10)
                    .build(ExileFrontier.MOD_ID + ":caretaker"));

    // Blocks: the Descent (Foundry floor, down to the Undergarden) and the Ascent (the landing below, back up).
    private static BlockBehaviour.Properties gateProperties() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(-1.0F, 3600000.0F)
                .sound(SoundType.NETHERITE_BLOCK).lightLevel(s -> 7).noLootTable();
    }

    public static final DeferredBlock<Block> DESCENT_GATE = BLOCKS.registerBlock("descent_gate",
            p -> new DescentGateBlock(true, p), gateProperties());
    public static final DeferredBlock<Block> ASCENT_GATE = BLOCKS.registerBlock("ascent_gate",
            p -> new DescentGateBlock(false, p), gateProperties());

    /** Cogvine: the Mossback Engine's vines, sprout, grown (it roots) and burning (05-mossback-engine.md § The root rule). */
    public static final DeferredBlock<CogvineBlock> COGVINE = BLOCKS.registerBlock("cogvine", CogvineBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.PLANT).noCollission().instabreak().sound(SoundType.CAVE_VINES)
                    .noLootTable().pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY)
                    .lightLevel(s -> s.getValue(CogvineBlock.STAGE) == CogvineBlock.Stage.BURNING ? 10 : 0));

    /** A snapped strand of the Splinter Matriarch's, lying on the floor (03-splinter-matriarch.md § Snapping); crumbles when her fight is over. */
    public static final DeferredBlock<com.cybersicilian.exile_frontier.boss.matriarch.ShardRidgeBlock> SHARD_RIDGE =
            BLOCKS.registerBlock("shard_ridge", com.cybersicilian.exile_frontier.boss.matriarch.ShardRidgeBlock::new,
                    BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).strength(0.3F, 3.0F)
                            .sound(SoundType.AMETHYST).noLootTable().noOcclusion().lightLevel(s -> 4)
                            .pushReaction(PushReaction.DESTROY).isValidSpawn((state, getter, pos, type) -> false));

    public static final DeferredBlock<Block> CAST_LOCK = BLOCKS.registerBlock("cast_lock",
            p -> new FoundryBarrierBlock(FoundryBarrierBlock.Mode.CAST_LOCK, p), gateProperties().noOcclusion());
    /** A hangar's Cast Lock (#3002): the same barrier, opened by a hangar key cast from chiavellite. Placed by structures. */
    public static final DeferredBlock<Block> HANGAR_LOCK = BLOCKS.registerBlock("hangar_lock",
            p -> new FoundryBarrierBlock(FoundryBarrierBlock.Mode.HANGAR_LOCK, p), gateProperties().noOcclusion());
    public static final DeferredBlock<Block> KEEPER_SEAL = BLOCKS.registerBlock("keeper_seal",
            p -> new FoundryBarrierBlock(FoundryBarrierBlock.Mode.KEEPER_SEAL, p), gateProperties().noOcclusion());

    // Foundry stone: the Sunken Foundry's walls. Blast-proof, never a vanilla spawn floor, and next to unbreakable
    // without a tool from #exile_frontier:foundry_breakers (see FoundryStone). Textures: tools/textures/designs_foundry.py.
    private static BlockBehaviour.Properties foundryStone(MapColor color, SoundType sound) {
        return BlockBehaviour.Properties.of().mapColor(color).strength(50.0F, 1200.0F).sound(sound)
                .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)
                .isValidSpawn((state, getter, pos, type) -> false);
    }

    private static DeferredBlock<Block> foundryStone(String name, MapColor color, SoundType sound) {
        DeferredBlock<Block> block = BLOCKS.registerSimpleBlock(name, foundryStone(color, sound));
        FOUNDRY_STONE.add(block);
        return block;
    }

    public static final List<DeferredBlock<Block>> FOUNDRY_STONE = new java.util.ArrayList<>();
    public static final DeferredBlock<Block> FOUNDRY_BRICKS =
            foundryStone("foundry_bricks", MapColor.DEEPSLATE, SoundType.DEEPSLATE_BRICKS);
    public static final DeferredBlock<Block> CRACKED_FOUNDRY_BRICKS =
            foundryStone("cracked_foundry_bricks", MapColor.DEEPSLATE, SoundType.DEEPSLATE_BRICKS);
    public static final DeferredBlock<Block> FOUNDRY_TILES =
            foundryStone("foundry_tiles", MapColor.DEEPSLATE, SoundType.DEEPSLATE_TILES);
    public static final DeferredBlock<Block> CRACKED_FOUNDRY_TILES =
            foundryStone("cracked_foundry_tiles", MapColor.DEEPSLATE, SoundType.DEEPSLATE_TILES);
    public static final DeferredBlock<Block> POLISHED_FOUNDRY_STONE =
            foundryStone("polished_foundry_stone", MapColor.DEEPSLATE, SoundType.POLISHED_DEEPSLATE);
    public static final DeferredBlock<Block> CHISELED_FOUNDRY_STONE =
            foundryStone("chiseled_foundry_stone", MapColor.DEEPSLATE, SoundType.DEEPSLATE_BRICKS);
    public static final DeferredBlock<Block> FORGE_BRICKS =
            foundryStone("forge_bricks", MapColor.COLOR_BLACK, SoundType.POLISHED_DEEPSLATE);
    public static final DeferredBlock<Block> CRACKED_FORGE_BRICKS =
            foundryStone("cracked_forge_bricks", MapColor.COLOR_BLACK, SoundType.POLISHED_DEEPSLATE);
    public static final DeferredBlock<Block> FORGE_STONE =
            foundryStone("forge_stone", MapColor.COLOR_BLACK, SoundType.POLISHED_DEEPSLATE);
    public static final DeferredBlock<Block> CHISELED_FORGE_STONE =
            foundryStone("chiseled_forge_stone", MapColor.COLOR_BLACK, SoundType.POLISHED_DEEPSLATE);

    // Logical completion (#297): both Foundry stones carry the whole stone family. The ids must match
    // tools/textures/families.json, which generates their textures, models, loot, tags, recipes and names.
    public static final DeferredBlock<Block> RAW_FOUNDRY_STONE =
            foundryStone("foundry_stone", MapColor.DEEPSLATE, SoundType.DEEPSLATE);
    public static final DeferredBlock<Block> COBBLED_FOUNDRY_STONE =
            foundryStone("cobbled_foundry_stone", MapColor.DEEPSLATE, SoundType.DEEPSLATE);
    public static final DeferredBlock<Block> MOSSY_FOUNDRY_BRICKS =
            foundryStone("mossy_foundry_bricks", MapColor.DEEPSLATE, SoundType.DEEPSLATE_BRICKS);
    public static final DeferredBlock<Block> CUT_FOUNDRY_STONE =
            foundryStone("cut_foundry_stone", MapColor.DEEPSLATE, SoundType.POLISHED_DEEPSLATE);
    public static final DeferredBlock<Block> FOUNDRY_SHINGLES =
            foundryStone("foundry_shingles", MapColor.DEEPSLATE, SoundType.DEEPSLATE_TILES);
    public static final DeferredBlock<Block> FOUNDRY_PILLAR =
            foundryPillar("foundry_pillar", MapColor.DEEPSLATE, SoundType.POLISHED_DEEPSLATE);
    public static final DeferredBlock<Block> COBBLED_FORGE_STONE =
            foundryStone("cobbled_forge_stone", MapColor.COLOR_BLACK, SoundType.DEEPSLATE);
    public static final DeferredBlock<Block> POLISHED_FORGE_STONE =
            foundryStone("polished_forge_stone", MapColor.COLOR_BLACK, SoundType.POLISHED_DEEPSLATE);
    public static final DeferredBlock<Block> FORGE_TILES =
            foundryStone("forge_tiles", MapColor.COLOR_BLACK, SoundType.DEEPSLATE_TILES);
    public static final DeferredBlock<Block> CRACKED_FORGE_TILES =
            foundryStone("cracked_forge_tiles", MapColor.COLOR_BLACK, SoundType.DEEPSLATE_TILES);
    public static final DeferredBlock<Block> MOSSY_FORGE_BRICKS =
            foundryStone("mossy_forge_bricks", MapColor.COLOR_BLACK, SoundType.POLISHED_DEEPSLATE);
    public static final DeferredBlock<Block> CUT_FORGE_STONE =
            foundryStone("cut_forge_stone", MapColor.COLOR_BLACK, SoundType.POLISHED_DEEPSLATE);
    public static final DeferredBlock<Block> FORGE_SHINGLES =
            foundryStone("forge_shingles", MapColor.COLOR_BLACK, SoundType.DEEPSLATE_TILES);
    public static final DeferredBlock<Block> FORGE_PILLAR =
            foundryPillar("forge_pillar", MapColor.COLOR_BLACK, SoundType.POLISHED_DEEPSLATE);

    static {
        foundryShapes("cobbled_foundry_stone", COBBLED_FOUNDRY_STONE, MapColor.DEEPSLATE, SoundType.DEEPSLATE);
        foundryShapes("polished_foundry_stone", POLISHED_FOUNDRY_STONE, MapColor.DEEPSLATE, SoundType.POLISHED_DEEPSLATE);
        foundryShapes("foundry_brick", FOUNDRY_BRICKS, MapColor.DEEPSLATE, SoundType.DEEPSLATE_BRICKS);
        foundryShapes("foundry_tile", FOUNDRY_TILES, MapColor.DEEPSLATE, SoundType.DEEPSLATE_TILES);
        foundryShapes("cobbled_forge_stone", COBBLED_FORGE_STONE, MapColor.COLOR_BLACK, SoundType.DEEPSLATE);
        foundryShapes("polished_forge_stone", POLISHED_FORGE_STONE, MapColor.COLOR_BLACK, SoundType.POLISHED_DEEPSLATE);
        foundryShapes("forge_brick", FORGE_BRICKS, MapColor.COLOR_BLACK, SoundType.POLISHED_DEEPSLATE);
        foundryShapes("forge_tile", FORGE_TILES, MapColor.COLOR_BLACK, SoundType.DEEPSLATE_TILES);
    }

    private static DeferredBlock<Block> foundryPillar(String name, MapColor color, SoundType sound) {
        DeferredBlock<Block> block = BLOCKS.registerBlock(name,
                net.minecraft.world.level.block.RotatedPillarBlock::new, foundryStone(color, sound));
        FOUNDRY_STONE.add(block);
        return block;
    }

    /** Stairs, slab and wall of a Foundry stone, as unyielding as the block they are cut from. */
    private static void foundryShapes(String prefix, DeferredBlock<Block> base, MapColor color, SoundType sound) {
        FOUNDRY_STONE.add(BLOCKS.registerBlock(prefix + "_stairs",
                p -> new net.minecraft.world.level.block.StairBlock(base.get().defaultBlockState(), p),
                foundryStone(color, sound)));
        FOUNDRY_STONE.add(BLOCKS.registerBlock(prefix + "_slab",
                net.minecraft.world.level.block.SlabBlock::new, foundryStone(color, sound)));
        FOUNDRY_STONE.add(BLOCKS.registerBlock(prefix + "_wall",
                net.minecraft.world.level.block.WallBlock::new, foundryStone(color, sound).forceSolidOn()));
    }

    /** A cryopod in the Wake Hall: where players first wake, and where they wake again after each death. */
    public static final DeferredBlock<Block> CRYOPOD = BLOCKS.registerBlock("cryopod",
            com.cybersicilian.exile_frontier.foundry.CryopodBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(-1.0F, 3600000.0F)
                    .sound(SoundType.COPPER).noOcclusion().lightLevel(s -> 9).noLootTable()
                    .isValidSpawn((state, getter, pos, type) -> false)
                    .isRedstoneConductor((state, getter, pos) -> false)
                    .isSuffocating((state, getter, pos) -> false)
                    .isViewBlocking((state, getter, pos) -> false));

    /** The Wake Hall's Resonance panel, where the group sets the world's mode (#183). Part of the hall: unbreakable. */
    public static final DeferredBlock<Block> RESONANCE_PANEL = BLOCKS.registerBlock("resonance_panel",
            com.cybersicilian.exile_frontier.boss.ResonancePanelBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(-1.0F, 3600000.0F)
                    .sound(SoundType.COPPER).lightLevel(s -> 3 + 3 * s.getValue(
                            com.cybersicilian.exile_frontier.boss.ResonancePanelBlock.MODE).ordinal())
                    .noLootTable().isValidSpawn((state, getter, pos, type) -> false));

    /** A boss omen: a boss shown rising where it stands, an environmental cue (docs/bosses/README.md § Boss omens). */
    public static final DeferredBlock<BossOmenBlock> BOSS_OMEN = BLOCKS.registerBlock("boss_omen", BossOmenBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.NONE).strength(-1.0F, 3600000.0F).noCollission()
                    .noOcclusion().noTerrainParticles().noLootTable().isValidSpawn((state, getter, pos, type) -> false)
                    .isRedstoneConductor((state, getter, pos) -> false));
    public static final DeferredItem<net.minecraft.world.item.BlockItem> BOSS_OMEN_ITEM =
            ITEMS.registerSimpleBlockItem(BOSS_OMEN, new Item.Properties().rarity(Rarity.EPIC));

    /** A corpse that can be searched, its loot rolled for each player apart (Lootr-style). Scenery: unbreakable. */
    public static final DeferredBlock<com.cybersicilian.exile_frontier.corpse.LootedCorpseBlock> LOOTED_CORPSE =
            BLOCKS.registerBlock("looted_corpse", com.cybersicilian.exile_frontier.corpse.LootedCorpseBlock::new,
                    BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_WHITE).strength(-1.0F, 3600000.0F)
                            .sound(SoundType.BONE_BLOCK).noCollission().noOcclusion().noLootTable()
                            .isValidSpawn((state, getter, pos, type) -> false)
                            .isRedstoneConductor((state, getter, pos) -> false));

    /** Gepetto's keepsake from his child, found on his corpse by the Wake Library (#2272). */
    public static final DeferredItem<Item> RAG_DOLL = ITEMS.registerSimpleItem("rag_doll", new Item.Properties().stacksTo(1));
    /** The Zoologist's ware for a 30-species museum (#1178): a pinned beetle under gilt glass, hung in an item frame. */
    public static final DeferredItem<Item> GILDED_CRITTER_FRAME = ITEMS.registerSimpleItem("gilded_critter_frame",
            new Item.Properties().stacksTo(16));

    /** A fieldstone with words cut in its face (a cairn's epitaph). Scenery: unbreakable. */
    public static final DeferredBlock<com.cybersicilian.exile_frontier.carving.CarvedStoneBlock> CARVED_STONE =
            BLOCKS.registerBlock("carved_stone", com.cybersicilian.exile_frontier.carving.CarvedStoneBlock::new,
                    BlockBehaviour.Properties.of().mapColor(MapColor.STONE).strength(-1.0F, 3600000.0F)
                            .sound(SoundType.STONE).noLootTable().isValidSpawn((state, getter, pos, type) -> false));

    /** The Wake Hall's Specimen Glass: shows and opens your Bestiary. Part of the hall: unbreakable. */
    public static final DeferredBlock<Block> SPECIMEN_GLASS = BLOCKS.registerBlock("specimen_glass",
            com.cybersicilian.exile_frontier.wake.SpecimenGlassBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(-1.0F, 3600000.0F)
                    .sound(SoundType.COPPER).noOcclusion().lightLevel(s -> 5).noLootTable()
                    .isValidSpawn((state, getter, pos, type) -> false)
                    .isRedstoneConductor((state, getter, pos) -> false)
                    .isSuffocating((state, getter, pos) -> false)
                    .isViewBlocking((state, getter, pos) -> false));

    /** The Wake Hall's Reckoning Board: one Resonance tube per act, lit as its bosses fall. Unbreakable. */
    public static final DeferredBlock<Block> RECKONING_BOARD = BLOCKS.registerBlock("reckoning_board",
            com.cybersicilian.exile_frontier.wake.ReckoningBoardBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(-1.0F, 3600000.0F)
                    .sound(SoundType.COPPER).lightLevel(s -> 3).noLootTable()
                    .isValidSpawn((state, getter, pos, type) -> false));

    /**
     * Depleted Resonance crystal: the dead lining of the open geode by the Wake Road (WakeRuins), its glow spent.
     * Scenery: it mines to itself for building and does nothing else (DESIGN-CALLS, 2026-12-02).
     */
    public static final DeferredBlock<Block> DEPLETED_RESONANCE_CRYSTAL = BLOCKS.registerSimpleBlock(
            "depleted_resonance_crystal", BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GRAY).strength(1.5F)
                    .sound(SoundType.AMETHYST).requiresCorrectToolForDrops());
    public static final DeferredBlock<AmethystClusterBlock> DEPLETED_RESONANCE_CLUSTER = BLOCKS.registerBlock(
            "depleted_resonance_cluster", p -> new AmethystClusterBlock(7.0F, 3.0F, p),
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GRAY).forceSolidOn().noOcclusion().strength(1.5F)
                    .sound(SoundType.AMETHYST_CLUSTER).pushReaction(PushReaction.DESTROY));
    /**
     * Lit Resonance crystal: the same crystal with its Resonance still in it, the blue-white light of the Foundry's deep
     * vents and its Descent chamber (#2833; Resonance never shows as a vanilla light). Broken, its Resonance goes: it
     * drops as depleted crystal, Silk Touch or not, so it lights only where the order let the Resonance in. No item.
     */
    public static final DeferredBlock<Block> LIT_RESONANCE_CRYSTAL = BLOCKS.registerSimpleBlock(
            "lit_resonance_crystal", BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_BLUE).strength(1.5F)
                    .sound(SoundType.AMETHYST).lightLevel(s -> 15).requiresCorrectToolForDrops());

    /**
     * The Foundry's working pieces, modelled (FoundryWorks): a bell mould on the pouring floor, a casting ladle hung on a
     * chain that pours into a pit of molten metal, a bronze spout that pours when filled, and a bell jack that strikes
     * the hours. Scenery: each mines to itself for building (DESIGN-CALLS § The Foundry, vibrant at every level).
     */
    public static final DeferredBlock<Block> BELL_MOULD = BLOCKS.registerBlock("bell_mould",
            com.cybersicilian.exile_frontier.foundry.FoundryWorks.BellMould::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_ORANGE).strength(1.5F, 6.0F)
                    .sound(SoundType.DECORATED_POT).requiresCorrectToolForDrops().noOcclusion()
                    .lightLevel(s -> s.getValue(com.cybersicilian.exile_frontier.foundry.FoundryWorks.COLD) ? 0 : 6));
    public static final DeferredBlock<Block> CASTING_LADLE = BLOCKS.registerBlock("casting_ladle",
            com.cybersicilian.exile_frontier.foundry.FoundryWorks.CastingLadle::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(3.5F, 6.0F).sound(SoundType.LANTERN)
                    .requiresCorrectToolForDrops().noOcclusion()
                    .lightLevel(s -> s.getValue(com.cybersicilian.exile_frontier.foundry.FoundryWorks.COLD) ? 0 : 10)
                    .pushReaction(PushReaction.DESTROY));
    public static final DeferredBlock<Block> BELL_SPOUT = BLOCKS.registerBlock("bell_spout",
            com.cybersicilian.exile_frontier.foundry.FoundryWorks.BellSpout::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_ORANGE).strength(3.0F, 6.0F).sound(SoundType.COPPER)
                    .requiresCorrectToolForDrops().noOcclusion());
    public static final DeferredBlock<Block> BELL_JACK = BLOCKS.registerBlock("bell_jack",
            com.cybersicilian.exile_frontier.foundry.FoundryWorks.BellJack::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_ORANGE).strength(3.0F, 6.0F).sound(SoundType.COPPER)
                    .requiresCorrectToolForDrops().noOcclusion());

    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ExileFrontier.MOD_ID);
    /** The Foundry's automata: the casting ladle and the bell jack, whose parts run on the clock. */
    public static final Supplier<BlockEntityType<com.cybersicilian.exile_frontier.foundry.FoundryWorksEntity>> WORKS_ENTITY =
            BLOCK_ENTITIES.register("foundry_works", () -> BlockEntityType.Builder.of(
                    com.cybersicilian.exile_frontier.foundry.FoundryWorksEntity::new, CASTING_LADLE.get(), BELL_JACK.get()).build(null));
    public static final Supplier<BlockEntityType<com.cybersicilian.exile_frontier.corpse.LootedCorpseBlockEntity>> LOOTED_CORPSE_ENTITY =
            BLOCK_ENTITIES.register("looted_corpse", () -> BlockEntityType.Builder.of(
                    com.cybersicilian.exile_frontier.corpse.LootedCorpseBlockEntity::new, LOOTED_CORPSE.get()).build(null));
    public static final Supplier<BlockEntityType<com.cybersicilian.exile_frontier.carving.CarvedStoneBlockEntity>> CARVED_STONE_ENTITY =
            BLOCK_ENTITIES.register("carved_stone", () -> BlockEntityType.Builder.of(
                    com.cybersicilian.exile_frontier.carving.CarvedStoneBlockEntity::new, CARVED_STONE.get()).build(null));
    public static final Supplier<BlockEntityType<CryopodBlockEntity>> CRYOPOD_ENTITY =
            BLOCK_ENTITIES.register("cryopod",
                    () -> BlockEntityType.Builder.of(CryopodBlockEntity::new, CRYOPOD.get()).build(null));
    public static final Supplier<BlockEntityType<com.cybersicilian.exile_frontier.wake.SpecimenGlassBlockEntity>> SPECIMEN_GLASS_ENTITY =
            BLOCK_ENTITIES.register("specimen_glass", () -> BlockEntityType.Builder.of(
                    com.cybersicilian.exile_frontier.wake.SpecimenGlassBlockEntity::new, SPECIMEN_GLASS.get()).build(null));
    public static final Supplier<BlockEntityType<com.cybersicilian.exile_frontier.wake.ReckoningBoardBlockEntity>> RECKONING_BOARD_ENTITY =
            BLOCK_ENTITIES.register("reckoning_board", () -> BlockEntityType.Builder.of(
                    com.cybersicilian.exile_frontier.wake.ReckoningBoardBlockEntity::new, RECKONING_BOARD.get()).build(null));
    public static final Supplier<BlockEntityType<BossOmenBlockEntity>> BOSS_OMEN_ENTITY = BLOCK_ENTITIES.register(
            "boss_omen", () -> BlockEntityType.Builder.of(BossOmenBlockEntity::new, BOSS_OMEN.get()).build(null));

    // Sounds: the cryopod's wake cycle. The .ogg files are generated by tools/sounds/cryopod_sounds.py.
    public static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(Registries.SOUND_EVENT, ExileFrontier.MOD_ID);
    public static final Supplier<SoundEvent> CRYOPOD_HISS = sound("block.cryopod.hiss");
    public static final Supplier<SoundEvent> CRYOPOD_VENT = sound("block.cryopod.vent");
    public static final Supplier<SoundEvent> CRYOPOD_UNSEAL = sound("block.cryopod.unseal");

    /** The Caretaker's joints and its leaking valve: vanilla copper and the cryopod's hiss, under its own subtitles. */
    public static final Supplier<SoundEvent> CARETAKER_CREAK = sound("entity.caretaker.creak");
    public static final Supplier<SoundEvent> CARETAKER_STEAM = sound("entity.caretaker.steam");

    /** The Selenarch's sounds, as a suit carries them through the ground (docs/bosses/26-selenarch.md § Sound). */
    public static final Supplier<SoundEvent> SELENARCH_RISE = sound("entity.selenarch.rise");
    public static final Supplier<SoundEvent> SELENARCH_CHARGE = sound("entity.selenarch.charge");
    public static final Supplier<SoundEvent> SELENARCH_SKID = sound("entity.selenarch.skid");
    public static final Supplier<SoundEvent> SELENARCH_FALL = sound("entity.selenarch.fall");
    public static final Supplier<SoundEvent> SELENARCH_LAND = sound("entity.selenarch.land");
    public static final Supplier<SoundEvent> SELENARCH_RING = sound("entity.selenarch.ring");
    public static final Supplier<SoundEvent> SELENARCH_DEATH = sound("entity.selenarch.death");

    private static Supplier<SoundEvent> sound(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(ExileFrontier.id(name)));
    }

    // Items
    public static final List<DeferredItem<net.minecraft.world.item.BlockItem>> FOUNDRY_STONE_ITEMS =
            FOUNDRY_STONE.stream().map(ITEMS::registerSimpleBlockItem).toList();
    public static final List<DeferredItem<net.minecraft.world.item.BlockItem>> GEODE_ITEMS =
            List.of(ITEMS.registerSimpleBlockItem(DEPLETED_RESONANCE_CRYSTAL), ITEMS.registerSimpleBlockItem(DEPLETED_RESONANCE_CLUSTER));
    public static final List<DeferredItem<net.minecraft.world.item.BlockItem>> WORKS_ITEMS = List.of(
            ITEMS.registerSimpleBlockItem(BELL_MOULD), ITEMS.registerSimpleBlockItem(CASTING_LADLE),
            ITEMS.registerSimpleBlockItem(BELL_SPOUT), ITEMS.registerSimpleBlockItem(BELL_JACK));
    public static final DeferredItem<Item> CRACKED_TUNING_FORK = ITEMS.registerItem("cracked_tuning_fork",
            CrackedTuningForkItem::new, new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON));
    /** The Tolling Ring's boss core. It gates the Create brass tier and starts Starfall craters. */
    public static final DeferredItem<Item> TUNED_CORE = ITEMS.registerSimpleItem("tuned_core",
            new Item.Properties().rarity(Rarity.RARE).fireResistant());
    /** Raw Bellbronze. Exile Tinkers turns it into a Tinkers head material; until then it is a plain ingot. */
    public static final DeferredItem<Item> BELLBRONZE_INGOT = ITEMS.registerSimpleItem("bellbronze_ingot",
            new Item.Properties());
    public static final DeferredItem<Item> BELLBRONZE_NUGGET = ITEMS.registerSimpleItem("bellbronze_nugget",
            new Item.Properties());
    public static final DeferredBlock<Block> BELLBRONZE_BLOCK = BLOCKS.registerSimpleBlock("bellbronze_block",
            BlockBehaviour.Properties.of().mapColor(MapColor.GOLD).strength(4.0F, 6.0F)
                    .sound(SoundType.COPPER).requiresCorrectToolForDrops());
    public static final DeferredItem<BlockItem> BELLBRONZE_BLOCK_ITEM = ITEMS.registerSimpleBlockItem(BELLBRONZE_BLOCK);
    public static final DeferredItem<Item> BELL_SHARD = ITEMS.registerSimpleItem("bell_shard", new Item.Properties());

    /**
     * The Foundry Keeper's boss core, a block (#930): set into or against a Tinkers smeltery (or beside an alloyer), it
     * lets that smeltery alloy. No unlock: the smeltery needs the crucible itself.
     */
    public static final DeferredBlock<KeepersCrucibleBlock> KEEPERS_CRUCIBLE_BLOCK = BLOCKS.registerBlock("keepers_crucible",
            KeepersCrucibleBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_ORANGE).strength(5.0F, 1200.0F)
                    .sound(SoundType.NETHERITE_BLOCK).requiresCorrectToolForDrops().lightLevel(s -> 7).noOcclusion());
    public static final DeferredItem<KeepersCrucibleItem> KEEPERS_CRUCIBLE = ITEMS.registerItem("keepers_crucible",
            p -> new KeepersCrucibleItem(KEEPERS_CRUCIBLE_BLOCK.get(), p), new Item.Properties().rarity(Rarity.RARE).fireResistant());
    /**
     * What the Foundry Keeper leaves (Ian's Q7, 2026-12-16, #3567): its crucible with the fire gone out, every fighter's
     * own (boss shares). Set the Mossback Engine's Gearwork Heart in it at a bench and it is the Keeper's Crucible.
     */
    public static final DeferredItem<Item> COLD_CRUCIBLE = ITEMS.registerItem("cold_crucible", LoreItem::new,
            new Item.Properties().stacksTo(1).rarity(Rarity.RARE).fireResistant());
    /** The crucible harness (#3459): made against a Keeper's Crucible; buckled on, it opens a place in the accessory pool. */
    public static final DeferredItem<com.cybersicilian.exile_frontier.foundry.CrucibleHarnessItem> CRUCIBLE_HARNESS = ITEMS.registerItem("crucible_harness",
            com.cybersicilian.exile_frontier.foundry.CrucibleHarnessItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.RARE).fireResistant());
    /** Scorchsteel: the Keeper's metal. Exile Tinkers turns it into a fire-touched head material. */
    public static final DeferredItem<Item> SCORCHSTEEL_INGOT = ITEMS.registerSimpleItem("scorchsteel_ingot",
            new Item.Properties().fireResistant());
    public static final DeferredItem<Item> SCORCHSTEEL_NUGGET = ITEMS.registerSimpleItem("scorchsteel_nugget",
            new Item.Properties().fireResistant());
    public static final DeferredBlock<Block> SCORCHSTEEL_BLOCK = BLOCKS.registerSimpleBlock("scorchsteel_block",
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(5.0F, 1200.0F)
                    .sound(SoundType.NETHERITE_BLOCK).requiresCorrectToolForDrops());
    public static final DeferredItem<BlockItem> SCORCHSTEEL_BLOCK_ITEM = ITEMS.registerSimpleBlockItem(
            SCORCHSTEEL_BLOCK, new Item.Properties().fireResistant());

    // The Slag Regent: its summon item, its boss core and its metal.
    /** Keeper's Crucible metal rekindled with magma cream. Used in the Nether under the Foundry, it calls the Slag Regent. */
    public static final DeferredItem<Item> KINDLED_CRUCIBLE = ITEMS.registerItem("kindled_crucible",
            KindledCrucibleItem::new, new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON).fireResistant());
    /**
     * The Slag Regent's boss core. It opens Cinderite: with four cobalt ingots on the stump it makes four
     * (recipe {@code cinderite_ingot_from_ember}, #1337).
     */
    public static final DeferredItem<Item> REGENTS_EMBER = ITEMS.registerSimpleItem("regents_ember",
            new Item.Properties().rarity(Rarity.RARE).fireResistant());
    // Cores for the bosses of other mods (#114): paid once per player by Core's BossShares (data/<ns>/exile/boss_shares).
    public static final DeferredItem<Item> FROSTMAW_CORE = ITEMS.registerSimpleItem("frostmaw_core",
            new Item.Properties().rarity(Rarity.RARE));
    public static final DeferredItem<Item> UMVUTHI_CORE = ITEMS.registerSimpleItem("umvuthi_core",
            new Item.Properties().rarity(Rarity.RARE));
    public static final DeferredItem<Item> SCULPTOR_CORE = ITEMS.registerSimpleItem("sculptor_core",
            new Item.Properties().rarity(Rarity.RARE));
    public static final DeferredItem<Item> WROUGHTNAUT_CORE = ITEMS.registerSimpleItem("wroughtnaut_core",
            new Item.Properties().rarity(Rarity.RARE));
    public static final DeferredItem<Item> DEAD_KING_CORE = ITEMS.registerSimpleItem("dead_king_core",
            new Item.Properties().rarity(Rarity.RARE));
    public static final DeferredItem<Item> TYROS_CORE = ITEMS.registerSimpleItem("tyros_core",
            new Item.Properties().rarity(Rarity.RARE));

    /**
     * Cinderite: the first Nether-side Tinkers metal, the one that cuts Foundry stone (#65). Exile Tinkers makes it a
     * head material in {@code #exile_tinkers:foundry_breakers} whose trait, Slagcutter, cuts that stone fastest (#1337).
     */
    public static final DeferredItem<Item> CINDERITE_INGOT = ITEMS.registerSimpleItem("cinderite_ingot",
            new Item.Properties().fireResistant());
    public static final DeferredItem<Item> CINDERITE_NUGGET = ITEMS.registerSimpleItem("cinderite_nugget",
            new Item.Properties().fireResistant());
    public static final DeferredBlock<Block> CINDERITE_BLOCK = BLOCKS.registerSimpleBlock("cinderite_block",
            BlockBehaviour.Properties.of().mapColor(MapColor.NETHER).strength(5.0F, 1200.0F)
                    .sound(SoundType.NETHERITE_BLOCK).requiresCorrectToolForDrops());
    public static final DeferredItem<BlockItem> CINDERITE_BLOCK_ITEM = ITEMS.registerSimpleBlockItem(
            CINDERITE_BLOCK, new Item.Properties().fireResistant());

    /** Opens one Cast Lock in the Sunken Foundry. Found in Foundry chests and on its guardians. */
    public static final DeferredItem<Item> CAST_KEY = ITEMS.registerSimpleItem("cast_key",
            new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON));

    // The Gale Orrery (#181): its summon item, its boss core and its spawn egg.
    public static final DeferredItem<Item> STORM_LENS = ITEMS.registerItem("storm_lens",
            StormLensItem::new, new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON));
    /**
     * The Gale Orrery's boss core. It opens wings: Tinkers' wings modifier takes one (Exile Tinkers' recipe, #1337).
     */
    public static final DeferredItem<Item> ORRERY_GIMBAL = ITEMS.registerSimpleItem("orrery_gimbal",
            new Item.Properties().rarity(Rarity.RARE).fireResistant());
    public static final DeferredItem<Item> GALE_ORRERY_SPAWN_EGG = ITEMS.registerItem("gale_orrery_spawn_egg",
            p -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(GALE_ORRERY, 0xb5893a, 0x9fd3e6, p),
            new Item.Properties());

    public static final DeferredItem<Item> TOLLING_RING_SPAWN_EGG = ITEMS.registerItem("tolling_ring_spawn_egg",
            p -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(TOLLING_RING, 0x8a5a2b, 0xe8c67a, p),
            new Item.Properties());
    public static final DeferredItem<Item> FOUNDRY_KEEPER_SPAWN_EGG = ITEMS.registerItem("foundry_keeper_spawn_egg",
            p -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(FOUNDRY_KEEPER, 0x5d6066, 0xb87333, p),
            new Item.Properties());
    public static final DeferredItem<Item> SPLINTER_MATRIARCH_SPAWN_EGG = ITEMS.registerItem("splinter_matriarch_spawn_egg",
            p -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(SPLINTER_MATRIARCH, 0x241b36, 0xb9a9e6, p),
            new Item.Properties());
    public static final DeferredItem<Item> SLAG_REGENT_SPAWN_EGG = ITEMS.registerItem("slag_regent_spawn_egg",
            p -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(SLAG_REGENT, 0x3a2a24, 0xff7a1a, p),
            new Item.Properties());
    /** Vohr Ym Terat's summon, the fare for the crossing (docs/bosses/24-vohr-ym-terat.md § Summon). */
    public static final DeferredItem<Item> CHARONS_OBOL = ITEMS.registerItem("charons_obol", CharonsObolItem::new,
            new Item.Properties().stacksTo(16).rarity(Rarity.RARE));
    public static final DeferredItem<Item> VOHR_YM_TERAT_SPAWN_EGG = ITEMS.registerItem("vohr_ym_terat_spawn_egg",
            p -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(VOHR_YM_TERAT, 0xf4f4fa, 0xd4a637, p),
            new Item.Properties());
    // The Selenarch: its summon, its boss core, its material and its spawn egg.
    /** A sealed canister of air: opened on the Shelf's tether stone, it calls the Selenarch (26-selenarch.md § Summon). */
    public static final DeferredItem<Item> AIR_LURE = ITEMS.registerItem("air_lure", AirLureItem::new,
            new Item.Properties().stacksTo(16).rarity(Rarity.RARE));
    /** The Selenarch's boss core, the star fragment it guarded. It opens Act 10: it points to the four Reach stars. */
    public static final DeferredItem<Item> LODESTAR = ITEMS.registerItem("lodestar", LoreItem::new,
            new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant());
    /** Moonhorn, the Selenarch's material. Exile Tinkers turns it into a head and plating, Unmoored; until then it is plain. */
    public static final DeferredItem<Item> MOONHORN = ITEMS.registerItem("moonhorn", LoreItem::new, new Item.Properties());
    /** A ringed horn off the Selenarch, the Starwatch's calendar in its rings (its trophy). */
    public static final DeferredItem<Item> RINGED_HORN = ITEMS.registerItem("ringed_horn", LoreItem::new,
            new Item.Properties().stacksTo(1).rarity(Rarity.RARE));
    // The Mossback Engine's drops (05-mossback-engine.md § Drops).
    /** The Engine's boss core, its mended heart: it heads Act 4's tab. */
    public static final DeferredItem<Item> GEARWORK_HEART = ITEMS.registerItem("gearwork_heart", LoreItem::new,
            new Item.Properties().stacksTo(1).rarity(Rarity.RARE));
    /** Raw verdigris off its shell: mixed with copper into Verdigris alloy, the Act 3 Tinkers material. */
    public static final DeferredItem<Item> VERDIGRIS_SCRAPINGS = ITEMS.registerItem("verdigris_scrapings", LoreItem::new,
            new Item.Properties());
    /** A moss-grown shell plate (its trophy): Tinkers chestplate plating in Verdigris alloy, once Exile Tinkers takes it. */
    public static final DeferredItem<Item> MOSSBACK_PLATING = ITEMS.registerItem("mossback_plating", LoreItem::new,
            new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON));
    public static final DeferredItem<Item> MOSSBACK_ENGINE_SPAWN_EGG = ITEMS.registerItem("mossback_engine_spawn_egg",
            p -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(MOSSBACK_ENGINE, 0xb08d3c, 0x4f6b2a, p),
            new Item.Properties());
    // The Ooze Regent's drops (02-ooze-regent.md § Drops).
    /** The Regent's boss core, its clouded nucleus, still turning slowly in the hand. */
    public static final DeferredItem<Item> REGENTS_NUCLEUS = ITEMS.registerItem("regents_nucleus", LoreItem::new,
            new Item.Properties().stacksTo(1).rarity(Rarity.RARE));
    /** Its crown of slime crystals (the trophy): a Tinkers shield face once Exile Tinkers takes it. */
    public static final DeferredItem<Item> CRYSTAL_CROWN = ITEMS.registerItem("crystal_crown", LoreItem::new,
            new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON));
    public static final DeferredItem<Item> OOZE_REGENT_SPAWN_EGG = ITEMS.registerItem("ooze_regent_spawn_egg",
            p -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(OOZE_REGENT, 0x7fd3d9, 0x2b5f74, p),
            new Item.Properties());
    // The Splinter Matriarch's drops (03-splinter-matriarch.md § Drops, #2050).
    /** Her boss core: it hums, and it opens the Harmonizer and the Shardglass parts. */
    public static final DeferredItem<Item> SPLINTER_CORE = ITEMS.registerItem("splinter_core", LoreItem::new,
            new Item.Properties().stacksTo(1).rarity(Rarity.RARE));
    /** Shardglass, Act 2's Tinkers material ({@code c:gems/shardglass}): binding, plating and focus crystal; its trait is Exile Tinkers' Unbinding. */
    public static final DeferredItem<Item> SHARDGLASS = ITEMS.registerItem("shardglass", LoreItem::new, new Item.Properties());
    /** Her fang (the trophy): a Shardglass small-blade part with its own model, once Exile Tinkers takes it. */
    public static final DeferredItem<Item> SPLINTER_FANG = ITEMS.registerItem("splinter_fang", LoreItem::new,
            new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON));
    // The Thrummother's drops (04-thrummother.md § Drops).
    /** Her boss core: it gates queen breeding in the bee system (#54). */
    public static final DeferredItem<Item> ROYAL_COMB = ITEMS.registerItem("royal_comb", LoreItem::new,
            new Item.Properties().stacksTo(1).rarity(Rarity.RARE));
    /** Amberwax, Act 2's binding and plating: its Waggle trait waits on Exile Tinkers (#52). */
    public static final DeferredItem<Item> AMBERWAX = ITEMS.registerItem("amberwax", LoreItem::new, new Item.Properties());
    /** Propolis, a reagent for the bee system (#54). */
    public static final DeferredItem<Item> PROPOLIS = ITEMS.registerItem("propolis", LoreItem::new, new Item.Properties());
    /** Her stinger (the trophy): a Tinkers dagger blade in Amberwax, once Exile Tinkers takes it. */
    public static final DeferredItem<Item> ROYAL_STINGER = ITEMS.registerItem("royal_stinger", LoreItem::new,
            new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON));
    public static final DeferredItem<Item> THRUMMOTHER_SPAWN_EGG = ITEMS.registerItem("thrummother_spawn_egg",
            p -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(THRUMMOTHER, 0xd9932b, 0x3b2a1e, p),
            new Item.Properties());
    public static final DeferredItem<Item> SELENARCH_SPAWN_EGG = ITEMS.registerItem("selenarch_spawn_egg",
            p -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(SELENARCH, 0xd9d4c7, 0x1f4b4f, p),
            new Item.Properties());
    public static final DeferredItem<Item> ANU_SPAWN_EGG = ITEMS.registerItem("anu_spawn_egg",
            p -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(ANU, 0x34241a, 0xdfb03a, p),
            new Item.Properties());
    public static final DeferredItem<Item> DREAD_LICH_SPAWN_EGG = ITEMS.registerItem("dread_lich_spawn_egg",
            p -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(DREAD_LICH, 0x726c61, 0x5fa8f0, p),
            new Item.Properties());
    public static final DeferredItem<Item> DREAD_QUEEN_SPAWN_EGG = ITEMS.registerItem("dread_queen_spawn_egg",
            p -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(DREAD_QUEEN, 0x9fb2c2, 0x6b1420, p),
            new Item.Properties());
    // The Gleam Consort's summon and drops (12-gleam-consort.md § Summon and arena, § Drops; #3147).
    /** The Glazed Crown: set on ender slime grass in the outer End once the stars have fallen, it calls the Consort. */
    public static final DeferredItem<Item> GLAZED_CROWN = ITEMS.registerItem("glazed_crown",
            com.cybersicilian.exile_frontier.boss.consort.GlazedCrownItem::new,
            new Item.Properties().stacksTo(1).rarity(Rarity.RARE));
    /** The Consort's Prism: its core, and the Prism Reach line's optics gate. */
    public static final DeferredItem<Item> CONSORTS_PRISM = ITEMS.registerItem("consorts_prism", LoreItem::new,
            new Item.Properties().rarity(Rarity.EPIC).fireResistant());
    /** Star glaze, the gel it leaves: Exile Tinkers' gleam gel can be made of it. */
    public static final DeferredItem<Item> STAR_GLAZE = ITEMS.registerItem("star_glaze", LoreItem::new,
            new Item.Properties().rarity(Rarity.RARE));
    // The Dread Queen's seal and drops (29-dread-queen.md § Summon and arena, § Drops; #3113).
    /** The Seal of the Seneschal: pressed into the seat of the empty throne in the Hall of Standards, it calls her. */
    public static final DeferredItem<Item> SEAL_OF_THE_SENESCHAL = ITEMS.registerItem("seal_of_the_seneschal",
            com.cybersicilian.exile_frontier.boss.dreadqueen.SealOfTheSeneschalItem::new,
            new Item.Properties().stacksTo(1).rarity(Rarity.RARE));
    /** The Seal, cracked: her core, for her bestiary page and the Recurrence. */
    public static final DeferredItem<Item> CRACKED_SEAL = ITEMS.registerItem("cracked_seal", LoreItem::new,
            new Item.Properties().stacksTo(1).rarity(Rarity.RARE));
    /** Dreadvelvet, the cloth of her standards. Exile Tinkers turns it into plating and bindings, Heraldry; until then it is plain. */
    public static final DeferredItem<Item> DREADVELVET = ITEMS.registerItem("dreadvelvet", LoreItem::new, new Item.Properties());
    /** The Seneschal's Crown, iron spikes on a cracked band (her trophy). */
    public static final DeferredItem<Item> SENESCHALS_CROWN = ITEMS.registerItem("seneschals_crown", LoreItem::new,
            new Item.Properties().stacksTo(1).rarity(Rarity.RARE));
    public static final Supplier<CreativeModeTab> TAB = TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.exile_frontier"))
            .icon(() -> new ItemStack(TUNED_CORE.get()))
            .displayItems((params, out) -> {
                List.of(CRACKED_TUNING_FORK, TUNED_CORE, BELLBRONZE_INGOT, BELLBRONZE_NUGGET, BELLBRONZE_BLOCK_ITEM,
                    BELL_SHARD, COLD_CRUCIBLE, KEEPERS_CRUCIBLE, CRUCIBLE_HARNESS, SCORCHSTEEL_INGOT, SCORCHSTEEL_NUGGET, SCORCHSTEEL_BLOCK_ITEM, CAST_KEY, TOLLING_RING_SPAWN_EGG, FOUNDRY_KEEPER_SPAWN_EGG).forEach(i -> out.accept(i.get()));
                // The Slag Regent's items.
                List.of(KINDLED_CRUCIBLE, REGENTS_EMBER, CINDERITE_INGOT, CINDERITE_NUGGET, CINDERITE_BLOCK_ITEM, SLAG_REGENT_SPAWN_EGG)
                        .forEach(i -> out.accept(i.get()));
                List.of(FROSTMAW_CORE, UMVUTHI_CORE, SCULPTOR_CORE, WROUGHTNAUT_CORE, DEAD_KING_CORE, TYROS_CORE).forEach(i -> out.accept(i.get()));
                List.of(STORM_LENS, ORRERY_GIMBAL, GALE_ORRERY_SPAWN_EGG).forEach(i -> out.accept(i.get()));
                List.of(REGENTS_NUCLEUS, CRYSTAL_CROWN, OOZE_REGENT_SPAWN_EGG).forEach(i -> out.accept(i.get()));
                List.of(SPLINTER_CORE, SHARDGLASS, SPLINTER_FANG, SPLINTER_MATRIARCH_SPAWN_EGG).forEach(i -> out.accept(i.get()));
                List.of(ROYAL_COMB, AMBERWAX, PROPOLIS, ROYAL_STINGER, THRUMMOTHER_SPAWN_EGG).forEach(i -> out.accept(i.get()));
                List.of(GEARWORK_HEART, VERDIGRIS_SCRAPINGS, MOSSBACK_PLATING, MOSSBACK_ENGINE_SPAWN_EGG).forEach(i -> out.accept(i.get()));
                List.of(CHARONS_OBOL, VOHR_YM_TERAT_SPAWN_EGG).forEach(i -> out.accept(i.get()));
                List.of(AIR_LURE, LODESTAR, MOONHORN, RINGED_HORN, SELENARCH_SPAWN_EGG).forEach(i -> out.accept(i.get()));
                out.accept(ANU_SPAWN_EGG.get());
                out.accept(DREAD_LICH_SPAWN_EGG.get());
                List.of(SEAL_OF_THE_SENESCHAL, CRACKED_SEAL, DREADVELVET, SENESCHALS_CROWN, DREAD_QUEEN_SPAWN_EGG).forEach(i -> out.accept(i.get()));
                // An omen for each boss with a summon clip (docs/bosses/README.md § Boss omens).
                List.of(TOLLING_RING, OOZE_REGENT, THRUMMOTHER, FOUNDRY_KEEPER, MOSSBACK_ENGINE, SLAG_REGENT, GALE_ORRERY, VOHR_YM_TERAT, SELENARCH, ANU, DREAD_LICH, DREAD_QUEEN)
                        .forEach(b -> out.accept(BossOmenBlock.stack(b.get())));
                out.accept(BossOmenBlock.stack(GLEAM_CONSORT.get())); // the Gleam Consort's (#3025)
                List.of(GLAZED_CROWN, CONSORTS_PRISM, STAR_GLAZE).forEach(i -> out.accept(i.get())); // (#3147)
                out.accept(BossOmenBlock.stack(ESCAPEMENT.get())); // the Escapement's (#3103)
                out.accept(BossOmenBlock.stack(CRUCIBLE_WYRM.get())); // the Crucible Wyrm's (#3104)
                out.accept(BossOmenBlock.stack(ARC_TYRANT.get())); // the Arc Tyrant's (#3105)
                out.accept(BossOmenBlock.stack(PRISM_CHOIR.get())); // the Prism Choir's descend
                out.accept(BossOmenBlock.stack(HOLLOW_STAR.get())); // the Hollow Star's heart pulse
                List.of(REMEMBERED_FALL, BROKEN_CHORD, FIRST_VOICE).forEach(b -> out.accept(BossOmenBlock.stack(b.get()))); // the Echoes' rise
                out.accept(BossOmenBlock.stack(ARCHON.get())); // the Archon's wake
                FOUNDRY_STONE_ITEMS.forEach(i -> out.accept(i.get()));
                GEODE_ITEMS.forEach(i -> out.accept(i.get()));
                WORKS_ITEMS.forEach(i -> out.accept(i.get()));
            })
            .build());

    private FrontierRegistries() {
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        SOUNDS.register(modBus);
        ENTITIES.register(modBus);
        ITEMS.register(modBus);
        TABS.register(modBus);
    }
}
