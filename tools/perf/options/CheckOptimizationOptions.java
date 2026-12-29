import com.cybersicilian.exile_core.mixin.compat.CompatMixinPlugin;
import java.lang.reflect.Proxy;
import java.util.List;
import net.neoforged.fml.loading.LoadingModList;
import net.neoforged.fml.loading.moddiscovery.ModFileInfo;
import net.neoforged.neoforgespi.language.IModInfo;
import org.apache.maven.artifact.versioning.DefaultArtifactVersion;

/** Offline only. The test classpath shadows two loader queries with isolated fixtures. */
public final class CheckOptimizationOptions {
    private record Option(String key, String mod, String hook, String version, boolean compactOnly) {
        String property() { return "exilecraft.optimize." + key; }
    }

    private static final List<Option> OPTIONS = List.of(
            new Option("soundSizes", "neoforge", "SizeAudioMixin", "21.1.267", false),
            new Option("soundCache", "neoforge", "AudioCacheMixin", "21.1.267", false),
            new Option("soundCache", "neoforge", "AudioBufferMixin", "21.1.267", false),
            new Option("soundCache", "neoforge", "AudioTeardownMixin", "21.1.267", false),
            new Option("soundCache", "neoforge", "AudioExitMixin", "21.1.267", false),
            new Option("sableProperties", "sable", "SharedPhysicsMixin", "2.0.6", false),
            new Option("entryRules", "everycomp", "RegistrationRulesMixin", "1.21-2.11.62", false),
            new Option("entryRules", "everycomp", "PendingRulesMixin", "1.21-2.11.62", false),
            new Option("voltaicTurns", "voltaic", "VoltaicTurnsMixin", "1.2.2", false),
            new Option("voxelJoins", "neoforge", "AxisMixin", "21.1.267", false),
            new Option("voxelJoins", "neoforge", "GridJoinMixin", "21.1.267", false),
            new Option("tagSets", "neoforge", "TagBindingsMixin", "21.1.267", false),
            new Option("tagSets", "neoforge", "TagSnapshotMixin", "21.1.267", false),
            new Option("stateIds", "neoforge", "StateIdMixin", "21.1.267", false),
            new Option("stateIds", "neoforge", "StateRegistryMixin", "21.1.267", false),
            new Option("slotNames", "accessories", "SlotNameMixin", "1.1.0-beta.54+1.21.1", false),
            new Option("slotOrder", "accessories_compat_layer", "SlotOrderMixin", "0.1.13", false),
            new Option("fastenerScan", "fairylights", "FastenerScanMixin", "8.0.16", false),
            new Option("scopeProbe", "fancymenu", "ScopeProbeMixin", "3.11.0", false),
            new Option("dimensionName", "sereneseasons", "DimensionNameMixin", "10.1.0.9", false),
            new Option("airScan", "ambientsounds", "AirPocketScannerMixin", "6.3.11", false),
            new Option("culling", "entityculling", "CullingRulesMixin", "1.12.2", false),
            new Option("biomeColors", "alexscaves", "BiomeColorAccess", "1.1.3", false),
            new Option("biomeColors", "alexscaves", "BiomeColorMixin", "1.1.3", false),
            new Option("biomeColors", "alexscaves", "BiomeRgbMixin", "1.1.3", false),
            new Option("skyKeys", "celestech", "SkySpriteKeysMixin", "0.601.2", false),
            new Option("modelPrefix", "species", "CompactModelPrefixMixin", "4.1", false),
            new Option("meshes", "celestech", "CompactMeshMixin", "0.601.2", true),
            new Option("meshes", "celestech", "MachineUploadMixin", "0.601.2", true),
            new Option("vertex", "celestech", "CompactVertexMixin", "0.601.2", false),
            new Option("locations", "fancymenu", "CompactPickerMixin", "3.11.0", true),
            new Option("propertyLayouts", "ferritecore", "PropertyLayoutMixin", "7.0.3", false),
            new Option("shapeCaches", "ferritecore", "ShapeCacheMixin", "7.0.3", false),
            new Option("shapeCaches", "ferritecore", "ShapeRowMixin", "7.0.3", false),
            new Option("emptyPatch", "owo", "DerivedComponentsMixin", "0.12.15.6-beta.1+1.21", false),
            new Option("emptyPatch", "ferritecore", "CompactEmptyPatchMixin", "7.0.3", false),
            new Option("hullSettings", "create_submarine", "HullConfigMixin", "3.4.8", false),
            new Option("hullSettings", "create_submarine", "HullSyncMixin", "3.4.8", false),
            new Option("tooltips", "quark", "CompactTooltipMixin", "4.1-489", false),
            new Option("sky", "iris", "CompactSkyMixin", "1.8.14-beta.1+mc1.21.1", true),
            new Option("animationKeys", "geckolib", "CompactAnimationMixin", "4.9.5", false),
            new Option("animationKeys", "geckolib", "IndexedPlaybackMixin", "4.9.5", false),
            new Option("streamGeometry", "geckolib", "StreamGeometryMixin", "4.9.5", false),
            new Option("modelPaths", "modernfix", "ModelIndexMixin", "5.28.0+mc1.21.1", false),
            new Option("modelPaths", "modernfix", "ResourceAccess", "5.28.0+mc1.21.1", false),
            new Option("attachmentNames", "superbwarfare", "AttachmentNameMixin", "0.8.9.2", false),
            new Option("fallbackText", "superbwarfare", "ClientLanguageAccess", "0.8.9.2", false),
            new Option("fallbackText", "superbwarfare", "FallbackTextMixin", "0.8.9.2", false),
            new Option("decocraft", "decocraft", "CompactTextureSourceMixin", "3.0.11", false),
            new Option("decocraft", "decocraft", "CompactFurnitureMixin", "3.0.11", false),
            new Option("punchy", "punchy", "CompactTuningMixin", "3.2c", false),
            new Option("registryNames", "carryon", "CompactRegistryNamesMixin", "2.2.6", false));

