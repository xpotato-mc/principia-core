package dev.xpotato.mc.neoforge;

import dev.xpotato.mc.domain.Binding;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;

public final class XpotatoCore implements net.fabricmc.api.ModInitializer {
    static ResourceLocation id(String path){return ResourceLocation.fromNamespaceAndPath("xpotato_core",path);}
    static void block(String path, Block base, boolean storage){
        var block=Registry.register(BuiltInRegistries.BLOCK,id(path),new Block(Block.Properties.ofFullCopy(base)));
        var item=Registry.register(BuiltInRegistries.ITEM,id(path),new BlockItem(block,new Item.Properties()));
        ItemGroupEvents.modifyEntriesEvent(storage?CreativeModeTabs.BUILDING_BLOCKS:CreativeModeTabs.NATURAL_BLOCKS).register(g->g.accept(item));
    }
    public void onInitialize(){
        Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE,id("material_spec_v1"),MaterialComponents.SPEC.get());
        Registry.register(BuiltInRegistries.FEATURE,id("deposit"),new DepositFeature());
        Registry.register(BuiltInRegistries.PLACEMENT_MODIFIER_TYPE,id("ore_attempts"),OreAttempts.TYPE);
        for(var entry:MineralIndex.ALL){
            var name=entry.id();
            block("raw_"+name+"_block",Blocks.RAW_IRON_BLOCK,true);
            block(name+"_ore",Blocks.IRON_ORE,false);
            block("deepslate_"+name+"_ore",Blocks.DEEPSLATE_IRON_ORE,false);
            var raw=Registry.register(BuiltInRegistries.ITEM,id("raw_"+name),new Item(new Item.Properties()));
            ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.INGREDIENTS).register(g->g.accept(raw));
        }
        OreOverlap.register();
        OreWarnings.register();
        MetalRecipes.register();
        CommandRegistrationCallback.EVENT.register((dispatcher,context,selection)->register(dispatcher));
    }
    private static void register(com.mojang.brigadier.CommandDispatcher<net.minecraft.commands.CommandSourceStack> dispatcher) {
        if(net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("principia_insight")) {
            var root = Commands.literal("insight");
            MetalCommands.add(root);
            dispatcher.register(root);
        }
        dispatcher.register(Commands.literal("xpmaterial").executes(ctx -> {
            var source = ctx.getSource();
            if (!(source.getEntity() instanceof ServerPlayer player)) {
                source.sendFailure(Component.translatable("permissions.requires.player"));
                return 0;
            }
            var result = StackBinding.resolve(player.getMainHandItem());
            String message = switch (result) {
                case Binding.Exact exact -> "spec = " + exact.spec();
                case Binding.Candidate candidate -> "candidate = " + candidate.material();
                case Binding.Status status -> status.name();
            };
            source.sendSuccess(() -> Component.literal(message), false);
            return result instanceof Binding.Exact ? 1 : 0;
        }));
    }
}
