package net.jmp.instrumente;

import immersive_melodies.Items;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import org.joml.Vector3f;

import java.util.List;

/**
 * Zusaetzliche Instrumente fuer Immersive Melodies.
 * Registrierung ausschliesslich ueber die offizielle Addon-API {@link Items#register}:
 * Immersive Melodies legt Item und Sound-Events in seinem eigenen RegisterEvent an.
 */
@Mod(JmpInstrumente.MOD_ID)
public final class JmpInstrumente {
    public static final String MOD_ID = "jmp_instrumente";

    /**
     * @param name     Item-ID (Sounds unter sounds/instruments/name/c1..c8)
     * @param sustain  Ausklingzeit in ms, nach oben begrenzt durch die Note
     * @param offset   Lage der Noten-Partikel relativ zum Spieler
     * @param animator Haltung beim Spielen (Klassen aus Immersive Melodies)
     */
    public record Instrument(String name, long sustain, Vector3f offset, String animator) {
    }

    public static final List<Instrument> INSTRUMENTS = List.of(
            new Instrument("electric_guitar", 300, new Vector3f(0.0f, 0.0f, 0.5f), "lute"),
            new Instrument("banjo", 250, new Vector3f(0.0f, 0.0f, 0.5f), "lute"),
            new Instrument("harp", 500, new Vector3f(0.0f, 0.1f, 0.6f), "triangle"),
            new Instrument("violin", 200, new Vector3f(-0.25f, 0.4f, 0.35f), "vielle"),
            new Instrument("cello", 250, new Vector3f(-0.25f, 0.3f, 0.45f), "vielle"),
            new Instrument("double_bass", 300, new Vector3f(-0.25f, 0.2f, 0.5f), "vielle"),
            new Instrument("clarinet", 120, new Vector3f(0.0f, -0.2f, 0.8f), "didgeridoo"),
            new Instrument("oboe", 120, new Vector3f(0.0f, -0.2f, 0.8f), "didgeridoo"),
            new Instrument("pan_flute", 120, new Vector3f(0.0f, 0.15f, 0.6f), "flute"),
            new Instrument("harmonica", 100, new Vector3f(0.0f, 0.2f, 0.4f), "flute"),
            new Instrument("french_horn", 150, new Vector3f(0.0f, 0.25f, 1.0f), "trumpet"),
            new Instrument("trombone", 150, new Vector3f(0.0f, 0.25f, 1.5f), "trumpet"),
            new Instrument("tuba", 200, new Vector3f(0.0f, 0.3f, 1.2f), "trumpet"),
            new Instrument("keyboard", 400, new Vector3f(0.0f, 0.25f, 0.5f), "piano"),
            new Instrument("organ", 250, new Vector3f(0.0f, 0.25f, 0.5f), "piano")
    );

    public JmpInstrumente(IEventBus modBus, Dist dist) {
        for (Instrument instrument : INSTRUMENTS) {
            Items.register(MOD_ID, instrument.name(), instrument.sustain(), instrument.offset());
        }
        ModBlocks.register(modBus);
        if (dist.isClient()) {
            JmpInstrumenteClient.init();
        }
    }
}
