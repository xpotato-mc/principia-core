package dev.xpotato.mc.neoforge;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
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

    private volatile boolean combine=true;
    void freeze() { activePercent=percent.getAsInt(); combine=OreOverlap.LODES.get(); }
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

    // Heightmaps return the first free block, one above the top solid block.
    static int contact(ResourceLocation generator,String family,int floor,int y,
                       boolean wet,BlockState upper,BlockState lower) {
        if(!CONTINENTS.equals(generator) || !lower.is(Blocks.ANDESITE)) return y;
        if(family.equals("sulfide") && floor<=23 && floor>=-47 && wet && upper.is(Blocks.TUFF))
            return floor-7+Math.floorMod(y,2);
        if(family.equals("polymetal") && floor>=106 && !wet && upper.is(Blocks.GRANITE))
            return floor-15+Math.floorMod(y,2);
        return y;
    }

    // Strata 12 leaves a host sample five blocks below the terrain. Candidate origins determine richness.
    static boolean regional(String id) {
        return switch(id) {
            case "limestone","dolomite","sulfur","cinnabar","fluorite","tungsten","garnet","chalcopyrite" -> true;
            default -> false;
        };
    }
    static int horizon(String id,ResourceLocation host,int floor,int y) {
        int depth=depth(id,host);
        return depth==0?y:floor-depth+Math.floorMod(y,3)-1;
    }
    static int depth(String id,ResourceLocation host) {
        if(!host.getNamespace().equals("strata")) return 0;
        return switch(host.getPath()) {
            case "bedded_limestone" -> switch(id) {
                case "limestone" -> 9;
                case "dolomite" -> 13;
                default -> 0;
            };
            case "volcanic_breccia" -> switch(id) {
                case "sulfur" -> 8;
                case "cinnabar" -> 12;
                case "fluorite" -> 16;
                default -> 0;
            };
            case "skarn" -> switch(id) {
                case "garnet" -> 9;
                case "chalcopyrite" -> 12;
                case "tungsten" -> 15;
                default -> 0;
            };
            default -> 0;
        };
    }

    static int destination(boolean normal,boolean local,BlockState rock,int y,int target) {
        return rock.is(net.minecraft.tags.BlockTags.STONE_ORE_REPLACEABLES)
                || rock.is(net.minecraft.tags.BlockTags.DEEPSLATE_ORE_REPLACEABLES) ? (local?target:Integer.MIN_VALUE) : (normal?y:Integer.MIN_VALUE);
    }

    @Override public Stream<BlockPos> getPositions(PlacementContext context,RandomSource random,BlockPos pos) {
        if (shaped) {
            if(activePercent==0) return Stream.empty();
            boolean belt=entry.family().equals("sulfide") || entry.family().equals("polymetal");
            boolean regional=regional(entry.id());
            var generator=(entry.form()==MineralIndex.Form.BAR || belt || regional)
                    ?context.getLevel().getLevel().getChunkSource().getGenerator()
                        .getTypeNameForDataFixer().map(key->key.location()).orElse(null)
                    :null;
            Stream.Builder<BlockPos> points=Stream.builder();
            DepositPattern.regional(entry,context.getLevel().getSeed(),pos.getX()>>4,pos.getZ()>>4,
                    base,activePercent,regional && CONTINENTS.equals(generator),combine,(x,y,z,normal,local)->{
                boolean include=normal;
                if((belt || regional) && CONTINENTS.equals(generator)) {
                    var region=context.getLevel();
                    int floor=context.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR_WG,x,z);
                    if(belt && (floor<=23 || floor>=106) && !region.isOutsideBuildHeight(floor)
                            && !region.isOutsideBuildHeight(floor-15)) {
                        var top=new BlockPos(x,floor,z);
                        y=contact(generator,entry.family(),floor,y,region.getFluidState(top).is(FluidTags.WATER),
                                region.getBlockState(top.below(3)),region.getBlockState(top.below(4)));
                    }
                    if(regional && floor>=69 && floor<=193 && !region.isOutsideBuildHeight(floor)
                            && !region.isOutsideBuildHeight(floor-17)) {
                        var top=new BlockPos(x,floor,z);
                        var sample=region.getBlockState(top.below(6));
                        if(!sample.is(Blocks.STONE) && region.getFluidState(top).isEmpty()) {
                            var host=net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(sample.getBlock());
                            if(depth(entry.id(),host)>0) {
                                int target=horizon(entry.id(),host,floor,y);
                                var rock=region.getBlockState(top.atY(target));
                                y=destination(normal,local,rock,y,target);
                                include=y!=Integer.MIN_VALUE;
                            }
                        }
                    }
                }
                if(!include) return;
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
