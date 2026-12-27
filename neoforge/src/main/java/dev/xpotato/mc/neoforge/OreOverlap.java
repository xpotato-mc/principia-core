package dev.xpotato.mc.neoforge;

import com.mojang.serialization.JsonOps;
import com.mojang.serialization.MapCodec;
import java.util.*;
import java.util.function.Supplier;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.configurations.OreConfiguration;
import net.minecraft.world.level.levelgen.placement.*;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.world.BiomeModifier;
import net.neoforged.neoforge.common.world.ModifiableBiomeInfo;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** World startup only. Each decoded modifier owns its cache for the lifetime of the registry. */
public final class OreOverlap implements BiomeModifier {
    private static final String NS="xpotato_core";
    private static final DeferredRegister<MapCodec<? extends BiomeModifier>> TYPES =
            DeferredRegister.create(NeoForgeRegistries.Keys.BIOME_MODIFIER_SERIALIZERS,NS);
    private static final Supplier<MapCodec<OreOverlap>> CODEC =
            TYPES.register("ore_overlap",()->MapCodec.unit(OreOverlap::new));
    private static final ModConfigSpec.Builder CONFIG=new ModConfigSpec.Builder();
    enum Mode { CORE_FIRST, EXTERNAL_FIRST, COEXIST, DISABLE_CORE }
    private record Rule(String name,TagKey<Block> tag,ModConfigSpec.EnumValue<Mode> mode,
                        ModConfigSpec.ConfigValue<String> disable, ModConfigSpec.ConfigValue<String> keep,
                        ModConfigSpec.ConfigValue<String> aliases, ModConfigSpec.IntValue percent) {}

    private static Rule rule(String name) {
        CONFIG.push(name);
        var mode=CONFIG.comment("Applied when opening a world. Restart after editing.").defineEnum("mode",Mode.CORE_FIRST);
        var disable=CONFIG.comment("Comma-separated external placed feature IDs to suppress where Core generates this ore.")
                .define("disableFeatures","");
        var keep=CONFIG.comment("Comma-separated external placed feature IDs to protect from automatic removal.")
                .define("keepFeatures","");
        var aliases=CONFIG.comment("Extra external ore block IDs when the common ore tag is missing.")
                .define("extraBlocks","");
        var percent=CONFIG.comment("Core placement attempts in percent. 100 = standard, 200 = double. Use DISABLE_CORE for zero.").defineInRange("attemptPercent",100,10,400);
        CONFIG.pop();
        return new Rule(name,TagKey.create(Registries.BLOCK,ResourceLocation.parse("c:ores/"+name)),mode,disable,keep,aliases,percent);
    }
    private static final List<Rule> RULES=List.of(rule("tin"),rule("phosphate"),rule("lead"));

    static java.util.function.IntSupplier percent(String id) {
        var rule=RULES.stream().filter(r->r.name.equals(id)).findFirst().orElseThrow();
        return ()->rule.percent.get();
    }

    static void register(IEventBus bus, ModContainer container) {
        TYPES.register(bus);
        OreAttempts.register(bus);
        container.registerConfig(ModConfig.Type.COMMON,CONFIG.build(),"principia-ores.toml");
    }

    @Override public MapCodec<? extends BiomeModifier> codec() { return CODEC.get(); }

    record Target(String id, Set<Block> blocks, String height, int attempts100, int size) {}
    private final Map<PlacedFeature,Optional<Target>> cache=new IdentityHashMap<>();
    private final Set<String> reported=new HashSet<>();

    private static Optional<Target> inspect(String id, PlacedFeature placed) {
        var feature=placed.feature().value();
        if (feature.feature()!=Feature.ORE || !(feature.config() instanceof OreConfiguration ore)
                || ore.targetStates.isEmpty()) return Optional.empty();
        Set<Block> blocks=new HashSet<>();
        for (var target:ore.targetStates) blocks.add(target.state.getBlock());
        String height="";
        int attempts100=-1;
        boolean simple=true;
        for (var m:placed.placement()) {
            if (m instanceof OreAttempts own) {
                if (attempts100!=-1) simple=false;
                attempts100=own.base*own.percent();
            } else if (m instanceof CountPlacement) {
                if (attempts100!=-1) simple=false;
                var count=PlacementModifier.CODEC.encodeStart(JsonOps.INSTANCE,m).result()
                        .map(v->v.getAsJsonObject().get("count")).orElse(null);
                if (count!=null && count.isJsonPrimitive()) attempts100=100*count.getAsInt();
                else simple=false;
            } else if (m instanceof HeightRangePlacement) {
                if (!height.isEmpty()) return Optional.empty();
                height=PlacementModifier.CODEC.encodeStart(JsonOps.INSTANCE,m).result().map(Object::toString).orElse("");
            } else if (!(m instanceof InSquarePlacement || m instanceof BiomeFilter)) simple=false;
        }
        return Optional.of(new Target(id,Set.copyOf(blocks),height,simple ? attempts100 : -1,ore.size));
    }

