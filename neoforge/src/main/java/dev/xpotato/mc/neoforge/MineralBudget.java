package dev.xpotato.mc.neoforge;

/** Adjacent intervals share a single sample per family, chunk and placement tier.
 * Changing a rate leaves all other intervals anchored at their original offsets. */
final class MineralBudget {
    static int count(MineralIndex.Entry mineral, long seed, int x, int z, int tier, int percent) {
        return weighted(mineral,seed,x,z,tier,percent*2);
    }
    // Half-percent units retain odd user rates without truncating the lean band.
    static int weighted(MineralIndex.Entry mineral,long seed,int x,int z,int tier,int halfPercent) {
        long chunk = ((long)x << 32) | Integer.toUnsignedLong(z);
        long salt = (long)mineral.family().hashCode() * 0x9e3779b97f4a7c15L;
        long bits = (seed + salt + tier * 0xd1b54a32d192ed03L) ^ chunk;
        // SplitMix64 finalizer
        bits = (bits ^ (bits >>> 30)) * 0xbf58476d1ce4e5b9L;
        bits = (bits ^ (bits >>> 27)) * 0x94d049bb133111ebL;
        bits ^= bits >>> 31;
        int sample = Math.floorMod(bits, 10000);
        int slot = Math.floorMod(sample - mineral.offset() * tier * 100, 10000);
        int quota = mineral.weight() * tier * halfPercent;
        return quota / 20000 + (slot*2 < quota % 20000 ? 1 : 0);
    }
}
