package net.jmp.instrumente.organ;

import net.jmp.instrumente.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Spieltisch: speichert, welche Pfeifenwand dazugehoert und welche Melodie seit wann laeuft.
 * Abgespielt wird ausschliesslich auf den Clients (siehe client.OrganPlayer), auf dem Server tickt nichts.
 */
public class OrganConsoleBlockEntity extends BlockEntity {
    @Nullable
    private ResourceLocation melody;
    private long startTime;
    private boolean playing;
    private long pausedTime;
    private List<Integer> tracks = new ArrayList<>();
    @Nullable
    private BlockPos origin;
    private OrganTier tier = OrganTier.NONE;

    /** Nur Client: Abspielzustand, verwaltet von client.OrganPlayer. */
    @Nullable
    public Object clientState;

    public OrganConsoleBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.ORGAN_CONSOLE_BE.get(), pos, state);
    }

    public Direction facing() {
        return getBlockState().getValue(OrganConsoleBlock.FACING);
    }

    @Nullable
    public ResourceLocation getMelody() {
        return melody;
    }

    public long getStartTime() {
        return startTime;
    }

    public boolean isPlaying() {
        return playing && melody != null;
    }

    public List<Integer> getTracks() {
        return tracks;
    }

    public boolean hasMelody() {
        return melody != null;
    }

    @Nullable
    public BlockPos getOrigin() {
        return origin;
    }

    public OrganTier getTier() {
        return tier;
    }

    /** true, wenn die zugehoerige Pfeifenwand noch gebildet ist. */
    public boolean isFormed() {
        return level != null && OrganStructure.isFormed(level, origin, facing(), tier);
    }

    public void setStructure(@Nullable BlockPos origin, OrganTier tier) {
        this.origin = origin;
        this.tier = tier;
        sync();
    }

    public void start(ResourceLocation melody, long startTime, List<Integer> tracks) {
        this.melody = melody;
        this.startTime = startTime;
        this.tracks = new ArrayList<>(tracks);
        this.playing = true;
        this.pausedTime = 0;
        sync();
    }

    /**
     * @return true, wenn die Orgel danach spielt
     */
    public boolean togglePause(long gameTime) {
        if (melody == null) {
            return false;
        }
        if (playing) {
            playing = false;
            pausedTime = gameTime;
        } else {
            startTime += Math.max(0, gameTime - pausedTime);
            playing = true;
        }
        sync();
        return playing;
    }

    public void stop() {
        melody = null;
        playing = false;
        tracks = new ArrayList<>();
        sync();
    }

    private void sync() {
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (melody != null) {
            tag.putString("Melody", melody.toString());
        }
        tag.putLong("StartTime", startTime);
        tag.putBoolean("Playing", playing);
        tag.putLong("PausedTime", pausedTime);
        tag.put("Tracks", new IntArrayTag(tracks));
        if (origin != null) {
            tag.put("Origin", NbtUtils.writeBlockPos(origin));
        }
        tag.putInt("Tier", tier.ordinal());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        melody = tag.contains("Melody") ? ResourceLocation.tryParse(tag.getString("Melody")) : null;
        startTime = tag.getLong("StartTime");
        playing = tag.getBoolean("Playing");
        pausedTime = tag.getLong("PausedTime");
        tracks = new ArrayList<>();
        for (int t : tag.getIntArray("Tracks")) {
            tracks.add(t);
        }
        origin = NbtUtils.readBlockPos(tag, "Origin").orElse(null);
        tier = OrganTier.byIndex(tag.getInt("Tier"));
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
