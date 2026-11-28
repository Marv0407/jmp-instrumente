package net.jmp.instrumente.organ;

import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Erlaubte Groessen der Pfeifenwand. Der Index entspricht der Blockstate-Eigenschaft "tier"
 * (0 = nicht verbunden) und muss mit TIERS in tools/make_organ.py uebereinstimmen.
 */
public enum OrganTier {
    NONE(0, 0, 0, List.of()),
    T2X2(2, 2, 32, List.of(new Register(0, 1.0f))),
    T2X3(2, 3, 32, List.of(new Register(0, 1.0f))),
    T4X3(4, 3, 48, List.of(new Register(0, 1.0f), new Register(12, 0.35f))),
    T4X4(4, 4, 48, List.of(new Register(0, 1.0f), new Register(12, 0.35f))),
    T5X5(5, 5, 64, List.of(new Register(0, 1.0f), new Register(12, 0.35f), new Register(-12, 0.45f))),
    T7X9(7, 9, 96, List.of(new Register(0, 1.0f), new Register(12, 0.35f), new Register(-12, 0.5f),
            new Register(24, 0.18f))),
    T9X12(9, 12, 128, List.of(new Register(0, 1.0f), new Register(12, 0.35f), new Register(-12, 0.55f),
            new Register(24, 0.18f), new Register(-24, 0.45f, 60)));

    /**
     * Ein Register (Pfeifenreihe): Tonhoehe relativ zur Note in Halbtoenen, Lautstaerke,
     * optional nur fuer Noten unterhalb von maxNote (Pedal).
     */
    public record Register(int semitones, float gain, int maxNote) {
        public Register(int semitones, float gain) {
            this(semitones, gain, 999);
        }
    }

    public final int width;
    public final int height;
    public final int audibleDistance;
    public final List<Register> registers;

    OrganTier(int width, int height, int audibleDistance, List<Register> registers) {
        this.width = width;
        this.height = height;
        this.audibleDistance = audibleDistance;
        this.registers = registers;
    }

    public static final int MAX_WIDTH = 9;
    public static final int MAX_HEIGHT = 12;

    public static OrganTier byIndex(int index) {
        OrganTier[] values = values();
        return index >= 0 && index < values.length ? values[index] : NONE;
    }

    @Nullable
    public static OrganTier bySize(int width, int height) {
        for (OrganTier tier : values()) {
            if (tier != NONE && tier.width == width && tier.height == height) {
                return tier;
            }
        }
        return null;
    }

    public static String sizeList() {
        StringBuilder sb = new StringBuilder();
        for (OrganTier tier : values()) {
            if (tier == NONE) {
                continue;
            }
            if (!sb.isEmpty()) {
                sb.append(", ");
            }
            sb.append(tier.width).append('x').append(tier.height);
        }
        return sb.toString();
    }
}
