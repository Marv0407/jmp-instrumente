package net.jmp.instrumente.organ;

import net.jmp.instrumente.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * Erkennt, bildet und loest die Pfeifenwand hinter einem Spieltisch.
 * <p>
 * Koordinaten: Die Fassade schaut in Richtung {@code facing} (zum Spieler am Spieltisch).
 * px zaehlt von links nach rechts, wie es der Spieler vor der Orgel sieht, py von unten nach oben.
 */
public final class OrganStructure {
    private OrganStructure() {
    }

    /** Rechts aus Sicht des Betrachters, der auf eine Fassade mit Blickrichtung facing schaut. */
    public static Direction right(Direction facing) {
        return facing.getOpposite().getClockWise();
    }

    public static BlockPos originOf(BlockPos pos, BlockState pipes) {
        Direction facing = pipes.getValue(OrganPipesBlock.FACING);
        return pos.relative(right(facing), -pipes.getValue(OrganPipesBlock.PX))
                .below(pipes.getValue(OrganPipesBlock.PY));
    }

    public static BlockPos cell(BlockPos origin, Direction facing, int x, int y) {
        return origin.relative(right(facing), x).above(y);
    }

    /** Mitte der Fassadenvorderseite (fuer Klang und Partikel). */
    public static double[] center(BlockPos origin, Direction facing, OrganTier tier) {
        Direction r = right(facing);
        double x = origin.getX() + 0.5 + r.getStepX() * (tier.width - 1) / 2.0 + facing.getStepX() * 0.5;
        double z = origin.getZ() + 0.5 + r.getStepZ() * (tier.width - 1) / 2.0 + facing.getStepZ() * 0.5;
        double y = origin.getY() + tier.height / 2.0;
        return new double[]{x, y, z};
    }

    private static boolean isPipes(Level level, BlockPos pos) {
        return level.getBlockState(pos).is(ModBlocks.ORGAN_PIPES.get());
    }

    /** Ergebnis einer Erkennung: entweder eine gueltige Wand oder eine Meldung. */
    public record Scan(@Nullable BlockPos origin, OrganTier tier, @Nullable Component error) {
        public boolean valid() {
            return origin != null && tier != OrganTier.NONE;
        }
    }

    /**
     * Sucht die Pfeifenwand direkt hinter dem Spieltisch. Der Spieltisch muss vor der untersten Reihe stehen.
     */
    public static Scan scan(Level level, BlockPos consolePos, Direction facing) {
        BlockPos start = consolePos.relative(facing.getOpposite());
        if (!isPipes(level, start)) {
            return new Scan(null, OrganTier.NONE, Component.translatable("message.jmp_instrumente.organ.no_pipes"));
        }
        Direction right = right(facing);
        if (isPipes(level, start.below())) {
            return new Scan(null, OrganTier.NONE, Component.translatable("message.jmp_instrumente.organ.not_bottom"));
        }
        // unterste Reihe nach links und rechts verfolgen
        BlockPos left = start;
        int guard = 0;
        while (isPipes(level, left.relative(right.getOpposite())) && guard++ < 16) {
            left = left.relative(right.getOpposite());
        }
        int width = 1;
        while (isPipes(level, left.relative(right, width)) && width < 16) {
            width++;
        }
        int height = 1;
        while (isPipes(level, left.above(height)) && height < 16) {
            height++;
        }
        // exaktes Rechteck pruefen: alles gefuellt, darueber und daneben frei
        boolean rect = true;
        for (int x = 0; x < width && rect; x++) {
            for (int y = 0; y < height && rect; y++) {
                if (!isPipes(level, cell(left, facing, x, y))) {
                    rect = false;
                }
            }
            if (isPipes(level, cell(left, facing, x, height)) || isPipes(level, cell(left, facing, x, -1))) {
                rect = false;
            }
        }
        for (int y = 0; y < height && rect; y++) {
            if (isPipes(level, cell(left, facing, -1, y)) || isPipes(level, cell(left, facing, width, y))) {
                rect = false;
            }
        }
        if (!rect) {
            return new Scan(null, OrganTier.NONE,
                    Component.translatable("message.jmp_instrumente.organ.not_rectangle", OrganTier.sizeList()));
        }
        OrganTier tier = OrganTier.bySize(width, height);
        if (tier == null) {
            return new Scan(null, OrganTier.NONE,
                    Component.translatable("message.jmp_instrumente.organ.bad_size", width, height, OrganTier.sizeList()));
        }
        return new Scan(left, tier, null);
    }

