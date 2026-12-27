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

    public CultivationMod(IEventBus bus) {
        ITEMS.registerSimpleBlockItem("cane_cutting", CUTTING);
        BLOCKS.register(bus);
        ITEMS.register(bus);
        bus.addListener((BuildCreativeModeTabContentsEvent event) -> {
            if (event.getTabKey() == CreativeModeTabs.NATURAL_BLOCKS) event.accept(CUTTING.get().asItem());
        });
        NeoForge.EVENT_BUS.addListener((ItemTooltipEvent event) -> {
            if (event.getItemStack().is(CUTTING.get().asItem()))
                event.getToolTip().add(Component.translatable("cultivation.cane.plant"));
        });
    }
}