    private static int cases;
    static IModInfo mod(String id, String version) {
        var v = new DefaultArtifactVersion(version);
        return (IModInfo) Proxy.newProxyInstance(CheckOptimizationOptions.class.getClassLoader(),
                new Class<?>[]{IModInfo.class}, (instance, method, args) -> switch (method.getName()) {
                    case "getModId" -> id;
                    case "getVersion" -> v;
                    default -> throw new AssertionError(method.getName());
                });
    }

    private static void verify(String id, String hook, boolean enabled, boolean match, IModInfo... mods) {
        LoadingModList.expected = id;
        LoadingModList.checked = 0;
        LoadingModList.file = mods.length == 0 ? null : new ModFileInfo(List.of(mods));
        String name = "com.cybersicilian.exile_core.mixin.compat." + id + "." + hook;
        boolean result = new CompatMixinPlugin().shouldApplyMixin("unlinked", name);
        assert result == (enabled && match) : name + " result=" + result;
        assert LoadingModList.checked == (enabled ? 1 : 0) : name + " checked=" + LoadingModList.checked;
        cases++;
    }

    private static void check(Option item, boolean enabled) {
        // Geometry and animation hooks share this mixin. Its animation option applies inside the method.
        if (item.hook().equals("CompactAnimationMixin")) enabled = true;
        var id = item.mod();
        var hook = item.hook();
        var version = item.version();
        var wrong = mod(id, "7.0.1");
        var right = mod(id, version);
        verify(id, hook, enabled, false);
        verify(id, hook, enabled, false, mod("other", version));
        verify(id, hook, enabled, false, wrong);
        verify(id, hook, enabled, false, mod("other", version), wrong);
        verify(id, hook, enabled, true, right);
        verify(id, hook, enabled, true, mod("other", "7.0.1"), right);
    }

    private static void present(String id, String hook) {
        verify(id, hook, true, false);
        verify(id, hook, true, true, mod(id, "1.0.0"));
    }

    private static void profile(boolean compact, boolean eager, boolean strings, Option changed, boolean on) {
        if (changed != null) System.setProperty(changed.property(), Boolean.toString(on));
        for (var item : OPTIONS) {
            boolean enabled = changed != null && item.key().equals(changed.key()) ? on : compact || !item.compactOnly();
            if (eager && (item.key().equals("meshes") || item.key().equals("locations"))) enabled = false;
            if (strings && item.key().equals("streamGeometry")) enabled = false;
            if (Boolean.getBoolean("exilecraft.originalFrameLoops") && switch (item.key()) {
                case "slotNames", "slotOrder", "fastenerScan", "scopeProbe", "dimensionName" -> true;
                case "airScan", "culling", "biomeColors", "skyKeys", "attachmentNames" -> true;
                default -> false;
            }) enabled = false;
            check(item, enabled);
        }
        present("celestech", "ImplantUseMixin");
        present("iris", "CelestialUniformsSkyMixin");
        present("quark", "ExtractLockedRowsMixin");
        present("punchy", "SpearChargeMixin");
        if (changed != null) System.clearProperty(changed.property());
    }

