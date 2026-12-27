package dev.xpotato.mc.neoforge;

import static dev.xpotato.mc.neoforge.MineralIndex.*;

/** Pure coordinate planning. No world, biome, chunk or mutable random state. */
final class DepositPattern {
    interface Point { void accept(int x,int y,int z); }
    private static long mix(long v) {
        v=(v^(v>>>30))*0xbf58476d1ce4e5b9L;
        v=(v^(v>>>27))*0x94d049bb133111ebL;
        return v^(v>>>31);
    }

    static void chunk(Entry e,long seed,int cx,int cz,int tier,int percent,Point out) {
        if (percent==0) return;
        // Reconstruct only intersecting fragments. The maximum horizontal radius is six.
        for (int x=cx-1;x<=cx+1;x++) for (int z=cz-1;z<=cz+1;z++) {
            int count=MineralBudget.count(e,seed,x,z,tier,percent);
            if (count==0) continue;
            String key=switch (e.family()) {
                case "sulfide","polymetal" -> e.family();
                default -> e.id();
            };
            long cell=((long)x<<32)|Integer.toUnsignedLong(z);
            long salt=seed+key.hashCode()*0x9e3779b97f4a7c15L+tier*0xd1b54a32d192ed03L;
            for (int i=0;i<count;i++) {
                long bits=mix((salt ^ cell)+0x632be59bd9b4e019L*(i+1));
                int ax=x*16+((int)bits&15), az=z*16+((int)(bits>>>4)&15);
                if (ax<cx*16-6 || ax>cx*16+21 || az<cz*16-6 || az>cz*16+21) continue;
                int ay=e.low()+(int)((bits>>>8)%(e.high()-e.low()+1));
                body(e,bits,ax,ay,az,cx,cz,out);
            }
        }
    }

    // The two sulfide pairs share the same transform, with disjoint core and rim points.
    static void body(Entry e,long bits,int ax,int ay,int az,int cx,int cz,Point out) {
        int sign=(bits&256)==0 ? 1 : -1;
        int slope=(bits&512)==0 ? 1 : -1;
        int width=3+(int)((bits>>>11)&1);
        for (int i=0;i<e.size();i++) {
            int d=(i+1)/2*(i%2==0 ? 1 : -1);
            int u,v,h;
            switch (e.form()) {
                case VEIN -> { u=d; v=d/3; h=slope*(d/2); }
                case LENS -> { u=i<5 ? d : i-6; v=0; h=i<5 ? 0 : slope; }
                case POCKET -> { u=i&1; v=(i>>1)&1; h=i>>2; }
                case BED -> { u=i%width-width/2; v=i/width-1; h=0; }
                case BAR -> { u=d; v=(d*d)/8; h=0; }
                case CAP -> { u=i%3-1; v=i/3-1; h=u==1 ? -1 : 0; }
                case STOCK -> { u=d; v=(i%3)-1; h=i%2; }
                case RIM -> { u=i%2==0 ? -2 : 2; v=i<2 ? -2 : 2; h=0; }
                default -> throw new AssertionError(e.form());
            }
            v*=sign;
            int x=ax+((bits&1024)==0 ? u : v);
            int z=az+((bits&1024)==0 ? v : u);
            if ((x>>4)==cx && (z>>4)==cz) out.accept(x,ay+h,z);
        }
    }
}
