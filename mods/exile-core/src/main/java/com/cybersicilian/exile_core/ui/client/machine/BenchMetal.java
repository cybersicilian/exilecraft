package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.WorldInk.*;
import static java.lang.Math.*;

/** Two-dimensional section of the fitted stock. The same colour and grain
 * as the three-dimensional casting, with a lit shoulder and a dark return. */
final class BenchMetal {
    private BenchMetal() {}
    static void stock(CabinetInk ink,ConsoleSkin skin,double x,double y,double w,double h,int metal) {
        if(w<=0 || h<=0)return;
        if(skin.grain().equals(SurfaceMesh.WHITE)) {
            ink.tile(x,y,w,h,metal|0xff000000);
            return;
        }
        var tile=new MediumSurface.Tile(skin.grain());
        ink.sample(tile,x,y,w,h,.04,.07,clamp(w/215.,.09,.92),clamp(h/91.,.11,.91),shade(metal,1.12),0);
    }

    /** Corner cuts pass through the mounting shoulder, never into its face. */
    static void pad(CabinetInk ink,ConsoleSkin skin,double x,double y,double w,double h,double cut,int metal) {
        double c=clamp(cut,.25,min(w,h)*.35);
        ink.tile(x+c,y+1.45,w-c*2,h,0xb9090604);
        ink.tile(x+.81,y+c+.98,w,h-c*2,0xb9090604);
        stock(ink,skin,x+c,y,w-2*c,h,metal);
        stock(ink,skin,x,y+c,c+.22,h-2*c,metal);
        stock(ink,skin,x+w-c-.22,y+c,c+.22,h-2*c,metal);
        for(int k=0;k<2;k++)for(int j=0;j<2;j++) {
            double a=x+(k==0?c:w-c),b=y+(j==0?c:h-c);
            int sx=k==0?-1:1,sy=j==0?-1:1;
            ink.rule(a,b,a+sx*c*.5,b+sy*c*.5,c*1.40,metal|0xff000000);
            ink.rule(a+sx*c,b,a,b+sy*c,1,j==0?shade(metal,1.48):shade(metal,.55));
        }
        ink.tile(x+c,y,w-c*2,1,shade(metal,1.68));
        ink.tile(x,y+c,1,h-c*2,shade(metal,1.26));
        ink.tile(x+c,y+h-1,w-c*2,1,shade(metal,.49));
        ink.tile(x+w-1,y+c,1,h-c*2,shade(metal,.57));
    }
}