    private static Set<String> ids(String csv) {
        Set<String> result=new HashSet<>();
        if (!csv.isBlank()) for (String value:csv.split(",",-1)) {
            String id=value.trim();
            if (!id.contains(":") || ResourceLocation.tryParse(id)==null || id.startsWith("minecraft:") || id.startsWith(NS+":"))
                throw new IllegalArgumentException("Invalid external placed feature ID in principia-ores.toml: "+id);
            result.add(id);
        }
        return result;
    }

    @Override public void modify(Holder<Biome> biome, Phase phase, ModifiableBiomeInfo.BiomeInfo.Builder builder) {
        if (phase!=Phase.AFTER_EVERYTHING) return;
        var features=builder.getGenerationSettings().getFeatures(GenerationStep.Decoration.UNDERGROUND_ORES);
        Map<String,Target> placed=new LinkedHashMap<>();
        for (var holder:features) {
            var key=holder.unwrapKey().orElse(null);
            if (key==null || key.location().getNamespace().equals("minecraft")) continue;
            String id=key.location().toString();
            cache.computeIfAbsent(holder.value(),p->inspect(id,p)).ifPresent(t->placed.put(id,t));
        }
        for (var rule:RULES) {
            var remove=resolve(rule.name,placed,rule.mode.get(),ids(rule.disable.get()),ids(rule.keep.get()),ids(rule.aliases.get()));
            if (!remove.isEmpty()) features.removeIf(h->h.unwrapKey().map(k->remove.contains(k.location().toString())).orElse(false));
        }
    }

    private void report(String action,String ore,String id) {
        String message="[Principia ores] "+ore+" "+action+" "+id;
        if (reported.add(message)) com.mojang.logging.LogUtils.getLogger().info(message);
    }

    Set<String> resolve(String resource,Map<String,Target> placed,Mode mode,Set<String> disable,
                                Set<String> keep,Set<String> aliases) {
        var rule=RULES.stream().filter(r->r.name.equals(resource)).findFirst().orElseThrow();
        if (!Collections.disjoint(disable,keep))
            throw new IllegalArgumentException("Conflicting feature lists for "+rule.name+" in principia-ores.toml");
        String base=NS+":"+rule.name+"_base", regional=NS+":"+rule.name+"_regional";
        Target own=placed.getOrDefault(base,placed.get(regional));
        if (own==null || mode==Mode.COEXIST) return Set.of();
        Set<String> core=Set.of(base,regional);
        if (mode==Mode.DISABLE_CORE) return core;
        Set<String> remove=new HashSet<>();
        boolean external=false;
        for (Target candidate:placed.values()) {
            String id=candidate.id;
            if (id.startsWith(NS+":")) continue;
            boolean any=false, all=true;
            for (Block b:candidate.blocks) {
                boolean matches=own.blocks.contains(b) || b.defaultBlockState().is(rule.tag)
                        || aliases.contains(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(b).toString());
                any|=matches;
                all&=matches;
            }
            if (!all) {
                if (any || disable.contains(id)) report("preserved-mixed-or-unknown",rule.name,id);
                continue;
            }
            if (disable.contains(id)) {
                remove.add(id);
                report("manual-disable",rule.name,id);
                continue;
            }
            boolean comparable=!own.height.isEmpty() && own.height.equals(candidate.height);
            if (comparable && mode==Mode.EXTERNAL_FIRST) {
                external=true;
                report("prefer-external",rule.name,id);
            } else if (comparable && own.blocks.equals(candidate.blocks) && !keep.contains(id)
                    && candidate.attempts100>0 && candidate.attempts100<=own.attempts100
                    && candidate.size<=own.size) {
                remove.add(id);
                report("auto-disable",rule.name,id);
            } else report("review",rule.name,id+" attempts*100="+candidate.attempts100+" size="+candidate.size);
        }
        if (external) remove.addAll(core);
        return remove;
    }
}