    /** Setzt alle Bloecke der Wand auf ihr Fassadenstueck. Alte, ueberlappende Formationen werden vorher geloest. */
    public static void form(Level level, BlockPos origin, Direction facing, OrganTier tier) {
        for (int x = 0; x < tier.width; x++) {
            for (int y = 0; y < tier.height; y++) {
                BlockPos p = cell(origin, facing, x, y);
                BlockState s = level.getBlockState(p);
                if (s.is(ModBlocks.ORGAN_PIPES.get()) && s.getValue(OrganPipesBlock.TIER) > 0) {
                    BlockPos oldOrigin = originOf(p, s);
                    Direction oldFacing = s.getValue(OrganPipesBlock.FACING);
                    OrganTier oldTier = OrganTier.byIndex(s.getValue(OrganPipesBlock.TIER));
                    if (!oldOrigin.equals(origin) || oldFacing != facing || oldTier != tier) {
                        unform(level, oldOrigin, oldFacing, oldTier);
                    }
                }
            }
        }
        for (int x = 0; x < tier.width; x++) {
            for (int y = 0; y < tier.height; y++) {
                BlockPos p = cell(origin, facing, x, y);
                BlockState s = level.getBlockState(p);
                if (s.is(ModBlocks.ORGAN_PIPES.get())) {
                    level.setBlock(p, s.setValue(OrganPipesBlock.FACING, facing)
                            .setValue(OrganPipesBlock.TIER, tier.ordinal())
                            .setValue(OrganPipesBlock.PX, x)
                            .setValue(OrganPipesBlock.PY, y), Block.UPDATE_CLIENTS);
                }
            }
        }
    }

    /**
     * Versatz fuer einen Spieltisch an pos vor der Wand: Bei gerader Breite rueckt er von einer der beiden
     * mittleren Spalten einen halben Block zur Mitte.
     */
    public static ConsoleShift consoleShift(BlockPos consolePos, BlockPos origin, Direction facing, OrganTier tier) {
        if (tier.width % 2 != 0) {
            return ConsoleShift.NONE;
        }
        Direction r = right(facing);
        int col = (consolePos.getX() - origin.getX()) * r.getStepX() + (consolePos.getZ() - origin.getZ()) * r.getStepZ();
        if (col == tier.width / 2 - 1) {
            return ConsoleShift.RIGHT;
        }
        if (col == tier.width / 2) {
            return ConsoleShift.LEFT;
        }
        return ConsoleShift.NONE;
    }

    /** Loest eine Formation: alle noch passenden Bloecke werden wieder einzelne Pfeifenbloecke. */
    public static void unform(Level level, BlockPos origin, Direction facing, OrganTier tier) {
        if (tier == OrganTier.NONE) {
            return;
        }
        for (int x = 0; x < tier.width; x++) {
            for (int y = 0; y < tier.height; y++) {
                BlockPos p = cell(origin, facing, x, y);
                BlockState s = level.getBlockState(p);
                if (s.is(ModBlocks.ORGAN_PIPES.get()) && s.getValue(OrganPipesBlock.TIER) == tier.ordinal()
                        && s.getValue(OrganPipesBlock.FACING) == facing
                        && s.getValue(OrganPipesBlock.PX) == x && s.getValue(OrganPipesBlock.PY) == y) {
                    level.setBlock(p, s.setValue(OrganPipesBlock.TIER, 0).setValue(OrganPipesBlock.PX, 0)
                            .setValue(OrganPipesBlock.PY, 0), Block.UPDATE_CLIENTS);
                }
            }
            // Spieltisch vor der untersten Reihe wieder gerade stellen
            OrganConsoleBlock.setShift(level, cell(origin, facing, x, 0).relative(facing), ConsoleShift.NONE);
        }
    }

    /** Prueft, ob die gespeicherte Formation noch steht (Ursprungsblock mit passender Groesse). */
    public static boolean isFormed(Level level, @Nullable BlockPos origin, Direction facing, OrganTier tier) {
        if (origin == null || tier == OrganTier.NONE) {
            return false;
        }
        BlockState s = level.getBlockState(origin);
        return s.is(ModBlocks.ORGAN_PIPES.get()) && s.getValue(OrganPipesBlock.TIER) == tier.ordinal()
                && s.getValue(OrganPipesBlock.FACING) == facing
                && s.getValue(OrganPipesBlock.PX) == 0 && s.getValue(OrganPipesBlock.PY) == 0;
    }
}
