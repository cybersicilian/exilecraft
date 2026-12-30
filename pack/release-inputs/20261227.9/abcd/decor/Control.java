package decor;
import java.util.*;

record Control(int mode,int comparison,int threshold) {
    record Result(boolean active,int signal) {}
    Control {
        if(mode<0||mode>3||comparison<0||comparison>2||threshold<1)throw new IllegalArgumentException();
    }
    Result evaluate(float used,float capacity,float speed){
        int metric=(int)switch(mode){case 0->used;case 1->capacity-used;case 2->capacity;default->Math.abs(speed);};
        boolean active=Integer.compare(metric,threshold)==comparison-1;
        return new Result(active,active?15:(int)Math.clamp((float)metric/threshold*15,0,15));
    }
    static int breaker(int value,boolean down){
        if(down)return value==15?8:0;
        return value==0?8:15;
    }
    static int lever(int value,boolean down){return Math.clamp(value+(down?-1:1),0,15);}
    static boolean light(boolean lit,boolean powered,boolean input){return lit ^ (!powered && input);}
    static int toggle(int mask,int face,boolean both){
        int bit=1<<face;
        int change=both?bit|1<<(face^1):bit;
        return (mask&bit)==0?mask|change:mask&~change;
    }
    public static void main(String[] args){
        Workshop.verify();
        for(int mask=0;mask<64;mask++)for(int i=0;i<6;i++){
            assert toggle(toggle(mask,i,false),i,false)==mask;
            int n=toggle(mask,i,true);
            assert ((n>>i)&1)==((n>>(i^1))&1) && ((mask^n)&(1<<i))!=0;
        }
        int b=0;
        for(int target:List.of(8,15,15,8,0,0)){
            b=breaker(b,target<b || target==0);assert b==target;
        }
        int n=0;for(int i=0;i<17;i++)n=lever(n,false);
        assert n==15;for(int i=0;i<17;i++)n=lever(n,true);assert n==0;
        boolean lit=false,last=false;
        for(boolean high:List.of(true,true,false,false,true,false)){
            lit=light(lit,last,high);last=high;
        }
        assert !lit;
        int[] values={50,150,200,64};
        for(int mode=0;mode<4;mode++)for(int op=0;op<3;op++)for(int t=1;t<=256;t++){
            var r=new Control(mode,op,t).evaluate(50,200,-64);
            int v=values[mode];
            assert r.active==(op==0?v<t:op==1?v==t:v>t);
            assert r.signal==(r.active?15:Math.min(15,15*v/t));
        }
        System.out.println("PASS 3072 automatic clutch decisions, 384 face edits, paired faces, breaker 0/8/15, lever bounds, latched lamp");
    }
}
