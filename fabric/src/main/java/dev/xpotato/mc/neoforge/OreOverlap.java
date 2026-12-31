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

import net.fabricmc.fabric.api.biome.v1.*;
import net.minecraft.resources.ResourceKey;

public final class OreOverlap {
    private static final String NS="xpotato_core";
    private static final Properties config=new Properties();
    static {
        var path=net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("principia-ores.properties");
        if(java.nio.file.Files.exists(path)) try(var reader=java.nio.file.Files.newBufferedReader(path)){
            config.load(reader);
        }catch(java.io.IOException e){ throw new java.io.UncheckedIOException(e); }
    }
    static final Supplier<Boolean> LODES=()->Boolean.valueOf(config.getProperty("largeDeposits","true"));
    enum Mode { CORE_FIRST, EXTERNAL_FIRST, COEXIST, DISABLE_CORE }
    record Rule(String name,TagKey<Block> tag,Supplier<Mode> mode,Supplier<String> disable,
                Supplier<String> keep,Supplier<String> aliases,Supplier<Integer> percent) {}
    private static Rule rule(String name) {
        String key=name+".";
        Mode mode=Mode.valueOf(config.getProperty(key+"mode","CORE_FIRST"));
        int rate=Integer.parseInt(config.getProperty(key+"attemptPercent","100"));
        if(rate<0||rate>400) throw new IllegalArgumentException(key+"attemptPercent");
        return new Rule(name,TagKey.create(Registries.BLOCK,ResourceLocation.parse("c:ores/"+name)),()->mode,
            ()->config.getProperty(key+"disableFeatures",""),()->config.getProperty(key+"keepFeatures",""),
            ()->config.getProperty(key+"extraBlocks",""),()->rate);
    }
    static final List<Rule> RULES=MineralIndex.ALL.stream().map(e -> rule(e.id())).toList();

    static java.util.function.IntSupplier percent(String id) {
        var rule=RULES.stream().filter(r->r.name.equals(id)).findFirst().orElseThrow();
        return ()->rule.percent.get();
    }

    static void register(){
        for(var rule:RULES) for(String suffix:List.of("_base","_regional")){
            var id=XpotatoCore.id(rule.name+suffix);
            BiomeModifications.addFeature(BiomeSelectors.tag(TagKey.create(Registries.BIOME,id)),
                GenerationStep.Decoration.UNDERGROUND_ORES,ResourceKey.create(Registries.PLACED_FEATURE,id));
        }
        BiomeModifications.create(XpotatoCore.id("overlap")).add(ModificationPhase.REMOVALS,
            context->true,(selection,context)->new OreOverlap().modify(selection,context));
    }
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
                throw new IllegalArgumentException("Invalid external placed feature ID in principia-ores.properties: "+id);
            result.add(id);
        }
        return result;
    }

    void modify(BiomeSelectionContext selection,BiomeModificationContext context){
        var steps=selection.getBiome().getGenerationSettings().features();
        int index=GenerationStep.Decoration.UNDERGROUND_ORES.ordinal();
        if(steps.size()<=index) return;
        var features=steps.get(index);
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
        for(String id:removals) context.getGenerationSettings().removeFeature(
            GenerationStep.Decoration.UNDERGROUND_ORES,ResourceKey.create(Registries.PLACED_FEATURE,ResourceLocation.parse(id)));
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
            throw new IllegalArgumentException("Conflicting feature lists for "+rule.name+" in principia-ores.properties");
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
