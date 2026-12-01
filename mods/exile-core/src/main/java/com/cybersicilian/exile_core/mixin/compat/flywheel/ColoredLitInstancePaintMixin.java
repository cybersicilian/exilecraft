package com.cybersicilian.exile_core.mixin.compat.flywheel;

import com.cybersicilian.exile_core.paint.Paint;
import com.cybersicilian.exile_core.paint.client.PaintView;
import com.cybersicilian.exile_core.paint.client.PaintableInstance;
import dev.engine_room.flywheel.api.instance.Instance;
import dev.engine_room.flywheel.lib.instance.ColoredLitInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Paint on a Flywheel instance (#1554). The instance colour is multiplied by the paint's tint, the Glow Coat holds its
 * light at full, and a hidden Ghost hides it. The colour its visual sets (through either colour setter: Create's
 * overstress flash, kinetic debug colours) is kept as the base, so painting never compounds.
 */
@Mixin(ColoredLitInstance.class)
abstract class ColoredLitInstancePaintMixin implements PaintableInstance {
    private static final String SELF = "Ldev/engine_room/flywheel/lib/instance/ColoredLitInstance;";
    @Shadow public byte red;
    @Shadow public byte green;
    @Shadow public byte blue;
    @Shadow public int light;
    @Unique private int exile$paint;
    @Unique private int exile$base = 0xFFFFFF;
    @Unique private boolean exile$hid;

    @Inject(method = "color(BBBB)" + SELF, at = @At("TAIL"))
    private void exile$recolour(byte r, byte g, byte b, byte a, CallbackInfoReturnable<ColoredLitInstance> cir) {
        exile$capture();
    }

    @Inject(method = "color(BBB)" + SELF, at = @At("TAIL"))
    private void exile$recolour(byte r, byte g, byte b, CallbackInfoReturnable<ColoredLitInstance> cir) {
        exile$capture();
    }

    @ModifyVariable(method = "light(I)" + SELF, at = @At("HEAD"), argsOnly = true)
    private int exile$glow(int light) {
        return Paint.glow(exile$paint) ? Paint.FULL_BRIGHT : light;
    }

    @Override
    public void exile$paint(int paint, int worldLight) {
        boolean hide = PaintView.hidden(paint);
        if (paint == exile$paint && hide == exile$hid) return;
        boolean wasGlow = Paint.glow(exile$paint);
        exile$paint = paint;
        exile$write();
        if (Paint.glow(paint)) light = Paint.FULL_BRIGHT;
        else if (wasGlow) light = worldLight;
        Instance self = (Instance) this;
        if (hide != exile$hid) {
            exile$hid = hide;
            self.setVisible(!hide);
        }
        self.setChanged();
    }

    @Unique
    private void exile$capture() {
        exile$base = (red & 0xFF) << 16 | (green & 0xFF) << 8 | (blue & 0xFF);
        if (Paint.hasColour(exile$paint)) exile$write();
    }

    @Unique
    private void exile$write() {
        int c = Paint.tint(exile$base, exile$paint);
        red = (byte) (c >> 16);
        green = (byte) (c >> 8);
        blue = (byte) c;
    }
}
