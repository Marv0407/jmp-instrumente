package net.jmp.instrumente.organ;

import com.mojang.serialization.MapCodec;
import immersive_melodies.item.InstrumentItem;
import net.jmp.instrumente.ModBlocks;
import net.jmp.instrumente.client.OrganPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * Spieltisch der Orgel. Steht vor der untersten Reihe einer Pfeifenwand und bildet daraus die Orgel.
 * <ul>
 *     <li>Mit einem spielenden Instrument anklicken: Orgel uebernimmt Melodie, Spuren und Takt.</li>
 *     <li>Leere Hand: Pause oder weiter.</li>
 *     <li>Schleichen und leere Hand: Stopp und Pfeifenwand neu erkennen.</li>
 * </ul>
 */
public class OrganConsoleBlock extends BaseEntityBlock {
    public static final MapCodec<OrganConsoleBlock> CODEC = simpleCodec(OrganConsoleBlock::new);
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;

    public static final EnumProperty<ConsoleShift> SHIFT = EnumProperty.create("shift", ConsoleShift.class);

    private static final VoxelShape SHAPE = Shapes.or(box(0, 0, 0, 16, 9, 16), box(0, 9, 8, 16, 16, 16));
    /** [2D-Wert der Richtung][Versatz] */
    private static final VoxelShape[][] SHAPES = new VoxelShape[4][3];

    static {
        for (ConsoleShift shift : ConsoleShift.values()) {
            // Modell ist fuer NORTH gebaut; rechts vom Betrachter ist dort -x
            double dx = shift == ConsoleShift.RIGHT ? -0.5 : shift == ConsoleShift.LEFT ? 0.5 : 0.0;
            VoxelShape north = SHAPE.move(dx, 0, 0);
            VoxelShape east = rotateShape(north);
            VoxelShape south = rotateShape(east);
            VoxelShape west = rotateShape(south);
            int i = shift.ordinal();
            SHAPES[Direction.NORTH.get2DDataValue()][i] = north;
            SHAPES[Direction.EAST.get2DDataValue()][i] = east;
            SHAPES[Direction.SOUTH.get2DDataValue()][i] = south;
            SHAPES[Direction.WEST.get2DDataValue()][i] = west;
        }
    }

    public OrganConsoleBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(SHIFT, ConsoleShift.NONE));
    }

    /** Dreht eine Form um 90 Grad im Uhrzeigersinn (von oben gesehen). */
    private static VoxelShape rotateShape(VoxelShape shape) {
        VoxelShape[] acc = {Shapes.empty()};
        shape.forAllBoxes((x1, y1, z1, x2, y2, z2) ->
                acc[0] = Shapes.or(acc[0], Shapes.box(1 - z2, y1, x1, 1 - z1, y2, x2)));
        return acc[0];
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, SHIFT);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        // Tasten zeigen zum Spieler, die Pfeifenwand steht dahinter
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[state.getValue(FACING).get2DDataValue()][state.getValue(SHIFT).ordinal()];
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new OrganConsoleBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        // Nur auf dem Client: dort werden die Noten erzeugt. Der Server tickt die Orgel nicht.
        return level.isClientSide ? createTickerHelper(type, ModBlocks.ORGAN_CONSOLE_BE.get(), OrganPlayer::tick) : null;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof OrganConsoleBlockEntity console) {
            Component msg = tryForm(level, pos, console, false);
            if (placer instanceof Player player && msg != null) {
                player.displayClientMessage(msg, true);
            }
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!level.isClientSide && !newState.is(this) && level.getBlockEntity(pos) instanceof OrganConsoleBlockEntity console
                && console.isFormed()) {
            OrganStructure.unform(level, console.getOrigin(), console.facing(), console.getTier());
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    /**
     * Erkennt die Wand hinter dem Spieltisch und bildet sie.
     *
     * @return Meldung fuer den Spieler (Erfolg oder Grund), null wenn sich nichts geaendert hat und quiet gesetzt ist
     */
    @Nullable
    private static Component tryForm(Level level, BlockPos pos, OrganConsoleBlockEntity console, boolean quiet) {
        Direction facing = console.facing();
        OrganStructure.Scan scan = OrganStructure.scan(level, pos, facing);
        if (!scan.valid()) {
            if (console.isFormed()) {
                OrganStructure.unform(level, console.getOrigin(), facing, console.getTier());
            }
            console.setStructure(null, OrganTier.NONE);
            setShift(level, pos, ConsoleShift.NONE);
            return scan.error();
        }
        setShift(level, pos, OrganStructure.consoleShift(pos, scan.origin(), facing, scan.tier()));
        boolean same = console.isFormed() && scan.origin().equals(console.getOrigin()) && scan.tier() == console.getTier();
        if (!same) {
            OrganStructure.form(level, scan.origin(), facing, scan.tier());
            console.setStructure(scan.origin(), scan.tier());
        }
        if (same && quiet) {
            return null;
        }
        return Component.translatable("message.jmp_instrumente.organ.formed", scan.tier().width, scan.tier().height);
    }

    static void setShift(Level level, BlockPos pos, ConsoleShift shift) {
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof OrganConsoleBlock && state.getValue(SHIFT) != shift) {
            level.setBlock(pos, state.setValue(SHIFT, shift), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(stack.getItem() instanceof InstrumentItem instrument)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof OrganConsoleBlockEntity console) {
            if (!console.isFormed()) {
                Component msg = tryForm(level, pos, console, true);
                if (!console.isFormed()) {
                    player.displayClientMessage(msg, true);
                    return ItemInteractionResult.sidedSuccess(false);
                }
            }
            var playback = InstrumentItem.getPlayback(stack);
            if (playback.isPresent()) {
                console.start(playback.get().melody(), playback.get().startTime(), instrument.getEnabledTracks(stack));
                player.displayClientMessage(Component.translatable("message.jmp_instrumente.organ.takeover"), true);
            } else {
                player.displayClientMessage(Component.translatable("message.jmp_instrumente.organ.need_playing"), true);
            }
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.getMainHandItem().isEmpty()) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof OrganConsoleBlockEntity console) {
            if (player.isShiftKeyDown()) {
                // Stopp und Wand neu erkennen (z. B. nach Vergroessern)
                boolean hadMelody = console.hasMelody();
                console.stop();
                Component msg = tryForm(level, pos, console, false);
                player.displayClientMessage(hadMelody && console.isFormed()
                        ? Component.translatable("message.jmp_instrumente.organ.stopped").append(" ").append(msg)
                        : msg, true);
            } else if (!console.isFormed()) {
                player.displayClientMessage(tryForm(level, pos, console, false), true);
            } else if (!console.hasMelody()) {
                player.displayClientMessage(Component.translatable("message.jmp_instrumente.organ.empty"), true);
            } else {
                boolean playing = console.togglePause(level.getGameTime());
                player.displayClientMessage(Component.translatable(playing
                        ? "message.jmp_instrumente.organ.resumed" : "message.jmp_instrumente.organ.paused"), true);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
