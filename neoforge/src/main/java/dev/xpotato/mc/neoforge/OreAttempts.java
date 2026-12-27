package dev.xpotato.mc.neoforge;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.FluidTags;
import net.minecraft.core.registries.Registries;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.placement.PlacementModifierType;
import net.minecraft.world.level.levelgen.placement.PlacementContext;
import net.minecraft.world.level.levelgen.placement.PlacementModifier;
import java.util.stream.Stream;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Scale a placement count, never ore size, fortune, or another provider's features. */
final class OreAttempts extends PlacementModifier {
    static final MapCodec<OreAttempts> CODEC=RecordCodecBuilder.mapCodec(i->i.group(
            Codec.STRING.fieldOf("resource").forGetter((OreAttempts a)->a.resource),
            Codec.intRange(1,16).fieldOf("count").forGetter((OreAttempts a)->a.base),
            Codec.BOOL.optionalFieldOf("shaped",false).forGetter((OreAttempts a)->a.shaped)
    ).apply(i,OreAttempts::new));
    private static final DeferredRegister<PlacementModifierType<?>> TYPES =
            DeferredRegister.create(Registries.PLACEMENT_MODIFIER_TYPE,"xpotato_core");
    private static final Supplier<PlacementModifierType<OreAttempts>> TYPE =
            TYPES.register("ore_attempts",()->()->CODEC);

    final String resource;
    final int base;
    private final boolean shaped;
    private final MineralIndex.Entry entry;
    private final java.util.function.IntSupplier percent;
    private volatile int activePercent=100;

    OreAttempts(String resource,int base,boolean shaped) {
        this.shaped=shaped;
        this.resource=resource;
        this.entry=MineralIndex.ALL.stream().filter(e -> e.id().equals(resource)).findFirst().orElseThrow();
        this.base=base;
        this.percent=OreOverlap.percent(resource);
    }

    void freeze() { activePercent=percent.getAsInt(); }
    int percent() { return activePercent; }

    static void register(IEventBus bus) { TYPES.register(bus); }

    static int scaled(int base,int percent,RandomSource random) {
        int value=base*percent, fraction=value%100;
        // Keep the original RNG sequence for every whole count, including the default.
        return value/100+(fraction!=0 && random.nextInt(100)<fraction ? 1 : 0);
    }

    int attempts(long seed,RandomSource random,BlockPos pos) {
        if (entry.weight()==100) return scaled(base,activePercent,random);
        return MineralBudget.count(entry,seed,pos.getX()>>4,pos.getZ()>>4,base,activePercent);
    }

    private static final ResourceLocation CONTINENTS=ResourceLocation.parse("strata:continents");

    static boolean followsWater(MineralIndex.Form form,ResourceLocation generator,int y,boolean wet) {
        return form==MineralIndex.Form.BAR && CONTINENTS.equals(generator) && wet && y>=-54 && y<=104;
    }

    @Override public Stream<BlockPos> getPositions(PlacementContext context,RandomSource random,BlockPos pos) {
        if (shaped) {
            if(activePercent==0) return Stream.empty();
            var generator=entry.form()==MineralIndex.Form.BAR
                    ?context.getLevel().getLevel().getChunkSource().getGenerator()
                        .getTypeNameForDataFixer().map(key->key.location()).orElse(null)
                    :null;
            Stream.Builder<BlockPos> points=Stream.builder();
            DepositPattern.chunk(entry,context.getLevel().getSeed(),pos.getX()>>4,pos.getZ()>>4,
                    base,activePercent,(x,y,z)->{
                if (entry.form()==MineralIndex.Form.CAP || entry.form()==MineralIndex.Form.BAR) {
                    int floor=context.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR_WG,x,z);
                    y=floor-3-Math.floorMod(y,4);
                    if (y<entry.low() || y>entry.high()) {
                        if(!CONTINENTS.equals(generator) || context.getLevel().isOutsideBuildHeight(floor)) return;
                        boolean wet=context.getLevel().getFluidState(new BlockPos(x,floor,z)).is(FluidTags.WATER);
                        if(!followsWater(entry.form(),generator,y,wet)) return;
                    }
                }
                if (!context.getLevel().isOutsideBuildHeight(y)) points.add(new BlockPos(x,y,z));
            });
            return points.build();
        }
        int n=attempts(context.getLevel().getSeed(),random,pos);
        if (n==0) return Stream.empty();
        if (n==1) return Stream.of(pos);
        return java.util.stream.IntStream.range(0,n).mapToObj(i -> pos);
    }
    @Override public PlacementModifierType<?> type() { return TYPE.get(); }
}