    public static void main(String[] args) {
        if (!CheckOptimizationOptions.class.desiredAssertionStatus()) throw new IllegalStateException("Pass -ea");
        for (var item : OPTIONS) System.clearProperty(item.property());
        for (String value : List.of("unset", "false", "true", "TRUE", "0", "unknown")) {
            if (value.equals("unset")) System.clearProperty("exilecraft.compact");
            else System.setProperty("exilecraft.compact", value);
            boolean compact = Boolean.parseBoolean(value);
            for (String hook : List.of("FurnitureIdentityMixin", "FurnitureBakeMixin")) {
                var rotation = new Option("furnitureTransforms", "decocraft", hook, "3.0.11", false);
                System.clearProperty(rotation.property());
                check(rotation, true);
                System.setProperty(rotation.property(), "false");
                check(rotation, false);
                System.setProperty(rotation.property(), "true");
                check(rotation, true);
                System.setProperty("exilecraft.optimize.decocraft", "false");
                check(rotation, false);
                System.clearProperty("exilecraft.optimize.decocraft");
                System.clearProperty(rotation.property());
            }
            var experiments = List.of(
                    new Option("deferredScreens", "oritech", "DeferredScreensMixin", "1.2.14", true),
                    new Option("stateMatrix", "ferritecore", "StateMatrixMixin", "7.0.3", true),
                    new Option("bakeKeys", "modernfix", "BakeKeysMixin", "5.28.0+mc1.21.1", true),
                    new Option("bakeVariants", "modernfix", "BakeVariantsMixin", "5.28.0+mc1.21.1", true),
                    new Option("quadFaces", "ferritecore", "QuadFacesMixin", "7.0.3", true),
                    new Option("stateViews", "ferritecore", "StateViewsMixin", "7.0.3", true),
                    new Option("faceOrder", "neoforge", "FaceOrderMixin", "21.1.267", true),
                    new Option("stateCodecs", "neoforge", "StateCodecsMixin", "21.1.267", true),
                    new Option("stateTraits", "neoforge", "StateTraitsMixin", "21.1.267", true),
                    new Option("smallSelectors", "neoforge", "SelectorCapacityMixin", "21.1.267", true));
            for (var experiment : experiments) System.clearProperty("exilecraft.experiment." + experiment.key());
            for (var experiment : experiments) {
                check(experiment, false);
                String flag = "exilecraft.experiment." + experiment.key();
                System.setProperty(flag, "true");
                for (var item : experiments) check(item, item == experiment && compact);
                System.setProperty("exilecraft.experiment.shared", "true");
                for (var item : experiments) check(item, item == experiment);
                System.clearProperty("exilecraft.experiment.shared");
                if (experiment.key().equals("stateTraits")) {
                    System.setProperty(flag, "reactions");
                    check(experiment, compact);
                    System.setProperty("exilecraft.experiment.shared", "true");
                    check(experiment, true);
                    System.setProperty(flag, "unknown");
                    check(experiment, false);
                    System.clearProperty("exilecraft.experiment.shared");
                }
                System.clearProperty(flag);
            }
            for (boolean eager : List.of(false, true)) for (boolean strings : List.of(false, true)) {
                System.setProperty("exilecraft.eagerClientAssets", Boolean.toString(eager));
                System.setProperty("exilecraft.fullGeometryStrings", Boolean.toString(strings));
                for (boolean original : List.of(false, true)) {
                    System.setProperty("exilecraft.originalFrameLoops", Boolean.toString(original));
                    profile(compact, eager, strings, null, false);
                    for (var item : OPTIONS) {
                        profile(compact, eager, strings, item, false);
                        profile(compact, eager, strings, item, true);
                    }
                }
            }
        }
        System.out.println("PASS " + cases + " profile, pin, diagnostic bypass and per-option checks");
    }
}
