package net.crucibleadditions;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * A focus's crystal and its charge. A crystal goes in at {@link #MAX_CHARGE}; once any charge is spent it is fused to the focus
 * ({@link #locked()}) and crumbles at zero. The anode focus also keeps the crucible's Victus soup, in servings.
 */
public final class FocusBlockEntity extends BlockEntity {
    public static final int MAX_CHARGE = 1000;

    private ItemStack crystal = ItemStack.EMPTY;
    private int charge;
    private int soup;
    private long potentiaUntil;

    public FocusBlockEntity(BlockPos pos, BlockState state) {
        super(CrucibleAdditions.FOCUS.get(), pos, state);
    }

    public ItemStack crystal() {
        return crystal;
    }

    @Nullable
    public Primal primal() {
        return Primal.of(crystal);
    }

    public int charge() {
        return crystal.isEmpty() ? 0 : charge;
    }

    public int percent() {
        return (charge() * 100 + MAX_CHARGE - 1) / MAX_CHARGE;
    }

    public boolean locked() {
        return !crystal.isEmpty() && charge < MAX_CHARGE;
    }

    public boolean isAnode() {
        return FocusBlock.isAnode(getBlockState());
    }

    public int soup() {
        return soup;
    }

    public void setSoup(int servings) {
        soup = Math.max(0, servings);
        sync();
    }

    /** Game time until which Potentia burns in the crucible (kept on the anode). */
    public long potentiaUntil() {
        return potentiaUntil;
    }

    public void setPotentiaUntil(long time) {
        potentiaUntil = time;
        setChanged();
    }

    void insert(ItemStack one) {
        crystal = one;
        charge = MAX_CHARGE;
        sync();
    }

    ItemStack take() {
        ItemStack out = crystal;
        crystal = ItemStack.EMPTY;
        charge = 0;
        sync();
        return out;
    }

    /** Spends up to {@code amount} charge; the crystal crumbles when none is left. */
    void drain(int amount) {
        if (crystal.isEmpty() || amount <= 0) {
            return;
        }
        int before = percent();
        charge -= amount;
        if (charge <= 0) {
            shatter();
        } else {
            setChanged();
            if (percent() != before || charge + amount == MAX_CHARGE) {
                sync();
            }
        }
    }

    /** Destroys the crystal, with a crunch and its shards. */
    void shatter() {
        if (crystal.isEmpty()) {
            return;
        }
        if (level instanceof ServerLevel server) {
            Vec3 at = crystalPoint();
            server.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, crystal), at.x, at.y, at.z, 12, 0.08, 0.08, 0.08, 0.05);
            server.playSound(null, getBlockPos(), SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.BLOCKS, 0.8F, 1.3F);
        }
        crystal = ItemStack.EMPTY;
        charge = 0;
        sync();
    }

    /** Where the crystal sits: in the socket, a little out from the crucible wall. */
    public Vec3 crystalPoint() {
        var facing = getBlockState().getValue(FocusBlock.FACING);
        return Vec3.atCenterOf(getBlockPos()).add(facing.getStepX() * 0.28, 0.0, facing.getStepZ() * 0.28);
    }

    private void sync() {
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(getBlockPos(), getBlockState(), getBlockState(), 3);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        // Always written, even at zero: the client ignores an empty update tag, so an emptied pole would keep showing its crystal.
        if (!crystal.isEmpty()) {
            tag.put("crystal", crystal.save(registries));
        }
        tag.putInt("charge", crystal.isEmpty() ? 0 : charge);
        tag.putInt("soup", soup);
        if (potentiaUntil > 0) {
            tag.putLong("potentia_until", potentiaUntil);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        crystal = tag.contains("crystal") ? ItemStack.parseOptional(registries, tag.getCompound("crystal")) : ItemStack.EMPTY;
        charge = tag.getInt("charge");
        soup = tag.getInt("soup");
        potentiaUntil = tag.getLong("potentia_until");
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
