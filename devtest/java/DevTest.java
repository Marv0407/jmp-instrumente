package net.jmp.instrumente.devtest;

import immersive_melodies.item.InstrumentItem;
import net.jmp.instrumente.JmpInstrumente;
import net.jmp.instrumente.ModBlocks;
import net.jmp.instrumente.organ.ConsoleShift;
import net.jmp.instrumente.organ.OrganConsoleBlock;
import net.jmp.instrumente.organ.OrganConsoleBlockEntity;
import net.jmp.instrumente.organ.OrganPipesBlock;
import net.jmp.instrumente.organ.OrganStructure;
import net.jmp.instrumente.organ.OrganTier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.loot.LootTable;
import net.neoforged.neoforge.gametest.GameTestHolder;

import java.util.ArrayList;
import java.util.List;

/** Lokale GameTests (devtest/run.sh test), nicht Teil der Mod. */
@GameTestHolder(JmpInstrumente.MOD_ID)
public class DevTest {
    private static ResourceLocation rl(String path) {
        return ResourceLocation.fromNamespaceAndPath(JmpInstrumente.MOD_ID, path);
    }

    private static void done(GameTestHelper helper, String name, List<String> fehler) {
        System.out.println("JMPTEST " + name + " fehler=" + fehler);
        if (fehler.isEmpty()) helper.succeed();
        else helper.fail(String.join(", ", fehler));
    }

