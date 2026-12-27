package dev.xpotato.mc.ferment;

import java.util.function.Supplier;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod("principia_ferment")
public final class FermentMod {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks("principia_ferment");
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems("principia_ferment");
    public static final Supplier<CaskBlock> CASK = BLOCKS.register("cask", () -> new CaskBlock(
            BlockBehaviour.Properties.of().strength(2.5f).sound(SoundType.WOOD).pushReaction(PushReaction.BLOCK)));
    public static final Supplier<Item> YEAST = ITEMS.registerSimpleItem("yeast");
    public static final Supplier<Item> MASH = ITEMS.registerSimpleItem("molasses_mash");
    public static final Supplier<Item> BASE = ITEMS.registerSimpleItem("fermented_base");

    public FermentMod(IEventBus bus) {
        ITEMS.registerSimpleBlockItem("cask", CASK);
        BLOCKS.register(bus);
        ITEMS.register(bus);
        bus.addListener((BuildCreativeModeTabContentsEvent event) -> {
            if (event.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) event.accept(CASK.get());
            if (event.getTabKey() == CreativeModeTabs.INGREDIENTS) {
                event.accept(YEAST.get());
                event.accept(MASH.get());
                event.accept(BASE.get());
            }
        });
    }
}
