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
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * Kirchenorgel: uebernimmt die Melodie eines spielenden Instruments und spielt sie in Schleife.
 * Rechtsklick mit leerer Hand pausiert oder setzt fort, Schleichen und Rechtsklick stoppt.
 */
public class ChurchOrganBlock extends BaseEntityBlock {
    public static final MapCodec<ChurchOrganBlock> CODEC = simpleCodec(ChurchOrganBlock::new);
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;

    // Form fuer Blickrichtung Norden (Tasten vorne, also auf der Nordseite)
    private static final VoxelShape SHAPE_NORTH = Shapes.or(
            box(1, 0, 5, 15, 8, 16),
            box(1, 6, 1, 15, 8, 5),
            box(1, 8, 9, 15, 16, 16));
    private static final VoxelShape SHAPE_EAST = rotateShape(SHAPE_NORTH, 1);
    private static final VoxelShape SHAPE_SOUTH = rotateShape(SHAPE_NORTH, 2);
    private static final VoxelShape SHAPE_WEST = rotateShape(SHAPE_NORTH, 3);

    public ChurchOrganBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    /** Dreht eine Form im Uhrzeigersinn (von oben gesehen) um quarterTurns * 90 Grad. */
    private static VoxelShape rotateShape(VoxelShape shape, int quarterTurns) {
        VoxelShape result = shape;
        for (int i = 0; i < quarterTurns; i++) {
            VoxelShape[] acc = {Shapes.empty()};
            result.forAllBoxes((x1, y1, z1, x2, y2, z2) ->
                    acc[0] = Shapes.or(acc[0], Shapes.box(1 - z2, y1, x1, 1 - z1, y2, x2)));
            result = acc[0];
        }
        return result;
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        // Tasten zeigen zum Spieler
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
        return switch (state.getValue(FACING)) {
            case EAST -> SHAPE_EAST;
            case SOUTH -> SHAPE_SOUTH;
            case WEST -> SHAPE_WEST;
            default -> SHAPE_NORTH;
        };
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ChurchOrganBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        // Nur auf dem Client: dort werden die Noten erzeugt. Der Server tickt die Orgel nicht.
        return level.isClientSide ? createTickerHelper(type, ModBlocks.CHURCH_ORGAN_BE.get(), OrganPlayer::tick) : null;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(stack.getItem() instanceof InstrumentItem instrument)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof ChurchOrganBlockEntity organ) {
            var playback = InstrumentItem.getPlayback(stack);
            if (playback.isPresent()) {
                organ.start(playback.get().melody(), playback.get().startTime(), instrument.getEnabledTracks(stack));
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
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof ChurchOrganBlockEntity organ) {
            if (!organ.hasMelody()) {
                player.displayClientMessage(Component.translatable("message.jmp_instrumente.organ.empty"), true);
            } else if (player.isShiftKeyDown()) {
                organ.stop();
                player.displayClientMessage(Component.translatable("message.jmp_instrumente.organ.stopped"), true);
            } else {
                boolean playing = organ.togglePause(level.getGameTime());
                player.displayClientMessage(Component.translatable(playing
                        ? "message.jmp_instrumente.organ.resumed" : "message.jmp_instrumente.organ.paused"), true);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
