package decor;
import java.util.*;

/** Side-effect free decisions shared by block adapters and the offline checks. */
final class Workshop {
    record Change(int mask,int payment) {}
    static Change shaft(int mask,int face,boolean paired,boolean paid,boolean held,boolean creative){
        if(mask<0 || mask>63 || face<0 || face>5)throw new IllegalArgumentException();
        boolean installed=(mask&(1<<face))!=0;
        if(held && (!paid || installed) || !held && paid && !installed)return new Change(mask,0);
        int next=Control.toggle(mask,face,paired);
        return new Change(next,paid&&!creative?(installed?-1:1):0);
    }
    static int returned(int mask,boolean both,boolean paid){
        return paid?Integer.bitCount(both?mask&0b010110:mask):0;
    }
    static int turn(int mask,int[] permutation){
        int dest=0,seen=0;
        for(int i=0;i<6;i++){
            int d=permutation[i];
            if(d<0||d>5||(seen&(1<<d))!=0)throw new IllegalArgumentException();
            seen|=1<<d;
            if((mask&(1<<i))!=0)dest|=1<<d;
        }
        return dest;
    }
    static boolean canCoat(int group,int changed,int supply,boolean creative){
        return group>0&&changed>0&&changed<=group&&(creative||supply>=changed);
    }
    static int resize(int size,boolean shrink,boolean free){
        if(size<0 || size>3)throw new IllegalArgumentException();
        if(shrink)return Math.max(0,size-1);
        return free?Math.min(3,size+1):size;
    }
    static String prefix(String s,int limit){
        return s.substring(0,s.offsetByCodePoints(0,Math.min(s.codePointCount(0,s.length()),limit)));
    }
    static void verify(){
        for(int mask=0;mask<64;mask++)for(int face=0;face<6;face++)for(boolean both:new boolean[]{false,true}){
            if(both&&((mask>>face)&1)!=((mask>>(face^1))&1))continue;
            var v=shaft(mask,face,both,true,(mask&(1<<face))==0,false);
            assert returned(v.mask(),both,true)-returned(mask,both,true)==v.payment();
            assert returned(v.mask(),both,false)==0;
        }
        for(int n=1;n<=288;n++)for(int k=1;k<=n;k++){
            assert !canCoat(n,k,k-1,false)&&canCoat(n,k,k,false)&&canCoat(n,k,0,true);
        }
        assert !canCoat(1,2,99,true)&&!canCoat(0,0,1,false);
        System.out.println("PASS 41616 group finish budgets and rejection of insufficient materials");
        int n=0;
        for(int m=0;m<64;m++){
            int[] y={0,1,5,4,2,3},mirror={0,1,2,3,5,4};
            assert turn(turn(turn(turn(m,y),y),y),y)==m;
            assert turn(turn(m,mirror),mirror)==m;
            for(int f=0;f<6;f++)for(boolean paired:List.of(true,false))for(boolean creative:List.of(true,false)){
                int initial=m&~(1<<f);
                if(paired)initial&=~(1<<(f^1));
                var a=shaft(initial,f,paired,true,true,creative);
                var b=shaft(a.mask,f,paired,true,false,creative);
                assert b.mask==initial && a.payment+b.payment==0 && a.payment==(creative?0:1);
                assert shaft(a.mask,f,paired,true,true,creative).payment==0;
                assert shaft(initial,f,paired,true,false,creative).mask==initial;
                assert shaft(initial,f,paired,false,false,creative).mask==a.mask;
                n++;
            }
        }
        assert resize(3,false,true)==3 && resize(2,false,false)==2 && resize(3,true,false)==2;
        assert prefix("Δ🔧ABC",2).equals("Δ🔧") && prefix("🔧",1).equals("🔧");
        System.out.println("PASS "+n+" shaft transactions, rotation and mirror inverses, boiler clearance, Unicode plates");
    }
}
