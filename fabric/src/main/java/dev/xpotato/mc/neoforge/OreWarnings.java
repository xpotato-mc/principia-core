package dev.xpotato.mc.neoforge;

import java.util.*;
import net.minecraft.commands.Commands;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;

/** Registry evidence only. This never infers demand from a mod ID or edits other mods. */
final class OreWarnings {
    private static final Map<String,Set<String>> placements=new HashMap<>();
    private static final Map<String,Set<String>> registrations=new HashMap<>();
    private static final Map<String,Integer> rates=new LinkedHashMap<>();

    static void placement(String ore,String id) {
        placements.computeIfAbsent(ore,k->new TreeSet<>()).add(id);
    }
    private static void add(Set<String> found, ResourceLocation id) {
        if (!id.getNamespace().equals("minecraft") && !id.getNamespace().equals("xpotato_core"))
            found.add(id.toString());
    }
    private static void scan(String ore,Set<String> aliases) {
        Set<String> found=new TreeSet<>();
        var blocks=BuiltInRegistries.BLOCK;
        var items=BuiltInRegistries.ITEM;
        for (var b:blocks.getTagOrEmpty(TagKey.create(Registries.BLOCK,ResourceLocation.parse("c:ores/"+ore))))
            add(found,blocks.getKey(b.value()));
        for (String alias:aliases) {
            var id=ResourceLocation.parse(alias);
            if (blocks.containsKey(id)) add(found,id);
        }
        for (String path:List.of("ores/","raw_materials/")) {
            for (var i:items.getTagOrEmpty(TagKey.create(Registries.ITEM,ResourceLocation.parse("c:"+path+ore))))
                add(found,items.getKey(i.value()));
        }
        registrations.put(ore,found);
    }

    static boolean registered(String ore,String id) { return registrations.getOrDefault(ore,Set.of()).contains(id); }

    static boolean risky(String ore,int percent) {
        return percent==0 && (!registrations.getOrDefault(ore,Set.of()).isEmpty()
                || !placements.getOrDefault(ore,Set.of()).isEmpty());
    }

    private static String summary(Map<String,Set<String>> data,String ore) {
        var ids=data.getOrDefault(ore,Set.of());
        if (ids.isEmpty()) return "-";
        return String.join(", ",ids.stream().limit(6).toList())+(ids.size()>6?" … ("+ids.size()+")":"");
    }

    private static Component warning(String ore) {
        return Component.translatable("ore.xpotato_core.zero",ore,summary(registrations,ore),
                summary(placements,ore)).withStyle(net.minecraft.ChatFormatting.YELLOW);
    }

    private static boolean admin(ServerPlayer p) {
        return p.hasPermissions(2) || p.serverLevel().getServer().isSingleplayerOwner(p.getGameProfile());
    }

    private static void refresh(MinecraftServer server,boolean notify) {
        for (var rule:OreOverlap.RULES) {
            String ore=rule.name();
            int value=rule.percent().get();
            scan(ore,OreOverlap.ids(rule.aliases().get()));
            Integer old=rates.put(ore,value);
            if (!risky(ore,value) || (old!=null && old==0)) continue;
            com.mojang.logging.LogUtils.getLogger().warn(
                    "[Principia ores] {} set to 0%. External registrations [{}], placements [{}]. Check principia-ores.properties before exploring.",
                    ore,summary(registrations,ore),summary(placements,ore));
            if (notify) for (var p:server.getPlayerList().getPlayers())
                if (admin(p)) p.sendSystemMessage(warning(ore));
        }
    }

    static void register() {
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STARTED.register(server->refresh(server,false));
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPED.register(server->{
            placements.clear(); registrations.clear(); rates.clear();
        });
        net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents.JOIN.register((handler,sender,server)->{
            var p=handler.player;
            if(admin(p)) rates.forEach((ore,value)->{ if (risky(ore,value)) p.sendSystemMessage(warning(ore)); });
        });
        net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback.EVENT.register((dispatcher,c,e)->dispatcher.register(
                Commands.literal("xpore").requires(s->s.hasPermission(2) ||
                        s.getEntity() instanceof ServerPlayer p && admin(p)).executes(ctx->{
                    rates.forEach((ore,value)->ctx.getSource().sendSuccess(()->risky(ore,value)
                            ? warning(ore) : Component.translatable("ore.xpotato_core.audit",ore,value,
                                    summary(registrations,ore),summary(placements,ore)),false));
                    return rates.size();
                })));
    }
}
