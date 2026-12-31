package com.cybersicilian.exile_core.ui.client.machine;

import java.awt.image.BufferedImage;
import java.nio.file.Path;
import static java.lang.Math.*;

/** Repeatable finish stock for the cabinet press. The face texture is continuous at
 * module boundaries. Highlights on a moving bevel come from its real surface normal. */
final class CastingDies {
    private CastingDies() {}

    static void make(Path out,boolean check) throws Exception {
        for (var skin : Skin.values())
            InstrumentPress.publish(panel(skin),out.resolve("case_"+skin.id+".png"),check);
        InstrumentPress.publish(rolled(),out.resolve("rolled.png"),check);
    }

    enum Skin {
        OAK("hearth",0x392115,0x875336),
        BRONZE("mill",0x2c201c,0x77523b),
        STEEL("foundry",0x282426,0x83614a),
        ENAMEL("star",0x262022,0x645254);
        final String id;
        final int body,edge;
        Skin(String id,int body,int edge) { this.id=id; this.body=body; this.edge=edge; }
    }

    private static double grain(int x,int y,int salt) {
        int n = x*0x54321499 ^ y*0x64c5d29b ^ salt*0x993b614d;
        n ^= n>>>16;
        n *= 0x7feb352d;
        n ^= n>>>15;
        n *= 0x846ca68b;
        n ^= n>>>16;
        return (n & 65535)/32767.5-1;
    }

    private static int tint(int base,int wear,double a,double amount) {
        int out=0xff000000;
        for (int shift=0;shift<24;shift+=8) {
            double c=(base>>shift)&255;
            c+=( ((wear>>shift)&255)-c )*amount;
            out |= (int) clamp(round(a*c),0,255)<<shift;
        }
        return out;
    }

    /** Underpaint spans several pixels. Small roughness follows the tool marks,
     * with less scratching on a fired enamel face than on hot rolled steel. */
    static BufferedImage panel(Skin skin) {
        var image=new BufferedImage(256,256,BufferedImage.TYPE_INT_ARGB);
        for (int y=0;y<256;y++) for (int x=0;x<256;x++) {
            int seed=skin.ordinal()+17;
            int px=x>>1,py=y>>1;
            double cloud=grain(px>>4,py>>4,seed)*.085+grain(px>>3,py>>3,seed+1)*.057;
            double fleck=grain(px>>1,py>>1,seed+2)*.035+grain(px,py,seed+3)*.047;
            double sweep=grain(px>>4,py,seed+4)*.047+grain(x>>3,y,seed+5)*.033;
            double mark=grain(px>>2,py,seed+9);
            double light=1+cloud+fleck;
            double wear=0;
            switch (skin) {
                case OAK -> {
                    double swirl=sin(px*.129+py*.6)*.56+.08*sin(py*2.1);
                    double line=grain(px>>5,(int)floor(py+swirl),seed+3);
                    light+=line*.144+sweep*1.4+grain(0,py>>5,seed)*.1;
                    int joint=py%32;
                    if(joint==0) light*=.38;
                    if(joint==1) wear=.3;
                    if(joint==31) light*=.79;
                }
                case BRONZE -> {
                    light+=sweep*1.31+.052*sin(x*.066+y*.016);
                    if (mark>.94) wear=.20*grain(px,py,122)+.18;
                    if (mark<-.966) light*=.75;
                }
                case STEEL -> {
                    light+=sweep*1.55+grain(px>>3,py>>1,seed)*.063;
                    if (mark>.954) wear=.24;
                    if (mark<-.94) light*=.81;
                }
                case ENAMEL -> {
                    light+=.044*cos((px+py*.64)*.162)+sweep*.61;
                    if (mark>.966) wear=.14;
                }
            }
            if (grain(px,py,201)>.988) wear+=.18;
            image.setRGB(x,y,tint(skin.body,skin.edge,light,wear));
        }
        return image;
    }

    /** Palette-neutral material stock. The mesh applies the era's alloy and
     * maps the roll length along each chamfer, turned wall or hinge barrel. */
    static BufferedImage rolled() {
        var image=new BufferedImage(256,64,BufferedImage.TYPE_INT_ARGB);
        for(int y=0;y<64;y++) for(int x=0;x<256;x++) {
            double flake=grain(x>>2,y>>2,7)*8+grain(x>>1,y>>1,3)*7;
            double stroke=grain(x>>5,y,5)*12+grain(x>>3,y,6)*5;
            double luster=grain(x>>5,y>>3,2)*10+grain(x>>3,y>>3,1)*9;
            double highlight=11*sin(x*.084)+7*cos(x*.143+y*.15);
            double nick=grain(x>>1,y>>1,9);
            double v=220+flake+stroke+luster+highlight;
            if(nick<-.976) v*=.68;
            if(nick>.979) v=255;
            int tone=(int)clamp(round(v),88,255);
            image.setRGB(x,y,0xff000000|tone*0x10101);
        }
        return image;
    }
}
