/*
 * Copyright (c) 2026 by Naohide Sano, All rights reserved.
 *
 * Programmed by Naohide Sano
 */

package vavi.sound.midi.ewiusb;

import java.util.Arrays;
import java.util.Objects;


/**
 * EwiUsbPreset. holds all fifteen hardware settings of an Akai EWI-USB.
 *
 * @author <a href="mailto:umjammer@gmail.com">Naohide Sano</a> (nsano)
 * @version 0.00 2026-12-03 nsano initial version <br>
 * @see EwiUsbParameter
 * @see EwiUsbSysex
 */
public class EwiUsbPreset {

    /** raw transpose value corresponding to 0 semitones */
    public static final int TRANSPOSE_CENTER = 64;

    private final int[] values = new int[EwiUsbParameter.values().length];

    /** Creates a preset initialized to the factory default values. */
    public EwiUsbPreset() {
        reset();
    }

    /** Copy constructor. */
    public EwiUsbPreset(EwiUsbPreset other) {
        Objects.requireNonNull(other, "other");
        System.arraycopy(other.values, 0, this.values, 0, values.length);
    }

    /** Restores all fifteen parameters to their factory default values. */
    public void reset() {
        for (EwiUsbParameter p : EwiUsbParameter.values()) {
            values[p.ordinal()] = p.defaultValue();
        }
    }

    /** Gets the raw value of a parameter. */
    public int get(EwiUsbParameter parameter) {
        return values[Objects.requireNonNull(parameter, "parameter").ordinal()];
    }

    /** Sets the raw value of a parameter, clamped to its valid range. */
    public void set(EwiUsbParameter parameter, int value) {
        Objects.requireNonNull(parameter, "parameter");
        values[parameter.ordinal()] = parameter.clamp(value);
    }

    /** Breath sensor gain (0..127). */
    public int getBreathGain() {
        return get(EwiUsbParameter.BREATH_GAIN);
    }

    /** Sets breath sensor gain (0..127). */
    public void setBreathGain(int value) {
        set(EwiUsbParameter.BREATH_GAIN, value);
    }

    /** Bite sensor gain (0..127). */
    public int getBiteGain() {
        return get(EwiUsbParameter.BITE_GAIN);
    }

    /** Sets bite sensor gain (0..127). */
    public void setBiteGain(int value) {
        set(EwiUsbParameter.BITE_GAIN, value);
    }

    /** Bite AC (vibrato) sensor gain (0..127). */
    public int getBiteAcGain() {
        return get(EwiUsbParameter.BITE_AC_GAIN);
    }

    /** Sets bite AC (vibrato) sensor gain (0..127). */
    public void setBiteAcGain(int value) {
        set(EwiUsbParameter.BITE_AC_GAIN, value);
    }

    /** Pitch bend sensor gain (0..127). */
    public int getPitchBendGain() {
        return get(EwiUsbParameter.PITCH_BEND_GAIN);
    }

    /** Sets pitch bend sensor gain (0..127). */
    public void setPitchBendGain(int value) {
        set(EwiUsbParameter.PITCH_BEND_GAIN, value);
    }

    /** Key delay (0..15). */
    public int getKeyDelay() {
        return get(EwiUsbParameter.KEY_DELAY);
    }

    /** Sets key delay (0..15). */
    public void setKeyDelay(int value) {
        set(EwiUsbParameter.KEY_DELAY, value);
    }

    /** 0-based MIDI channel (0..15 for MIDI channels 1..16). */
    public int getMidiChannel() {
        return get(EwiUsbParameter.MIDI_CHANNEL);
    }

    /** Sets 0-based MIDI channel (0..15 for MIDI channels 1..16). */
    public void setMidiChannel(int channel) {
        set(EwiUsbParameter.MIDI_CHANNEL, channel);
    }

    /** Fingering mode. */
    public EwiUsbFingering getFingering() {
        return EwiUsbFingering.of(get(EwiUsbParameter.FINGERING));
    }

