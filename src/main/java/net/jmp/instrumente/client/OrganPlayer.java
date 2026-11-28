package net.jmp.instrumente.client;

import immersive_melodies.resources.ClientMelodyManager;
import immersive_melodies.resources.Melody;
import immersive_melodies.resources.Note;
import net.jmp.instrumente.JmpInstrumente;
import net.jmp.instrumente.organ.ChurchOrganBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Spielt die Melodie einer Kirchenorgel auf dem Client ab. Gleiches Prinzip wie Immersive Melodies:
 * Die Abspielposition ergibt sich aus der Weltzeit und der Startzeit, dadurch hoeren alle Spieler synchron.
 */
public final class OrganPlayer {
    private static final double AUDIBLE_DISTANCE = 64.0;
    private static final long LOOK_AHEAD = 50L;      // ms, einen Tick im Voraus planen
    private static final long MAX_LATE = 150L;       // ms, verspaetete Noten verwerfen
    private static final long BUFFER_DELAY = 75L;    // ms, wie bufferDelay in Immersive Melodies
    private static final long SUSTAIN = 250L;        // ms Nachklang
    private static final float VOLUME = 1.6f;

    private static final SoundEvent[] OCTAVES = new SoundEvent[8];
    private static final ScheduledExecutorService EXECUTOR = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "JMP-Orgel");
        t.setDaemon(true);
        return t;
    });

    static {
        for (int i = 0; i < 8; i++) {
            OCTAVES[i] = SoundEvent.createVariableRangeEvent(
                    ResourceLocation.fromNamespaceAndPath(JmpInstrumente.MOD_ID, "church_organ.c" + (i + 1)));
        }
    }

    private OrganPlayer() {
    }

    private static final class State {
        ResourceLocation melody;
        long startTime = Long.MIN_VALUE;
        long loop = -1;
        final Map<Integer, Integer> lastIndex = new HashMap<>();
        final List<OrganSound> active = new ArrayList<>();
        long lastParticleTick;

        void reset() {
            loop = -1;
            lastIndex.clear();
        }

        void silence() {
            synchronized (active) {
                active.forEach(OrganSound::cancel);
                active.clear();
            }
        }
    }

    public static void tick(Level level, BlockPos pos, BlockState state, ChurchOrganBlockEntity organ) {
        State st = organ.clientState instanceof State s ? s : null;
        if (st == null) {
            st = new State();
            organ.clientState = st;
        }

        if (!organ.isPlaying() || organ.isRemoved()) {
            if (st.melody != null) {
                st.silence();
                st.melody = null;
                st.reset();
            }
            return;
        }

        Player player = Minecraft.getInstance().player;
        if (player == null || player.distanceToSqr(pos.getCenter()) > AUDIBLE_DISTANCE * AUDIBLE_DISTANCE) {
            st.reset();
            return;
        }

        // Melodie oder Startzeit geaendert (neue Melodie, Pause/Fortsetzen)
        if (!organ.getMelody().equals(st.melody) || organ.getStartTime() != st.startTime) {
            st.silence();
            st.melody = organ.getMelody();
            st.startTime = organ.getStartTime();
            st.reset();
        }

        Melody melody = ClientMelodyManager.getMelody(st.melody);
        int length = melody.getLength();
        if (melody.getTracks().isEmpty() || length <= 0) {
            return; // wird noch vom Server geladen
        }

        long elapsed = Math.max(0L, level.getGameTime() - st.startTime) * 50L;
        long currentLoop = elapsed / length;
        long time = elapsed % length;
        if (currentLoop != st.loop) {
            st.loop = currentLoop;
            st.lastIndex.clear();
        }

        List<Integer> enabled = organ.getTracks();
        boolean played = false;
        for (int track = 0; track < melody.getTracks().size(); track++) {
            if (!enabled.isEmpty() && !enabled.contains(track)) {
                continue;
            }
            List<Note> notes = melody.getTracks().get(track).getNotes();
            int i = st.lastIndex.getOrDefault(track, 0);
            for (; i < notes.size(); i++) {
                Note note = notes.get(i);
                if (time - note.getTime() > MAX_LATE) {
                    continue;
                }
                if (note.getTime() > time + LOOK_AHEAD) {
                    break;
                }
                playNote(st, pos, note, Math.max(0, note.getTime() - time));
                played = true;
            }
            st.lastIndex.put(track, i);
        }

        if (played && level.getGameTime() - st.lastParticleTick >= 4) {
            st.lastParticleTick = level.getGameTime();
            level.addParticle(ParticleTypes.NOTE, pos.getX() + 0.5, pos.getY() + 1.2, pos.getZ() + 0.5,
                    level.random.nextInt(25) / 24.0, 0.0, 0.0);
        }
    }

    private static void playNote(State st, BlockPos pos, Note note, long delay) {
        float volume = note.getVelocity() / 255.0f * VOLUME;
        float pitch = (float) Math.pow(2, (note.getNote() - 24) / 12.0);
        long length = Math.max(note.getLength(), 1);
        long sustain = Math.min(SUSTAIN, note.getSustain());

        int octave = 1;
        while (octave < 8 && pitch > 4.0 / 3.0) {
            pitch /= 2;
            octave++;
        }
        // tiefe Toene etwas lauter, hohe leiser (wie in Immersive Melodies)
        float adjusted = (float) (volume / Math.sqrt(pitch * Math.pow(2, octave - 4)));
        volume = Math.max(0.0f, volume * 0.5f + adjusted * 0.5f);

        OrganSound sound = new OrganSound(OCTAVES[octave - 1], pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5,
                volume, pitch, length, sustain);
        synchronized (st.active) {
            st.active.removeIf(OrganSound::isStopped);
            st.active.add(sound);
        }
        Minecraft mc = Minecraft.getInstance();
        EXECUTOR.schedule(() -> mc.execute(() -> mc.getSoundManager().play(sound)),
                delay + BUFFER_DELAY, TimeUnit.MILLISECONDS);
    }
}