    @GameTest(template = "big")
    public static void registrierung(GameTestHelper helper) {
        List<String> fehler = new ArrayList<>();
        var server = helper.getLevel().getServer();
        for (var inst : JmpInstrumente.INSTRUMENTS) {
            if (!(BuiltInRegistries.ITEM.get(rl(inst.name())) instanceof InstrumentItem)) fehler.add("item " + inst.name());
            if (server.getRecipeManager().byKey(rl(inst.name())).isEmpty()) fehler.add("rezept " + inst.name());
        }
        for (String b : List.of("organ_pipes", "organ_console")) {
            if (server.getRecipeManager().byKey(rl(b)).isEmpty()) fehler.add("rezept " + b);
            if (server.reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, rl("blocks/" + b)))
                    == LootTable.EMPTY) fehler.add("loot " + b);
        }
        if (!ModBlocks.ORGAN_PIPES.get().defaultBlockState().is(BlockTags.MINEABLE_WITH_AXE)) fehler.add("axt-tag");
        if (server.getAdvancements().get(rl("recipes/instruments")) == null) fehler.add("advancement");
        done(helper, "registrierung", fehler);
    }

    /** Baut eine Wand W x H (Front nach Norden) mit Spieltisch davor bei x = consoleX, liefert Konsolen-Position. */
    private static BlockPos build(GameTestHelper helper, int w, int h, int consoleX) {
        for (int x = 0; x < w; x++) {
            for (int y = 1; y <= h; y++) {
                helper.setBlock(new BlockPos(x, y, 2), ModBlocks.ORGAN_PIPES.get());
            }
        }
        BlockPos console = new BlockPos(consoleX, 1, 1);
        helper.setBlock(console, ModBlocks.ORGAN_CONSOLE.get().defaultBlockState()
                .setValue(OrganConsoleBlock.FACING, Direction.NORTH));
        return console;
    }

    private static void clear(GameTestHelper helper) {
        for (int x = 0; x < 12; x++) {
            for (int y = 1; y < 15; y++) {
                for (int z = 0; z < 4; z++) {
                    helper.setBlock(new BlockPos(x, y, z), Blocks.AIR);
                }
            }
        }
    }

    private static Player emptyPlayer(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        return player;
    }

    @GameTest(template = "big", timeoutTicks = 200)
    public static void groessen(GameTestHelper helper) {
        List<String> fehler = new ArrayList<>();
        for (OrganTier tier : OrganTier.values()) {
            if (tier == OrganTier.NONE) continue;
            clear(helper);
            BlockPos consoleRel = build(helper, tier.width, tier.height, tier.width / 2);
            helper.useBlock(consoleRel, emptyPlayer(helper));
            var console = (OrganConsoleBlockEntity) helper.getBlockEntity(consoleRel);
            if (!console.isFormed() || console.getTier() != tier) {
                fehler.add("nicht gebildet " + tier);
                continue;
            }
            // Ursprung: links aus Sicht des Spielers vor der Nordfront = Osten = groesstes x
            BlockPos expectOrigin = helper.absolutePos(new BlockPos(tier.width - 1, 1, 2));
            if (!expectOrigin.equals(console.getOrigin())) fehler.add("ursprung " + tier);
            for (int x = 0; x < tier.width; x++) {
                for (int y = 0; y < tier.height; y++) {
                    var p = OrganStructure.cell(console.getOrigin(), Direction.NORTH, x, y);
                    var s = helper.getLevel().getBlockState(p);
                    if (!s.is(ModBlocks.ORGAN_PIPES.get()) || s.getValue(OrganPipesBlock.TIER) != tier.ordinal()
                            || s.getValue(OrganPipesBlock.PX) != x || s.getValue(OrganPipesBlock.PY) != y
                            || s.getValue(OrganPipesBlock.FACING) != Direction.NORTH) {
                        fehler.add("zelle " + tier + " " + x + "," + y);
                    }
                }
            }
            // Spalte des Spieltischs von links = W-1-x; bei x = W/2 und gerader Breite ist das W/2-1 -> RIGHT
            ConsoleShift expect = tier.width % 2 == 0 ? ConsoleShift.RIGHT : ConsoleShift.NONE;
            if (helper.getBlockState(consoleRel).getValue(OrganConsoleBlock.SHIFT) != expect) fehler.add("versatz " + tier);
            // Ein Block weg: Rest wird wieder einzeln, Spieltisch wieder gerade
            helper.setBlock(new BlockPos(0, tier.height, 2), Blocks.AIR);
            var s = helper.getBlockState(new BlockPos(0, 1, 2));
            if (s.getValue(OrganPipesBlock.TIER) != 0) fehler.add("nicht aufgeloest " + tier);
            if (console.isFormed()) fehler.add("konsole noch gebildet " + tier);
            if (helper.getBlockState(consoleRel).getValue(OrganConsoleBlock.SHIFT) != ConsoleShift.NONE) fehler.add("versatz bleibt " + tier);
        }
        // Spieltisch an der anderen mittleren Spalte (4x4): LEFT; am Rand: kein Versatz
        clear(helper);
        BlockPos c = build(helper, 4, 4, 1);
        helper.useBlock(c, emptyPlayer(helper));
        if (helper.getBlockState(c).getValue(OrganConsoleBlock.SHIFT) != ConsoleShift.LEFT) fehler.add("versatz links");
        clear(helper);
        c = build(helper, 4, 4, 0);
        helper.useBlock(c, emptyPlayer(helper));
        if (helper.getBlockState(c).getValue(OrganConsoleBlock.SHIFT) != ConsoleShift.NONE) fehler.add("versatz rand");
        // ungueltige Groesse 3x3 und Loch in der Wand
        clear(helper);
        c = build(helper, 3, 3, 1);
        helper.useBlock(c, emptyPlayer(helper));
        if (((OrganConsoleBlockEntity) helper.getBlockEntity(c)).isFormed()) fehler.add("3x3 gebildet");
        clear(helper);
        c = build(helper, 4, 4, 1);
        helper.setBlock(new BlockPos(2, 3, 2), Blocks.AIR);
        helper.useBlock(c, emptyPlayer(helper));
        if (((OrganConsoleBlockEntity) helper.getBlockEntity(c)).isFormed()) fehler.add("loch gebildet");
        // Spieltisch nicht vor unterster Reihe
        clear(helper);
        build(helper, 2, 2, 0);
        helper.setBlock(new BlockPos(0, 1, 1), Blocks.STONE);
        helper.setBlock(new BlockPos(0, 2, 1), ModBlocks.ORGAN_CONSOLE.get().defaultBlockState()
                .setValue(OrganConsoleBlock.FACING, Direction.NORTH));
        helper.useBlock(new BlockPos(0, 2, 1), emptyPlayer(helper));
        if (((OrganConsoleBlockEntity) helper.getBlockEntity(new BlockPos(0, 2, 1))).isFormed()) fehler.add("nicht unten gebildet");
        // Vergroessern: 2x2 -> 4x4 nach Schleichen-Klick
        clear(helper);
        c = build(helper, 2, 2, 0);
        helper.useBlock(c, emptyPlayer(helper));
        build(helper, 4, 4, 0);
        Player sneak = emptyPlayer(helper);
        sneak.setShiftKeyDown(true);
        helper.useBlock(c, sneak);
        if (((OrganConsoleBlockEntity) helper.getBlockEntity(c)).getTier() != OrganTier.T4X4) fehler.add("vergroessern");
        // Spieltisch abbauen loest die Wand
        helper.setBlock(c, Blocks.AIR);
        if (helper.getBlockState(new BlockPos(1, 1, 2)).getValue(OrganPipesBlock.TIER) != 0) fehler.add("abbau spieltisch");
        done(helper, "groessen", fehler);
    }

    @GameTest(template = "big")
    public static void spielen(GameTestHelper helper) {
        List<String> fehler = new ArrayList<>();
        BlockPos c = build(helper, 2, 2, 0);
        var console = (OrganConsoleBlockEntity) helper.getBlockEntity(c);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack stack = new ItemStack(BuiltInRegistries.ITEM.get(rl("organ")));
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        helper.useBlock(c, player);  // nicht spielend: Wand wird gebildet, aber keine Melodie
        if (!console.isFormed()) fehler.add("bilden per instrument");
        if (console.hasMelody()) fehler.add("ohne melodie gestartet");
        var melody = ResourceLocation.fromNamespaceAndPath("immersive_melodies", "all_my_fellas");
        ((InstrumentItem) stack.getItem()).play(stack, melody, 1234L, player);
        helper.useBlock(c, player);
        if (!console.isPlaying() || !melody.equals(console.getMelody()) || console.getStartTime() != 1234L) fehler.add("uebernahme");
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        helper.useBlock(c, player);
        if (console.isPlaying()) fehler.add("pause");
        helper.useBlock(c, player);
        if (!console.isPlaying()) fehler.add("weiter");
        player.setShiftKeyDown(true);
        helper.useBlock(c, player);
        if (console.hasMelody()) fehler.add("stopp");
        if (!console.isFormed()) fehler.add("nach stopp nicht gebildet");
        console.start(melody, 99L, List.of(0, 2));
        var tag = console.saveWithoutMetadata(helper.getLevel().registryAccess());
        var copy = new OrganConsoleBlockEntity(console.getBlockPos(), console.getBlockState());
        copy.loadWithComponents(tag, helper.getLevel().registryAccess());
        if (!melody.equals(copy.getMelody()) || copy.getStartTime() != 99L || !copy.getTracks().equals(List.of(0, 2))
                || copy.getTier() != OrganTier.T2X2 || !console.getOrigin().equals(copy.getOrigin()))
            fehler.add("nbt");
        done(helper, "spielen", fehler);
    }
}