    /** Sets fingering mode. */
    public void setFingering(EwiUsbFingering fingering) {
        set(EwiUsbParameter.FINGERING, Objects.requireNonNull(fingering, "fingering").value());
    }

    /** Transpose in semitones (-12..+12). */
    public int getTranspose() {
        return get(EwiUsbParameter.TRANSPOSE) - TRANSPOSE_CENTER;
    }

    /** Sets transpose in semitones (-12..+12). */
    public void setTranspose(int semitones) {
        set(EwiUsbParameter.TRANSPOSE, semitones + TRANSPOSE_CENTER);
    }

    /** Note-on velocity (0 = dynamic, 1..127 = fixed). */
    public int getVelocity() {
        return get(EwiUsbParameter.VELOCITY);
    }

    /** Sets note-on velocity (0 = dynamic, 1..127 = fixed). */
    public void setVelocity(int velocity) {
        set(EwiUsbParameter.VELOCITY, velocity);
    }

    /** Breath sensor CC1 (0 = off, 1..127). */
    public int getBreathCc1() {
        return get(EwiUsbParameter.BREATH_CC1);
    }

    /** Sets breath sensor CC1 (0 = off, 1..127). */
    public void setBreathCc1(int cc) {
        set(EwiUsbParameter.BREATH_CC1, cc);
    }

    /** Breath sensor CC2 (0 = off, 1..127). */
    public int getBreathCc2() {
        return get(EwiUsbParameter.BREATH_CC2);
    }

    /** Sets breath sensor CC2 (0 = off, 1..127). */
    public void setBreathCc2(int cc) {
        set(EwiUsbParameter.BREATH_CC2, cc);
    }

    /** Bite sensor CC1 (0 = off, 1..123 = CC, 124..127 = pitch bend modes). */
    public int getBiteCc1() {
        return get(EwiUsbParameter.BITE_CC1);
    }

    /** Sets bite sensor CC1. */
    public void setBiteCc1(int cc) {
        set(EwiUsbParameter.BITE_CC1, cc);
    }

    /** Bite sensor CC2 (0 = off, 1..123 = CC, 124..127 = pitch bend modes). */
    public int getBiteCc2() {
        return get(EwiUsbParameter.BITE_CC2);
    }

    /** Sets bite sensor CC2. */
    public void setBiteCc2(int cc) {
        set(EwiUsbParameter.BITE_CC2, cc);
    }

    /** Pitch bend up plate CC (0 = off, 1..123 = CC, 124..127 = pitch bend modes). */
    public int getPitchBendUpCc() {
        return get(EwiUsbParameter.PITCH_BEND_UP_CC);
    }

    /** Sets pitch bend up plate CC. */
    public void setPitchBendUpCc(int cc) {
        set(EwiUsbParameter.PITCH_BEND_UP_CC, cc);
    }

    /** Pitch bend down plate CC (0 = off, 1..123 = CC, 124..127 = pitch bend modes). */
    public int getPitchBendDownCc() {
        return get(EwiUsbParameter.PITCH_BEND_DOWN_CC);
    }

    /** Sets pitch bend down plate CC. */
    public void setPitchBendDownCc(int cc) {
        set(EwiUsbParameter.PITCH_BEND_DOWN_CC, cc);
    }

    @Override
    public boolean equals(Object o) {
        return this == o || (o instanceof EwiUsbPreset other && Arrays.equals(values, other.values));
    }

    @Override
    public int hashCode() {
        return Arrays.hashCode(values);
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder("EwiUsbPreset{");
        EwiUsbParameter[] params = EwiUsbParameter.values();
        for (int i = 0; i < params.length; i++) {
            if (i > 0) {
                sb.append(", ");
            }
            sb.append(params[i].key()).append('=').append(values[i]);
        }
        return sb.append('}').toString();
    }
}
