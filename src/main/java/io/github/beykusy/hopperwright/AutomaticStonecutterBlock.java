package io.github.beykusy.hopperwright;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.phys.BlockHitResult;

public final class AutomaticStonecutterBlock extends BaseEntityBlock {
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;

    public AutomaticStonecutterBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(POWERED, false));
    }
    @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new AutomaticStonecutterEntity(pos, state);
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(POWERED);
    }

    @Override protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean moved) {
        if (!oldState.is(this) && level instanceof ServerLevel && level.hasNeighborSignal(pos)) {
            level.setBlock(pos, state.setValue(POWERED, true), Block.UPDATE_CLIENTS);
        }
    }

    @Override protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighbor,
                                               Orientation orientation, boolean moved) {
        if (!(level instanceof ServerLevel serverLevel) || !level.getBlockState(pos).is(this)) return;
        BlockState current = level.getBlockState(pos);
        if (!(level.getBlockEntity(pos) instanceof AutomaticStonecutterEntity machine)) return;
        boolean baselineOnly = machine.consumeSignalBaseline();
        boolean signal = level.hasNeighborSignal(pos);
        if (signal == current.getValue(POWERED)) {
            if (baselineOnly && signal) machine.scheduleContinuous();
            return;
        }
        // Set the latch before updating inventory; callbacks cannot process this edge twice.
        if (level.setBlock(pos, current.setValue(POWERED, signal), Block.UPDATE_CLIENTS) && signal) {
            if (machine.isContinuous()) machine.scheduleContinuous();
            else if (!baselineOnly) machine.processOne(serverLevel);
        }
    }

    @Override protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!(level.getBlockEntity(pos) instanceof AutomaticStonecutterEntity machine)) return;
        if (machine.consumeSignalBaseline()) {
            boolean signal = level.hasNeighborSignal(pos);
            if (state.getValue(POWERED) != signal) {
                level.setBlock(pos, state.setValue(POWERED, signal), Block.UPDATE_CLIENTS);
            }
            if (signal) machine.scheduleContinuous();
            return;
        }
        machine.runContinuous(level);
    }

    @Override protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level,
                                                    BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.isEmpty()) return InteractionResult.TRY_WITH_EMPTY_HAND;
        if (!player.mayBuild() || player.isSpectator()) return InteractionResult.PASS;
        if (level instanceof ServerLevel serverLevel
            && level.getBlockEntity(pos) instanceof AutomaticStonecutterEntity machine) {
            if (hit.getDirection() != Direction.UP) {
                player.sendOverlayMessage(machine.selectSample(serverLevel, stack));
            } else {
                int inserted = machine.loadFromHand(stack, player.getAbilities().instabuild);
                player.sendOverlayMessage(inserted == 0 ? machine.status(serverLevel)
                    : Component.translatable("message.hopperwright.loaded", inserted));
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                                          Player player, BlockHitResult hit) {
        if (!player.mayBuild() || player.isSpectator()) return InteractionResult.PASS;
        if (level instanceof ServerLevel serverLevel
            && level.getBlockEntity(pos) instanceof AutomaticStonecutterEntity machine) {
            if (!player.isShiftKeyDown()) {
                player.openMenu(new SimpleMenuProvider(
                    (id, inventory, owner) -> new StonecutterControlMenu(id, inventory, machine, serverLevel),
                    Component.translatable("block.hopperwright.automatic_stonecutter")));
            } else if (hit.getDirection() == Direction.DOWN) {
                machine.unloadSlot(player, AutomaticStonecutterEntity.INPUT);
                player.sendOverlayMessage(machine.status(serverLevel));
            } else {
                player.sendOverlayMessage(machine.cycleRecipe(serverLevel));
            }
        }
        return InteractionResult.SUCCESS;
    }
}
