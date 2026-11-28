package net.jmp.instrumente.organ;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import org.jetbrains.annotations.Nullable;

/**
 * Baustein der Pfeifenwand. Einzeln zeigt er ein kleines Pfeifenfeld; als Teil einer gebildeten Orgel
 * (tier > 0) zeigt er sein Stueck der grossen Fassade an Position (px, py), von links unten gezaehlt.
 * Kein Block-Entity, kein Tick.
 */
public class OrganPipesBlock extends HorizontalDirectionalBlock {
    public static final MapCodec<OrganPipesBlock> CODEC = simpleCodec(OrganPipesBlock::new);
    public static final IntegerProperty TIER = IntegerProperty.create("tier", 0, OrganTier.values().length - 1);
    public static final IntegerProperty PX = IntegerProperty.create("px", 0, OrganTier.MAX_WIDTH - 1);
    public static final IntegerProperty PY = IntegerProperty.create("py", 0, OrganTier.MAX_HEIGHT - 1);

    public OrganPipesBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH)
                .setValue(TIER, 0).setValue(PX, 0).setValue(PY, 0));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, TIER, PX, PY);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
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
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!level.isClientSide && state.getValue(TIER) > 0 && !newState.is(this)) {
            // Ein Teil der Wand ist weg: restliche Bloecke wieder einzeln darstellen
            OrganStructure.unform(level, OrganStructure.originOf(pos, state), state.getValue(FACING),
                    OrganTier.byIndex(state.getValue(TIER)));
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }
}
