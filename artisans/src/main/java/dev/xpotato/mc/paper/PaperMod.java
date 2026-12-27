package dev.xpotato.mc.paper;

import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.network.chat.Component;
import dev.xpotato.mc.neoforge.StackBinding;
import dev.xpotato.mc.domain.Binding;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod("xpotato_paper")
public final class PaperMod {
    private static final String ID = "xpotato_paper";
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ID);
    private static final DeferredRegister<BlockEntityType<?>> TYPES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ID);
    public static final Supplier<PressBlock> PRESS = BLOCKS.register("press", () -> new PressBlock(
            BlockBehaviour.Properties.of().strength(2f).sound(SoundType.WOOD).pushReaction(PushReaction.BLOCK)));
    public static final Supplier<Item> CANE_JUICE = ITEMS.register("cane_juice", () -> new Item(new Item.Properties()));
    public static final Supplier<Item> BAGASSE = ITEMS.register("bagasse", () -> new Item(new Item.Properties()));
    public static final Supplier<Item> MOLASSES = ITEMS.register("molasses", () -> new Item(new Item.Properties()));
    public static final Supplier<Item> BRUSH = ITEMS.register("writing_brush",
            () -> new WritingBrush(new Item.Properties().durability(64)));
    public static final Supplier<Item> INK = ITEMS.register("ink", () -> new Item(new Item.Properties()));
    public static final Supplier<Item> FIELD_NOTE = ITEMS.register("field_note", () -> new Item(new Item.Properties()));
    public static final Supplier<VatBlock> VAT = BLOCKS.register("vat", () -> new VatBlock(
            BlockBehaviour.Properties.of().strength(2f).sound(SoundType.WOOD).noOcclusion().pushReaction(PushReaction.BLOCK)));
    public static final Supplier<BlockEntityType<Vat>> TYPE = TYPES.register("vat",
            () -> BlockEntityType.Builder.of(Vat::new, VAT.get()).build(null));

    public static final Supplier<HandMill> MILL=BLOCKS.register("hand_mill",()->new HandMill(
            BlockBehaviour.Properties.of().strength(2f).sound(SoundType.STONE).pushReaction(PushReaction.BLOCK)));
    public static final Supplier<WaterWheel> WHEEL=BLOCKS.register("water_wheel",()->new WaterWheel(
            BlockBehaviour.Properties.of().strength(2f).sound(SoundType.WOOD).noOcclusion().pushReaction(PushReaction.BLOCK)));
    public static final Supplier<Windmill> WINDMILL=BLOCKS.register("windmill",()->new Windmill(
            BlockBehaviour.Properties.of().strength(2f).sound(SoundType.WOOD).noOcclusion().pushReaction(PushReaction.BLOCK)));
    public static final Supplier<BlockEntityType<WindRotor>> ROTOR=TYPES.register("windmill",
            ()->BlockEntityType.Builder.of(WindRotor::new,WINDMILL.get()).build(null));
    public static final Supplier<Item> WHITE_RICE=ITEMS.registerSimpleItem("white_rice");
    public static final Supplier<Item> BRAN=ITEMS.registerSimpleItem("bran_and_husks");
    public static final Supplier<Item> TOASTED_RICE=ITEMS.register("toasted_rice",()->new Item(
            new Item.Properties().food(new net.minecraft.world.food.FoodProperties.Builder()
                    .nutrition(2).saturationModifier(.3f).build())));

    public PaperMod(IEventBus bus) {
        NeoForge.EVENT_BUS.addListener(PaperMod::tooltip);
        NeoForge.EVENT_BUS.addListener(PaperMod::protectBatch);
        ITEMS.registerSimpleBlockItem("vat", VAT);
        ITEMS.registerSimpleBlockItem("press", PRESS);
        ITEMS.registerSimpleBlockItem("hand_mill",MILL);
        ITEMS.registerSimpleBlockItem("water_wheel",WHEEL);
        ITEMS.registerSimpleBlockItem("windmill",WINDMILL);
        BLOCKS.register(bus);
        ITEMS.register(bus);
        TYPES.register(bus);
    }

    private static void protectBatch(net.neoforged.neoforge.event.level.BlockEvent.BreakEvent event) {
        if (event.getState().is(VAT.get()) && event.getLevel().getBlockEntity(event.getPos()) instanceof Vat vat
                && vat.unreadable()) {
            event.setCanceled(true);
            event.getPlayer().displayClientMessage(Component.translatable("vat.xpotato_paper.invalid"), true);
        }
    }

    /** Provisional gameplay score, -1 for an unrecognized or modified stack. */
    public static int inkScore(ItemStack stack) {
        if (!stack.is(Items.PAPER) || !(StackBinding.resolve(stack) instanceof Binding.Exact grade)) return -1;
        return switch (grade.spec()) {
            case Binding.WASHED_PAPER -> 3;
            case "mat:paper_plain" -> 0;
            default -> -1;
        };
    }

    private static void tooltip(ItemTooltipEvent event) {
        var stack = event.getItemStack();
        if (stack.is(WINDMILL.get().asItem()))
            event.getToolTip().add(Component.translatable("mill.xpotato_paper.windmill"));
        if (stack.is(WHEEL.get().asItem()))
            event.getToolTip().add(Component.translatable("mill.xpotato_paper.wheel"));
        if (stack.is(VAT.get().asItem()))
            event.getToolTip().add(Component.translatable("vat.xpotato_paper.help"));
        if (stack.is(PRESS.get().asItem()) || stack.is(CANE_JUICE.get()))
            event.getToolTip().add(Component.translatable("press.xpotato_paper.help"));
        if (stack.is(BAGASSE.get()))
            event.getToolTip().add(Component.translatable("press.xpotato_paper.pulp"));
        if (stack.is(BRUSH.get()) || stack.is(INK.get()))
            event.getToolTip().add(Component.translatable("writing.xpotato_paper.help"));
        int score = inkScore(stack);
        if (score >= 0) {
            if (score == 3) event.getToolTip().add(Component.translatable("vat.xpotato_paper.washed"));
            event.getToolTip().add(Component.translatable("vat.xpotato_paper.ink", score));
        }
    }
}
