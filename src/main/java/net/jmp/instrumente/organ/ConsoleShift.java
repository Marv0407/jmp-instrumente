package net.jmp.instrumente.organ;

import net.minecraft.util.StringRepresentable;

/**
 * Halber-Block-Versatz des Spieltischs, damit er bei gerader Wandbreite mittig vor der Orgel steht.
 * LEFT/RIGHT aus Sicht des Spielers vor der Orgel.
 */
public enum ConsoleShift implements StringRepresentable {
    NONE("none"),
    LEFT("left"),
    RIGHT("right");

    private final String name;

    ConsoleShift(String name) {
        this.name = name;
    }

    @Override
    public String getSerializedName() {
        return name;
    }
}
