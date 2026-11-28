package net.jmp.instrumente.client;

import immersive_melodies.resources.ClientMelodyManager;
import immersive_melodies.resources.Melody;
import immersive_melodies.resources.Note;
import net.jmp.instrumente.JmpInstrumente;
import net.jmp.instrumente.organ.OrganConsoleBlockEntity;
import net.jmp.instrumente.organ.OrganStructure;
import net.jmp.instrumente.organ.OrganTier;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
 * Spielt die Melodie einer Orgel auf dem Client ab. Gleiches Prinzip wie Immersive Melodies:
 * Die Abspielposition ergibt sich aus Weltzeit und Startzeit, dadurch hoeren alle Spieler synchron.
 * Groessere Orgeln spielen mehr Register (Oktaven) und sind weiter hoerbar.
 */
public final class OrganPlayer {
    private static final long LOOK_AHEAD = 50L;      // ms, einen Tick im Voraus planen
    private static final long MAX_LATE = 150L;       // ms, verspaetete Noten verwerfen
    private static final long BUFFER_DELAY = 75L;    // ms, wie bufferDelay in Immersive Melodies
    private static final long SUSTAIN = 250L;        // ms Nachklang
    private static final float VOLUME = 1.5f;
    private static final int MAX_ACTIVE = 96;        // Obergrenze gleichzeitiger Toene je Orgel

    private static final Map<Integer, SoundEvent[]> EVENTS = new HashMap<>();
    private static final ScheduledExecutorService EXECUTOR = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "JMP-Orgel");
        t.setDaemon(true);
        return t;
    });

    private OrganPlayer() {
    }

    /** Sound-Events organ_r{distanz}.c1..c8 aus sounds.json (gleiche Samples, unterschiedliche Reichweite). */
    private static SoundEvent event(int distance, int octave) {
        SoundEvent[] arr = EVENTS.computeIfAbsent(distance, d -> {
            SoundEvent[] a = new SoundEvent[8];
            for (int i = 0; i < 8; i++) {
                a[i] = SoundEvent.createVariableRangeEvent(
                        ResourceLocation.fromNamespaceAndPath(JmpInstrumente.MOD_ID, "organ_r" + d + ".c" + (i + 1)));
            }
            return a;
        });
        return arr[octave - 1];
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

        int activeCount() {
            synchronized (active) {
                active.removeIf(OrganSound::isStopped);
                return active.size();
            }
        }
    }

    public static void tick(Level level, BlockPos pos, BlockState state, OrganConsoleBlockEntity organ) {
        State st = organ.clientState instanceof State s ? s : null;
        if (st == null) {
            st = new State();
            organ.clientState = st;
        }

        OrganTier tier = organ.getTier();
        if (!organ.isPlaying() || organ.isRemoved() || !organ.isFormed()) {
            if (st.melody != null) {
                st.silence();
                st.melody = null;
                st.reset();
            }
            return;
        }

        Direction facing = organ.facing();
        double[] c = OrganStructure.center(organ.getOrigin(), facing, tier);
        Player player = Minecraft.getInstance().player;
        double dist = tier.audibleDistance;
        if (player == null || player.distanceToSqr(c[0], c[1], c[2]) > dist * dist) {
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
                playNote(st, tier, c, note, Math.max(0, note.getTime() - time));
                played = true;
            }
            st.lastIndex.put(track, i);
        }

        if (played && level.getGameTime() - st.lastParticleTick >= 3) {
            st.lastParticleTick = level.getGameTime();
            // Notenpartikel ueber zufaelligen Pfeifen der Wand
            Direction right = OrganStructure.right(facing);
            double off = (level.random.nextDouble() - 0.5) * tier.width;
            double top = organ.getOrigin().getY() + tier.height * (0.55 + 0.4 * level.random.nextDouble());
            level.addParticle(ParticleTypes.NOTE, c[0] + right.getStepX() * off, top, c[2] + right.getStepZ() * off,
                    level.random.nextInt(25) / 24.0, 0.0, 0.0);
        }
    }

    private static void playNote(State st, OrganTier tier, double[] c, Note note, long delay) {
        boolean crowded = st.activeCount() > MAX_ACTIVE;
        long length = Math.max(note.getLength(), 1);
        long sustain = Math.min(SUSTAIN, note.getSustain());
        Minecraft mc = Minecraft.getInstance();
        for (OrganTier.Register reg : tier.registers) {
            if (crowded && reg.semitones() != 0) {
                continue; // bei sehr dichten Stuecken nur das Grundregister
            }
            if (note.getNote() >= reg.maxNote()) {
                continue;
            }
            int midi = note.getNote() + reg.semitones();
            float pitch = (float) Math.pow(2, (midi - 24) / 12.0);
            if (pitch < 0.5f) {
                continue; // tiefer als C1-Sample sinnvoll abspielen kann
            }
            int octave = 1;
            while (octave < 8 && pitch > 4.0 / 3.0) {
                pitch /= 2;
                octave++;
            }
            if (pitch > 2.0f) {
                continue; // hoeher als das C8-Sample
            }
            float volume = note.getVelocity() / 255.0f * VOLUME * reg.gain();
            // tiefe Toene etwas lauter, hohe leiser (wie in Immersive Melodies)
            float adjusted = (float) (volume / Math.sqrt(pitch * Math.pow(2, octave - 4)));
            volume = Math.max(0.0f, volume * 0.5f + adjusted * 0.5f);

            OrganSound sound = new OrganSound(event(tier.audibleDistance, octave), c[0], c[1], c[2],
                    volume, pitch, length, sustain);
            synchronized (st.active) {
                st.active.add(sound);
            }
            EXECUTOR.schedule(() -> mc.execute(() -> mc.getSoundManager().play(sound)),
                    delay + BUFFER_DELAY, TimeUnit.MILLISECONDS);
        }
    }
}
