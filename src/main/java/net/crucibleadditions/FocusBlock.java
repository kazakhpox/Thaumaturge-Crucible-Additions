package net.crucibleadditions;

import com.mojang.serialization.MapCodec;

import org.jetbrains.annotations.Nullable;

import java.util.function.BiConsumer;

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
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A crucible focus: a socket for one primal vis crystal, hung on an outer side wall of Thaumaturge's crucible. {@link #FACING}
 * points from the focus to the crucible. A crucible takes two, on opposite walls: the first one hung becomes the anode (red),
 * the one across from it the cathode (blue).
 */
public final class FocusBlock extends HorizontalDirectionalBlock implements EntityBlock {
    public static final ResourceLocation CRUCIBLE = ResourceLocation.fromNamespaceAndPath("thaumaturge", "crucible");
    private static final MapCodec<FocusBlock> CODEC = simpleCodec(FocusBlock::new);
    public static final EnumProperty<Polarity> POLARITY = EnumProperty.create("polarity", Polarity.class);
    private static final VoxelShape NORTH = box(2, 1, 0, 14, 15, 5);
    private static final VoxelShape SOUTH = box(2, 1, 11, 14, 15, 16);
    private static final VoxelShape WEST = box(0, 1, 2, 5, 15, 14);
    private static final VoxelShape EAST = box(11, 1, 2, 16, 15, 14);

    public enum Polarity implements StringRepresentable {
        ANODE,
        CATHODE;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    public FocusBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(POLARITY, Polarity.ANODE));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, POLARITY);
    }

    public static boolean isAnode(BlockState state) {
        return state.getBlock() instanceof FocusBlock && state.getValue(POLARITY) == Polarity.ANODE;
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

    /**
     * Only on a side wall of a crucible, and only across the crucible from its other focus, if it has one. A focus takes the
     * polarity the crucible still lacks: anode first.
     */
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
        int foci = 0;
        Polarity polarity = Polarity.ANODE;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockState other = level.getBlockState(crucible.relative(side));
            if (other.getBlock() instanceof FocusBlock && other.getValue(FACING) == side.getOpposite()) {
                foci++;
                polarity = other.getValue(POLARITY) == Polarity.ANODE ? Polarity.CATHODE : Polarity.ANODE;
                if (side != face.getOpposite()) {
                    refusal = "message.crucibleadditions.opposite";
                }
            }
        }
        if (foci >= 2) {
            refusal = "message.crucibleadditions.has_both";
        }
        if (refusal != null) {
            if (level.isClientSide && context.getPlayer() != null) {
                context.getPlayer().displayClientMessage(Component.translatable(refusal), true);
            }
            return null;
        }
        return defaultBlockState().setValue(FACING, toCrucible).setValue(POLARITY, polarity);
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
        if (!(level.getBlockEntity(pos) instanceof FocusBlockEntity pole)) {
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
    private static void pryOut(FocusBlockEntity pole, Player player) {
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

    /**
     * Shows a focus's status to the player who clicked it, two lines over the hotbar: set by the client
     * ({@code FocusStatusHud}), a no-op on a dedicated server.
     */
    public static BiConsumer<Component, Component> status = (line, hint) -> {
    };

    /** Empty hand: takes the crystal back while it is still full; otherwise says what the focus holds and how to get it out. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof FocusBlockEntity pole)) {
            return InteractionResult.PASS;
        }
        Primal primal = pole.primal();
        boolean takes = primal != null && !pole.locked() && player.getMainHandItem().isEmpty();
        if (level.isClientSide) {
            if (primal == null) {
                status.accept(Component.translatable("message.crucibleadditions.empty"),
                        Component.translatable("message.crucibleadditions.empty.hint"));
            } else if (!takes) {
                String key = pole.locked() ? "message.crucibleadditions.locked" : "message.crucibleadditions.full";
                status.accept(Component.translatable(key, primal.title(), pole.percent()), Component.translatable(key + ".hint"));
            }
            return InteractionResult.SUCCESS;
        }
        if (takes) {
            player.setItemInHand(InteractionHand.MAIN_HAND, pole.take());
            level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_HIT, SoundSource.BLOCKS, 1.0F, 1.0F);
        }
        return InteractionResult.CONSUME;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof FocusBlockEntity pole && !pole.crystal().isEmpty()) {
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
        return new FocusBlockEntity(pos, state);
    }

    @Nullable
    @Override
    @SuppressWarnings("unchecked")
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || state.getValue(POLARITY) != Polarity.ANODE || type != CrucibleAdditions.FOCUS.get()) {
            return null;
        }
        return (BlockEntityTicker<T>) (BlockEntityTicker<FocusBlockEntity>) (l, pos, s, pole) -> Effects.tick(l, pos, s, pole);
    }

    /** A faint stream of the crystals' colours from the anode focus to the cathode while both hold a crystal. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (state.getValue(POLARITY) != Polarity.ANODE || random.nextInt(3) != 0) {
            return;
        }
        Circuit circuit = Circuit.at(level, pos.relative(state.getValue(FACING)));
        if (circuit == null || circuit.anode().primal() == null || circuit.cathode().primal() == null) {
            return;
        }
        Vec3 from = circuit.anode().crystalPoint();
        Vec3 to = circuit.cathode().crystalPoint();
        Vec3 path = from.subtract(to);
        level.addParticle(ParticleTypes.ENCHANT, to.x, to.y + 0.15, to.z, path.x, path.y + random.nextFloat() * 0.6, path.z);
    }
}
