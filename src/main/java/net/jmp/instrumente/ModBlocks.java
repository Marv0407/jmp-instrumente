package net.jmp.instrumente;

import net.jmp.instrumente.organ.ChurchOrganBlock;
import net.jmp.instrumente.organ.ChurchOrganBlockEntity;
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

    public static final DeferredHolder<Block, ChurchOrganBlock> CHURCH_ORGAN = BLOCKS.register("church_organ",
            () -> new ChurchOrganBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.WOOD)
                    .strength(2.5f)
                    .sound(SoundType.WOOD)
                    .noOcclusion()
                    .pushReaction(PushReaction.BLOCK)));

    public static final DeferredHolder<Item, BlockItem> CHURCH_ORGAN_ITEM = ITEMS.register("church_organ",
            () -> new BlockItem(CHURCH_ORGAN.get(), new Item.Properties().stacksTo(1)) {
                @Override
                public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
                    tooltip.add(Component.translatable("block.jmp_instrumente.church_organ.tip1").withStyle(ChatFormatting.GRAY));
                    tooltip.add(Component.translatable("block.jmp_instrumente.church_organ.tip2").withStyle(ChatFormatting.GRAY));
                }
            });

    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ChurchOrganBlockEntity>> CHURCH_ORGAN_BE =
            BLOCK_ENTITIES.register("church_organ",
                    () -> BlockEntityType.Builder.of(ChurchOrganBlockEntity::new, CHURCH_ORGAN.get()).build(null));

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
            event.accept(CHURCH_ORGAN_ITEM.get());
        }
    }
}
