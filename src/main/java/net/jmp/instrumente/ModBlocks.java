package net.jmp.instrumente;

import net.jmp.instrumente.organ.OrganConsoleBlock;
import net.jmp.instrumente.organ.OrganConsoleBlockEntity;
import net.jmp.instrumente.organ.OrganPipesBlock;
import net.jmp.instrumente.organ.OrganTier;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;

public final class ModBlocks {
    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(Registries.BLOCK, JmpInstrumente.MOD_ID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, JmpInstrumente.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, JmpInstrumente.MOD_ID);

    public static final DeferredHolder<Block, OrganPipesBlock> ORGAN_PIPES = BLOCKS.register("organ_pipes",
            () -> new OrganPipesBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.WOOD)
                    .strength(2.0f)
                    .sound(SoundType.WOOD)
                    .noOcclusion()
                    .pushReaction(PushReaction.BLOCK)));

    public static final DeferredHolder<Block, OrganConsoleBlock> ORGAN_CONSOLE = BLOCKS.register("organ_console",
            () -> new OrganConsoleBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.WOOD)
                    .strength(2.5f)
                    .sound(SoundType.WOOD)
                    .noOcclusion()
                    .pushReaction(PushReaction.BLOCK)));

    public static final DeferredHolder<Item, BlockItem> ORGAN_PIPES_ITEM = ITEMS.register("organ_pipes",
            () -> new TipBlockItem(ORGAN_PIPES.get(), new Item.Properties(), "organ_pipes", 2));

    public static final DeferredHolder<Item, BlockItem> ORGAN_CONSOLE_ITEM = ITEMS.register("organ_console",
            () -> new TipBlockItem(ORGAN_CONSOLE.get(), new Item.Properties().stacksTo(16), "organ_console", 3));

    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<OrganConsoleBlockEntity>> ORGAN_CONSOLE_BE =
            BLOCK_ENTITIES.register("organ_console",
                    () -> BlockEntityType.Builder.of(OrganConsoleBlockEntity::new, ORGAN_CONSOLE.get()).build(null));

    /** Block-Item mit Tooltip-Zeilen block.jmp_instrumente.<name>.tip1 .. tipN (Zeile 1 mit Groessenliste). */
    private static final class TipBlockItem extends BlockItem {
        private final String name;
        private final int lines;

        TipBlockItem(Block block, Properties properties, String name, int lines) {
            super(block, properties);
            this.name = name;
            this.lines = lines;
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
            for (int i = 1; i <= lines; i++) {
                tooltip.add(Component.translatable("block.jmp_instrumente." + name + ".tip" + i, OrganTier.sizeList())
                        .withStyle(ChatFormatting.GRAY));
            }
        }
    }

    private static final ResourceLocation IM_TAB = ResourceLocation.fromNamespaceAndPath("immersive_melodies", "immersive_melodies");

    private ModBlocks() {
    }

    static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        modBus.addListener(ModBlocks::addToTab);
    }

    private static void addToTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey().location().equals(IM_TAB)) {
            event.accept(ORGAN_CONSOLE_ITEM.get());
            event.accept(ORGAN_PIPES_ITEM.get());
        }
    }
}
