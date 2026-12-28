package dev.xpotato.mc.neoforge;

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
    static final ModConfigSpec.BooleanValue LODES=CONFIG.comment(
            "Combine rich-band bonuses into larger deposits in compatible Strata rocks. Restart after editing.")
            .define("largeDeposits",true);
    enum Mode { CORE_FIRST, EXTERNAL_FIRST, COEXIST, DISABLE_CORE }
    record Rule(String name,TagKey<Block> tag,ModConfigSpec.EnumValue<Mode> mode,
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
        var percent=CONFIG.comment("Core placement attempts in percent. 100 = standard, 200 = double. Zero also disables recognized external placements.").defineInRange("attemptPercent",100,0,400);
        CONFIG.pop();
        return new Rule(name,TagKey.create(Registries.BLOCK,ResourceLocation.parse("c:ores/"+name)),mode,disable,keep,aliases,percent);
    }
    static final List<Rule> RULES=MineralIndex.ALL.stream().map(e -> rule(e.id())).toList();

    static java.util.function.IntSupplier percent(String id) {
        var rule=RULES.stream().filter(r->r.name.equals(id)).findFirst().orElseThrow();
        return ()->rule.percent.get();
    }

    static void register(IEventBus bus, ModContainer container) {
        TYPES.register(bus);
        OreAttempts.register(bus);
        DepositFeature.register(bus);
        OreWarnings.register(bus);
        container.registerConfig(ModConfig.Type.COMMON,CONFIG.build(),"principia-ores.toml");
    }

    @Override public MapCodec<? extends BiomeModifier> codec() { return CODEC.get(); }

    record Target(String id, Set<Block> blocks) {}
    private final Map<PlacedFeature,Optional<Target>> cache=new IdentityHashMap<>();
    private final Set<String> reported=new HashSet<>();

    private static Optional<Target> inspect(String id, PlacedFeature placed) {
        var feature=placed.feature().value();
        if ((!(feature.feature() instanceof DepositFeature) && feature.feature()!=Feature.ORE && feature.feature()!=Feature.SCATTERED_ORE) || !(feature.config() instanceof OreConfiguration ore)
                || ore.targetStates.isEmpty()) return Optional.empty();
        Set<Block> blocks=new HashSet<>();
        for (var target:ore.targetStates) blocks.add(target.state.getBlock());
        return Optional.of(new Target(id,Set.copyOf(blocks)));
    }

    static Set<String> ids(String csv) {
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
            for (var modifier:holder.value().placement()) if (modifier instanceof OreAttempts attempts) attempts.freeze();
            cache.computeIfAbsent(holder.value(),p->inspect(id,p)).ifPresent(t->placed.put(id,t));
        }
        var external=placed.values().stream().filter(t -> !t.id.startsWith(NS+":")).toList();
        Set<String> removals=new HashSet<>();
        for (var rule:RULES) {
            var extra=ids(rule.aliases.get());
            for (var target:external) {
                if (target.blocks.stream().anyMatch(b->b.defaultBlockState().is(rule.tag)
                        || extra.contains(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(b).toString())))
                    OreWarnings.placement(rule.name,target.id);
            }
            var remove=resolve(rule,placed,external,rule.percent.get(),rule.mode.get(),ids(rule.disable.get()),ids(rule.keep.get()),extra);
            removals.addAll(remove);
        }
        if (!removals.isEmpty()) features.removeIf(h->h.unwrapKey().map(k->removals.contains(k.location().toString())).orElse(false));
    }

    private void report(String action,String ore,String id) {
        String message="[Principia ores] "+ore+" "+action+" "+id;
        if (reported.add(message)) com.mojang.logging.LogUtils.getLogger().info(message);
    }

    Set<String> resolve(String resource,Map<String,Target> placed,int percent,Mode mode,Set<String> disable,
                                Set<String> keep,Set<String> aliases) {
        var rule=RULES.stream().filter(r->r.name.equals(resource)).findFirst().orElseThrow();
        return resolve(rule,placed,placed.values(),percent,mode,disable,keep,aliases);
    }

    private Set<String> resolve(Rule rule,Map<String,Target> placed,Collection<Target> candidates,int percent,
                                Mode mode,Set<String> disable,Set<String> keep,Set<String> aliases) {
        if (!Collections.disjoint(disable,keep))
            throw new IllegalArgumentException("Conflicting feature lists for "+rule.name+" in principia-ores.toml");
        String base=NS+":"+rule.name+"_base", regional=NS+":"+rule.name+"_regional";
        Target own=placed.getOrDefault(base,placed.get(regional));
        boolean off=percent==0;
        if (!off && (own==null || mode==Mode.COEXIST)) return Set.of();
        Set<String> core=Set.of(base,regional);
        if (!off && mode==Mode.DISABLE_CORE) return core;
        Set<String> remove=new HashSet<>();
        boolean external=false;
        for (Target candidate:candidates) {
            String id=candidate.id;
            if (id.startsWith(NS+":")) continue;
            boolean any=false, all=true;
            for (Block b:candidate.blocks) {
                boolean matches=(own!=null && own.blocks.contains(b)) || b.defaultBlockState().is(rule.tag)
                        || aliases.contains(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(b).toString());
                any|=matches;
                all&=matches;
            }
            if (!all) {
                if (any || disable.contains(id)) report("preserved-mixed-or-unknown",rule.name,id);
                continue;
            }
            // Frequency, elevation and native block IDs belong to the selected provider.
            // A higher attempt count from another mod must not create a second source.
            if (off || disable.contains(id) || (mode==Mode.CORE_FIRST && !keep.contains(id))) {
                remove.add(id);
                report(off ? "zero" : disable.contains(id) ? "manual-disable" : "auto-disable",rule.name,id);
            } else {
                external=true;
                report(mode==Mode.EXTERNAL_FIRST ? "prefer-external" : "protected",rule.name,id);
            }
        }
        if (off || (external && mode==Mode.EXTERNAL_FIRST)) remove.addAll(core);
        return remove;
    }
}
