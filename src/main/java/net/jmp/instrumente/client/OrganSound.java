package net.jmp.instrumente.client;

import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;

/**
 * Ein Orgelton an fester Position. Klingt nach length ms mit einer kurzen Blende aus
 * (wie die NoteSoundInstance von Immersive Melodies, nur ohne Entity).
 */
final class OrganSound extends AbstractTickableSoundInstance {
    private final long length;
    private final long fallOff;
    private final float baseVolume;
    private long age;
    private volatile boolean cancelled;

    OrganSound(SoundEvent sound, double x, double y, double z, float volume, float pitch, long length, long sustain) {
        super(sound, SoundSource.RECORDS, RandomSource.create(1));
        this.x = x;
        this.y = y;
        this.z = z;
        this.baseVolume = volume;
        this.volume = volume;
        this.pitch = pitch;
        this.length = length + sustain;
        this.fallOff = Math.max(50, sustain);
    }

    void cancel() {
        cancelled = true;
    }

    @Override
    public void tick() {
        age += 50;
        if (cancelled || age >= length) {
            stop();
        }
    }

    @Override
    public float getVolume() {
        float f = Math.min(1.0f, ((float) (length - age)) / fallOff);
        return Math.max(0.0f, baseVolume * f);
    }
}
