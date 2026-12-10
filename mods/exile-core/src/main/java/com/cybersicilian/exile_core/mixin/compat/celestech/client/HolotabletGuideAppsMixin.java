package com.cybersicilian.exile_core.mixin.compat.celestech.client;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.lang.reflect.RecordComponent;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The Holotablet keeps its displays and loses its guide apps (rule 4: the Ledger is the one guide; #707, late-tech hook
 * 16): no Wiki, no Blueprints, and no "Stuck?" recipe path, which only opens Wiki pages. Missions, the atlas, the
 * meteorite log, telemetry and the report stay. The home screen's icons are laid out again without them, on CelesTech's
 * own grid (four to a row, rows centred), and nothing can switch to a cut app: every switch goes through
 * {@code abrir(App)}. How CelesTech machines are built is the Ledger's {@code celestech_structures} process (the
 * Structure Loader's own blueprint list and the Structure Assembler); the hold-to-view key is off in
 * {@code TeclaVerOffMixin}. The app enum and the icon record are private to CelesTech, hence {@link Coerce} and
 * reflection on the record. Client only.
 */
@Mixin(targets = "com.crist.celestech.cliente.guia.HolotabletaScreen", remap = false)
abstract class HolotabletGuideAppsMixin {
    /** {@code HolotabletaScreen.App} names that are guide content. */
    @Unique
    private static final Set<String> EXILE$CUT = Set.of("WIKI", "PLANOS", "ATASCO");
    /** CelesTech's home grid ({@code iconos()}): centre x, column and row pitch, first row y, icon width less pitch. */
    @Unique
    private static final int EXILE$MID = 400, EXILE$COL = 130, EXILE$ROW = 118, EXILE$TOP = 132, EXILE$GAP = 50;

    @Inject(method = "abrir", at = @At("HEAD"), cancellable = true)
    private void exile$noGuideApp(@Coerce Object app, CallbackInfo ci) {
        if (EXILE$CUT.contains(((Enum<?>) app).name())) ci.cancel();
    }

    @Inject(method = "iconos", at = @At("RETURN"), cancellable = true)
    private void exile$homeWithoutGuides(CallbackInfoReturnable<List<Object>> cir) {
        List<Object> icons = cir.getReturnValue();
        if (icons == null || icons.isEmpty()) return;
        try {
            Class<?> icon = icons.get(0).getClass();
            RecordComponent[] parts = icon.getRecordComponents();
            Method appOf = parts[0].getAccessor(), nameOf = parts[1].getAccessor();
            appOf.setAccessible(true);
            nameOf.setAccessible(true);
            Constructor<?> make = icon.getDeclaredConstructor(parts[0].getType(), String.class, int.class, int.class);
            make.setAccessible(true);
            List<Object[]> kept = new ArrayList<>();
            for (Object each : icons) {
                Object app = appOf.invoke(each);
                if (EXILE$CUT.contains(((Enum<?>) app).name())) continue;
                kept.add(new Object[] {app, nameOf.invoke(each)});
            }
            if (kept.size() == icons.size()) return;
            int n = kept.size();
            List<Object> laid = new ArrayList<>(n);
            for (int i = 0; i < n; i++) {
                int row = i / 4, inRow = Math.min(4, n - row * 4);
                int x = EXILE$MID - (inRow * EXILE$COL - EXILE$GAP) / 2 + (i % 4) * EXILE$COL;
                laid.add(make.newInstance(kept.get(i)[0], kept.get(i)[1], x, EXILE$TOP + row * EXILE$ROW));
            }
            cir.setReturnValue(laid);
        } catch (ReflectiveOperationException | RuntimeException e) {
            // CelesTech changed its icon record: leave its home screen as it is; abrir still refuses the cut apps.
        }
    }
}
