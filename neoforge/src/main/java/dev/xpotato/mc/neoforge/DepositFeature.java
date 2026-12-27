package dev.xpotato.mc.neoforge;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.OreConfiguration;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Each position already passed the placement's biome filter, including border fragments. */
final class DepositFeature extends Feature<OreConfiguration> {
    private static final DeferredRegister<Feature<?>> FEATURES =
            DeferredRegister.create(Registries.FEATURE,"xpotato_core");
    static void register(IEventBus bus) {
        FEATURES.register("deposit",DepositFeature::new);
        FEATURES.register(bus);
    }
    private DepositFeature() { super(OreConfiguration.CODEC); }
    @Override public boolean place(FeaturePlaceContext<OreConfiguration> ctx) {
        var level=ctx.level();
        var pos=ctx.origin();
        if (level.isOutsideBuildHeight(pos) || !level.ensureCanWrite(pos)) return false;
        var rock=level.getBlockState(pos);
        for (var target:ctx.config().targetStates) {
            if (target.target.test(rock,ctx.random())) return level.setBlock(pos,target.state,2);
        }
        return false;
    }
}
