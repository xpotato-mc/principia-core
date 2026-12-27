package dev.xpotato.mc.cultivation;

import java.util.function.Supplier;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod(CultivationMod.ID)
public final class CultivationMod {
    public static final String ID = "principia_cultivation";
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ID);
    public static final Supplier<CaneCutting> CUTTING = BLOCKS.register("cane_cutting", () -> new CaneCutting(
            BlockBehaviour.Properties.of().mapColor(MapColor.PLANT).noCollission().noOcclusion()
                    .sound(SoundType.GRASS).instabreak().randomTicks().pushReaction(PushReaction.DESTROY)));

    public static final Supplier<DwarfAppleTree> APPLE_TREE = BLOCKS.register("dwarf_apple_tree", () -> new DwarfAppleTree(
            BlockBehaviour.Properties.of().mapColor(MapColor.PLANT).noCollission().noOcclusion()
                    .sound(SoundType.GRASS).strength(.4f).randomTicks().pushReaction(PushReaction.BLOCK)));
    public static final Supplier<net.minecraft.world.item.Item> COMPOST = ITEMS.registerSimpleItem("compost");
    public static final Supplier<PaddySoil> FIELD = BLOCKS.register("paddy_soil", () -> new PaddySoil(
            BlockBehaviour.Properties.of().mapColor(MapColor.DIRT).sound(SoundType.MUD).strength(.6f)));
    public static final Supplier<RicePlant> PADDY = BLOCKS.register("paddy", () -> new RicePlant(
            BlockBehaviour.Properties.of().mapColor(MapColor.PLANT).noCollission().noOcclusion()
                    .sound(SoundType.CROP).instabreak().randomTicks().pushReaction(PushReaction.DESTROY)));

    public CultivationMod(IEventBus bus) {
        ITEMS.registerSimpleBlockItem("cane_cutting", CUTTING);
        ITEMS.registerSimpleBlockItem("paddy_soil",FIELD);
        ITEMS.registerSimpleBlockItem("paddy",PADDY);
        ITEMS.registerSimpleBlockItem("dwarf_apple_tree",APPLE_TREE);
        BLOCKS.register(bus);
        ITEMS.register(bus);
        bus.addListener((BuildCreativeModeTabContentsEvent event) -> {
            if (event.getTabKey() == CreativeModeTabs.NATURAL_BLOCKS) {
                event.accept(CUTTING.get().asItem());
                event.accept(FIELD.get().asItem());
                event.accept(COMPOST.get());
                event.accept(PADDY.get().asItem());
                event.accept(APPLE_TREE.get().asItem());
            }
        });
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.village.VillagerTradesEvent event) -> {
            if (event.getType()==net.minecraft.world.entity.npc.VillagerProfession.FARMER)
                event.getTrades().get(1).add((trader,random) -> new net.minecraft.world.item.trading.MerchantOffer(
                        new net.minecraft.world.item.trading.ItemCost(net.minecraft.world.item.Items.EMERALD,1),
                        new net.minecraft.world.item.ItemStack(PADDY.get(),4),8,1,.05f));
        });
        NeoForge.EVENT_BUS.addListener((ItemTooltipEvent event) -> {
            if (event.getItemStack().is(PADDY.get().asItem()) || event.getItemStack().is(FIELD.get().asItem()))
                event.getToolTip().add(Component.translatable("cultivation.rice.plant"));
            if (event.getItemStack().is(COMPOST.get()) || event.getItemStack().is(FIELD.get().asItem()))
                event.getToolTip().add(Component.translatable("cultivation.compost.help"));
            if (event.getItemStack().is(APPLE_TREE.get().asItem()))
                event.getToolTip().add(Component.translatable("cultivation.apple.plant"));
            if (event.getItemStack().is(CUTTING.get().asItem()))
                event.getToolTip().add(Component.translatable("cultivation.cane.plant"));
        });
    }
}
