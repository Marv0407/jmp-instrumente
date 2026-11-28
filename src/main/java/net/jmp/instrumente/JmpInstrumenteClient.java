package net.jmp.instrumente;

import immersive_melodies.client.animation.ItemAnimators;
import immersive_melodies.client.animation.animators.Animator;
import immersive_melodies.client.animation.animators.DidgeridooAnimator;
import immersive_melodies.client.animation.animators.FluteAnimator;
import immersive_melodies.client.animation.animators.LuteAnimator;
import immersive_melodies.client.animation.animators.PianoAnimator;
import immersive_melodies.client.animation.animators.TriangleAnimator;
import immersive_melodies.client.animation.animators.TrumpetAnimator;
import immersive_melodies.client.animation.animators.VielleAnimator;
import net.minecraft.resources.ResourceLocation;

/**
 * Nur auf dem Client geladen: Spielhaltungen der Instrumente.
 */
final class JmpInstrumenteClient {
    private JmpInstrumenteClient() {
    }

    static void init() {
        for (JmpInstrumente.Instrument instrument : JmpInstrumente.INSTRUMENTS) {
            ItemAnimators.register(ResourceLocation.fromNamespaceAndPath(JmpInstrumente.MOD_ID, instrument.name()),
                    animator(instrument.animator()));
        }
    }

    private static Animator animator(String kind) {
        return switch (kind) {
            case "lute" -> new LuteAnimator();
            case "triangle" -> new TriangleAnimator();
            case "vielle" -> new VielleAnimator();
            case "didgeridoo" -> new DidgeridooAnimator();
            case "trumpet" -> new TrumpetAnimator();
            case "piano" -> new PianoAnimator();
            default -> new FluteAnimator();
        };
    }
}
