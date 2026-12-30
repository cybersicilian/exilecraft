package com.cybersicilian.exile_core.ui.client.machine;

import static java.lang.Math.*;

import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;

/** Reproducible, unlettered metalwork. The client supplies scales, units, symbols and all motion. */
final class FittingsPress {
    private FittingsPress() {}
    static BufferedImage sheet(EraDies material) {
        int size=InstrumentSprite.SIZE;
        var sheet=new BufferedImage(size,RackSprite.HEIGHT,BufferedImage.TYPE_INT_ARGB);
        var g=sheet.createGraphics();
        int bottom=0;
        for (var s:RackSprite.values()) {
            var die=switch(s) {
                case SLIDE,LEVER,WHITE_BASE,CONTACT,BUS,EBONY,TRACK,BALL,PORCELAIN,THROW,MICA,ENAMEL,
                     START,DANGER,STOP,COLLAR,RESET,GUARD,KEYBED,KEY,KEY_DOWN,KEYWAY,KEY_BIT,FOB,ROCKER,
                     PADDLE,LINK,PULL,HOOK -> new SwitchDies(s);
                case KNOB,TRIM,FINE,WHEEL,DIGITS,BARREL,TOOTHED,ARM,HANDLE,RAIL,THUMB,LOW,HIGH,
                     FADER,BLUE,IVORY_KNOB,BRONZE,FLYWHEEL,BRACE,CRANK,PUMP,PLUNGER,WIND,PAWL,HOPPER,GATE -> new RegulatorDies(s);
                default -> new GaugeDies(s);
            };
            material.forge(die,s);
            var part=die.finish();
            int covered=0;
            for(int y=0;y<part.getHeight();y++) for(int x=0;x<part.getWidth();x++)
                if (part.getRGB(x,y)>>>24>16) covered++;
            if (covered<part.getWidth()*part.getHeight()*.018) throw new IllegalStateException("Empty fitting "+s);
            g.drawImage(part,s.u,s.v,null);
            bottom=max(bottom,s.v+part.getHeight());
        }
        g.dispose();
        System.out.println(RackSprite.values().length+" fitting dies used "+bottom+" / "+RackSprite.HEIGHT+" rows");
        return sheet;
    }
}
