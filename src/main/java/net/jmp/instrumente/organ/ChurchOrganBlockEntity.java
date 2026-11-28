package net.jmp.instrumente.organ;

import net.jmp.instrumente.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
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
 * Speichert nur, welche Melodie seit wann laeuft. Abgespielt wird ausschliesslich auf den Clients
 * (siehe client.OrganPlayer), auf dem Server tickt nichts.
 */
public class ChurchOrganBlockEntity extends BlockEntity {
    @Nullable
    private ResourceLocation melody;
    private long startTime;
    private boolean playing;
    private long pausedTime;
    private List<Integer> tracks = new ArrayList<>();

    /** Nur Client: Abspielzustand, verwaltet von client.OrganPlayer. */
    @Nullable
    public Object clientState;

    public ChurchOrganBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.CHURCH_ORGAN_BE.get(), pos, state);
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
