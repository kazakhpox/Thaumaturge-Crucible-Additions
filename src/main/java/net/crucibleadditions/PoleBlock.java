package net.crucibleadditions;

import com.mojang.serialization.MapCodec;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A crucible pole: a socket for one primal vis crystal, hung on an outer side wall of Thaumaturge's crucible. {@link #FACING}
 * points from the pole to the crucible. A crucible takes one red and one blue pole, on opposite walls.
 */
public final class PoleBlock extends HorizontalDirectionalBlock implements EntityBlock {
    public static final ResourceLocation CRUCIBLE = ResourceLocation.fromNamespaceAndPath("thaumaturge", "crucible");
    private static final MapCodec<PoleBlock> RED_CODEC = simpleCodec(properties -> new PoleBlock(true, properties));
    private static final MapCodec<PoleBlock> BLUE_CODEC = simpleCodec(properties -> new PoleBlock(false, properties));
    private static final VoxelShape NORTH = box(3, 2, 0, 13, 14, 5);
    private static final VoxelShape SOUTH = box(3, 2, 11, 13, 14, 16);
    private static final VoxelShape WEST = box(0, 2, 3, 5, 14, 13);
    private static final VoxelShape EAST = box(11, 2, 3, 16, 14, 13);

    public final boolean red;

    public PoleBlock(boolean red, Properties properties) {
        super(properties);
        this.red = red;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return red ? RED_CODEC : BLUE_CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    public static boolean isCrucible(BlockState state) {
        return BuiltInRegistries.BLOCK.getKey(state.getBlock()).equals(CRUCIBLE);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(FACING)) {
            case SOUTH -> SOUTH;
            case WEST -> WEST;
            case EAST -> EAST;
            default -> NORTH;
        };
    }

    /** Only on a side wall of a crucible, and only where the crucible's other pole (if any) would face it across the crucible. */
    @Override
    @Nullable
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction face = context.getClickedFace();
        Level level = context.getLevel();
        if (face.getAxis().isVertical()) {
            return null;
        }
        Direction toCrucible = face.getOpposite();
        BlockPos crucible = context.getClickedPos().relative(toCrucible);
        if (!isCrucible(level.getBlockState(crucible))) {
            if (level.isClientSide && context.getPlayer() != null) {
                context.getPlayer().displayClientMessage(Component.translatable("message.crucibleadditions.needs_crucible"), true);
            }
            return null;
        }
        String refusal = null;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockState other = level.getBlockState(crucible.relative(side));
            if (other.getBlock() instanceof PoleBlock pole && other.getValue(FACING) == side.getOpposite()) {
                if (pole.red == red) {
                    refusal = red ? "message.crucibleadditions.has_red" : "message.crucibleadditions.has_blue";
                } else if (side != face.getOpposite()) {
                    refusal = "message.crucibleadditions.opposite";
                }
            }
        }
        if (refusal != null) {
            if (level.isClientSide && context.getPlayer() != null) {
                context.getPlayer().displayClientMessage(Component.translatable(refusal), true);
            }
            return null;
        }
        return defaultBlockState().setValue(FACING, toCrucible);
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return isCrucible(level.getBlockState(pos.relative(state.getValue(FACING))));
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        if (direction == state.getValue(FACING) && !canSurvive(state, level, pos)) {
            return Blocks.AIR.defaultBlockState();
        }
        return super.updateShape(state, direction, neighbor, level, pos, neighborPos);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof PoleBlockEntity pole)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (stack.is(Invocations.WANDS) && !pole.crystal().isEmpty()) {
            if (!level.isClientSide) {
                pryOut(pole, player);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        if (!pole.crystal().isEmpty()) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (Primal.of(stack) == null) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!level.isClientSide) {
            pole.insert(stack.copyWithCount(1));
            stack.consume(1, player);
            level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_PLACE, SoundSource.BLOCKS, 1.0F, 1.2F);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    /** A wand pries out any crystal: a full one comes back whole, one already drawn on breaks as it comes out. */
    private static void pryOut(PoleBlockEntity pole, Player player) {
        Primal primal = pole.primal();
        if (pole.locked()) {
            pole.shatter();
            player.displayClientMessage(Component.translatable("message.crucibleadditions.pried_broken", primal.title()), true);
        } else {
            ItemStack crystal = pole.take();
            if (!player.getInventory().add(crystal)) {
                player.drop(crystal, false);
            }
            pole.getLevel().playSound(null, pole.getBlockPos(), SoundEvents.AMETHYST_BLOCK_HIT, SoundSource.BLOCKS, 1.0F, 1.0F);
        }
    }

    /** Empty hand: takes the crystal back while it is still full; otherwise says what the pole holds. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof PoleBlockEntity pole)) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        Primal primal = pole.primal();
        if (primal == null) {
            player.displayClientMessage(Component.translatable("message.crucibleadditions.empty"), true);
        } else if (!pole.locked() && player.getMainHandItem().isEmpty()) {
            player.setItemInHand(InteractionHand.MAIN_HAND, pole.take());
            level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_HIT, SoundSource.BLOCKS, 1.0F, 1.0F);
        } else {
            player.displayClientMessage(Component.translatable(pole.locked() ? "message.crucibleadditions.locked" : "message.crucibleadditions.full",
                    primal.title(), pole.percent()), true);
        }
        return InteractionResult.CONSUME;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof PoleBlockEntity pole && !pole.crystal().isEmpty()) {
            if (pole.locked()) {
                pole.shatter();
            } else {
                popResource(level, pos, pole.take());
            }
        }
        super.onRemove(state, level, pos, newState, moved);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new PoleBlockEntity(pos, state);
    }

    @Nullable
    @Override
    @SuppressWarnings("unchecked")
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || !red || type != CrucibleAdditions.POLE.get()) {
            return null;
        }
        return (BlockEntityTicker<T>) (BlockEntityTicker<PoleBlockEntity>) (l, pos, s, pole) -> Effects.tick(l, pos, s, pole);
    }

    /** A faint stream of the crystals' colours from the red pole to the blue one while both hold a crystal. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!red || random.nextInt(3) != 0) {
            return;
        }
        Circuit circuit = Circuit.at(level, pos.relative(state.getValue(FACING)));
        if (circuit == null || circuit.red().primal() == null || circuit.blue().primal() == null) {
            return;
        }
        Vec3 from = circuit.red().crystalPoint();
        Vec3 to = circuit.blue().crystalPoint();
        Vec3 path = from.subtract(to);
        level.addParticle(ParticleTypes.ENCHANT, to.x, to.y + 0.15, to.z, path.x, path.y + random.nextFloat() * 0.6, path.z);
    }
}
