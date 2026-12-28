package dev.xpotato.mc.neoforge;

import static dev.xpotato.mc.neoforge.MineralIndex.*;

/** Pure coordinate planning. No world, biome, chunk or mutable random state. */
final class DepositPattern {
    interface Point { void accept(int x,int y,int z); }
    interface Candidate { void accept(int x,int y,int z,boolean normal,boolean local); }
    // Every eight-chunk square contains two rich lanes per row, shared by all host minerals.
    static boolean rich(long seed,int x,int z) {
        long bits=band(seed,x,z);
        int u=(bits&1)==0?x&7:z&7,v=(bits&1)==0?z&7:x&7;
        int start=edge(bits,v);
        return u==start || u==start+1;
    }
    static long band(long seed,int x,int z) {
        return mix(seed ^ ((long)(x>>3)<<32) ^ Integer.toUnsignedLong(z>>3) ^ 0x3c79ac492ba7b653L);
    }
    static int edge(long bits,int v) {
        int slope=(bits&2)==0?1:-1;
        return 2+(int)((bits>>>2)%3)+slope*(v/2-2);
    }
    static long mix(long v) {
        v=(v^(v>>>30))*0xbf58476d1ce4e5b9L;
        v=(v^(v>>>27))*0x94d049bb133111ebL;
        return v^(v>>>31);
    }

    static void chunk(Entry e,long seed,int cx,int cz,int tier,int percent,Point out) {
        regional(e,seed,cx,cz,tier,percent,false,(x,y,z,normal,local)->out.accept(x,y,z));
    }

    static void regional(Entry e,long seed,int cx,int cz,int tier,int percent,boolean enabled,Candidate out) {
        regional(e,seed,cx,cz,tier,percent,enabled,true,out);
    }

    static void regional(Entry e,long seed,int cx,int cz,int tier,int percent,boolean enabled,
                         boolean combine,Candidate out) {
        if (percent==0) return;
        boolean pool=enabled && combine;
        boolean planned=pool && rich(seed,cx,cz);
        Lode here=planned?Lode.plan(e,seed,cx,cz,tier,percent):null;
        if(here!=null) here.emit(cx,cz,out);
        // A 3x3 neighbourhood touches at most one other tile per axis.
        // Cache both hits and misses in local bit masks, without retaining world state.
        int checked=planned?1:0,combined=here!=null?1:0;
        // Reconstruct only intersecting fragments. The maximum horizontal radius is six.
        for (int x=cx-1;x<=cx+1;x++) for (int z=cz-1;z<=cz+1;z++) {
            int normal=MineralBudget.count(e,seed,x,z,tier,percent);
            boolean inBand=enabled && rich(seed,x,z);
            int local=enabled?MineralBudget.weighted(e,seed,x,z,tier,percent*(inBand?5:1)):normal;
            if(pool && inBand && local>normal) {
                int tile=((x>>3)==(cx>>3)?0:1) | ((z>>3)==(cz>>3)?0:2);
                int bit=1<<tile;
                if((checked&bit)==0) {
                    checked|=bit;
                    if(Lode.plan(e,seed,x,z,tier,percent)!=null) combined|=bit;
                }
                if((combined&bit)!=0) local-=Lode.share(normal,local);
            }
            int count=Math.max(normal,local);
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
                boolean baseline=i<normal, localized=i<local;
                body(e,bits,ax,ay,az,cx,cz,(a,b,c)->out.accept(a,b,c,baseline,localized));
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

    /** A deterministic lens inside the existing two-chunk-wide rich band.
     * Coordinates are reconstructed from the tile origin, never from neighbour chunks.
     * Vertical codes 0/1/2 are resolved against the local host by OreAttempts.horizon.
     */
    record Lode(int tileX,int tileZ,boolean swap,int sign,int offset,int start,int length,int budget) {
        static final int MIN=32, LARGE=128;

        static int share(int normal,int local) {
            return Math.clamp(local-normal,0,3);
        }

        static Lode plan(Entry e,long seed,int cx,int cz,int tier,int rate) {
            if(rate<=0) return null;
            int tx=cx & ~7,tz=cz & ~7;
            long bits=DepositPattern.band(seed,tx,tz);
            boolean swap=(bits&1)!=0;
            int sign=(bits&2)==0?1:-1;
            // Keep intervening tiles dispersed. Large lenses are rarer than medium ones.
            int roll=(int)(saltFor(bits,e,tier)>>>56);
            if(roll>=128) return null;
            int bodies=0;
            for(int v=0;v<8;v++) {
                int u=DepositPattern.edge(bits,v);
                for(int j=u;j<u+2;j++) {
                    int x=tx+(swap?v:j),z=tz+(swap?j:v);
                    bodies+=share(MineralBudget.count(e,seed,x,z,tier,rate),
                            MineralBudget.weighted(e,seed,x,z,tier,rate*5));
                }
            }
            int budget=bodies*e.size();
            if(budget<MIN) return null;
            if(budget>=LARGE && roll>=64) return null;
            int length=Math.min(budget>=LARGE?96:40,budget/8*4);
            long salt=saltFor(bits,e,tier);
            int start=64-length/2+2*(Math.floorMod(salt,9)-4);
            int offset=(DepositPattern.edge(bits,0)+1)*16-sign*8+(int)((salt>>>12)%9)-4;
            return new Lode(tx,tz,swap,sign,offset,start,length,budget);
        }

        private static long saltFor(long bits,Entry e,int tier) {
            return DepositPattern.mix(bits ^ e.id().hashCode() ^ (tier*0xd1b54a32d192ed03L));
        }

        // Spend the exact remaining budget on concentric runs, longest first.
        // The spine includes a bridging voxel at every sideways step, so faces touch.
        void emit(int cx,int cz,DepositPattern.Candidate out) {
            int row=(swap?cx-tileX:cz-tileZ)*16;
            int column=swap?cz-tileZ:cx-tileX;
            int first=Math.max(0,row-start),last=Math.min(length,row+16-start);
            if(first>=last) return;
            int extra=budget-(length+length/2-1);
            for(int i=first;i<last;i++) {
                int v=start+i,u=offset+sign*(v>>1);
                point(out,column,u,v,1);
                if(i>0 && (i&1)==0) point(out,column,u-sign,v,1);
                int rank=i<length/2?length-2*i-1:2*i-length;
                int left=extra;
                for(int shell=0;left>0;shell++) {
                    int span=Math.max(length/2,length-shell*4);
                    if(rank>=Math.min(span,left)) break;
                    // Alternate side faces after filling the centre column.
                    int du=shell<2?0:1+(shell-2)/3;
                    int y=shell<2?shell*2:((shell-2)%3+1)%3;
                    point(out,column,u+sign*du,v,y);
                    left-=span;
                }
            }
        }

        private void point(DepositPattern.Candidate out,int column,int u,int v,int y) {
            if((u>>4)!=column) return;
            out.accept(tileX*16+(swap?v:u),y,tileZ*16+(swap?u:v),false,true);
        }
    }
}
