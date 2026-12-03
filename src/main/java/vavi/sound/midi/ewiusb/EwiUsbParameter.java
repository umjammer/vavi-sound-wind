/*
 * Copyright (c) 2026 by Naohide Sano, All rights reserved.
 *
 * Programmed by Naohide Sano
 */

package vavi.sound.midi.ewiusb;

import java.util.Objects;


/**
 * EwiUsbParameter. the fifteen hardware settings of the Akai EWI-USB.
 * <p>
 * each parameter is addressed by an NRPN (MSB = bank, LSB = parameter index within the bank)
 * when writing to the instrument, and sits at a fixed offset in the Bank 0 or Bank 2 SysEx
 * dump when reading from it.
 *
 * @author <a href="mailto:umjammer@gmail.com">Naohide Sano</a> (nsano)
 * @version 0.00 2026-12-03 nsano initial version <br>
 * @see EwiUsbSysex
 * @see EwiUsbPreset
 */
public enum EwiUsbParameter {

    /** breath sensor gain (bank 0, 0..127, default 64) */
    BREATH_GAIN("breath-gain", 0, 0, 0, 127, 64),
    /** bite sensor gain (bank 0, 0..127, default 64) */
    BITE_GAIN("bite-gain", 0, 1, 0, 127, 64),
    /** bite AC (vibrato) sensor gain (bank 0, 0..127, default 64) */
    BITE_AC_GAIN("bite-ac-gain", 0, 2, 0, 127, 64),
    /** pitch bend sensor gain (bank 0, 0..127, default 64) */
    PITCH_BEND_GAIN("pitch-bend-gain", 0, 3, 0, 127, 64),
    /** key delay (bank 0, 0..15, default 8) */
    KEY_DELAY("key-delay", 0, 4, 0, 15, 8),

    /** MIDI channel, 0-based (bank 2, 0..15 for channels 1..16, default 0) */
    MIDI_CHANNEL("midi-channel", 2, 0, 0, 15, 0),
    /** fingering mode (bank 2, 0..5, default 0 = EWI Standard) */
    FINGERING("fingering", 2, 1, 0, 5, 0),
    /** transpose encoded as semitones + 64 (bank 2, 52..76 for -12..+12, default 64) */
    TRANSPOSE("transpose", 2, 2, 52, 76, 64),
    /** note-on velocity, 0 = dynamic, 1..127 = fixed (bank 2, 0..127, default 0) */
    VELOCITY("velocity", 2, 3, 0, 127, 0),
    /** breath sensor CC1, 0 = off (bank 2, 0..127, default 2 = Breath) */
    BREATH_CC1("breath-cc1", 2, 4, 0, 127, 2),
    /** breath sensor CC2, 0 = off (bank 2, 0..127, default 0 = Off) */
    BREATH_CC2("breath-cc2", 2, 5, 0, 127, 0),
    /** bite sensor CC1, 0 = off, 124..127 = pitch bend modes (bank 2, 0..127, default 1 = Modulation) */
    BITE_CC1("bite-cc1", 2, 7, 0, 127, 1),
    /** bite sensor CC2, 0 = off, 124..127 = pitch bend modes (bank 2, 0..127, default 0 = Off) */
    BITE_CC2("bite-cc2", 2, 8, 0, 127, 0),
    /** pitch bend up plate CC, 0 = off, 124..127 = pitch bend modes (bank 2, 0..127, default 127) */
    PITCH_BEND_UP_CC("pitch-bend-up-cc", 2, 9, 0, 127, 127),
    /** pitch bend down plate CC, 0 = off, 124..127 = pitch bend modes (bank 2, 0..127, default 127) */
    PITCH_BEND_DOWN_CC("pitch-bend-down-cc", 2, 10, 0, 127, 127);

    private final String key;
    private final int msb;
    private final int lsb;
    private final int min;
    private final int max;
    private final int defaultValue;

    EwiUsbParameter(String key, int msb, int lsb, int min, int max, int defaultValue) {
        this.key = key;
        this.msb = msb;
        this.lsb = lsb;
        this.min = min;
        this.max = max;
        this.defaultValue = defaultValue;
    }

    /** the parameter key name used in EWI-USB preset files */
    public String key() {
        return key;
    }

    /** NRPN MSB, which is also the SysEx bank number (0 or 2) */
    public int msb() {
        return msb;
    }

    /** NRPN LSB, which is also the parameter offset within its SysEx bank payload */
    public int lsb() {
        return lsb;
    }

    /** minimum valid raw value */
    public int min() {
        return min;
    }

    /** maximum valid raw value */
    public int max() {
        return max;
    }

    /** factory default raw value */
    public int defaultValue() {
        return defaultValue;
    }

    /** clamps {@code value} into {@code [min, max]} */
    public int clamp(int value) {
        return Math.clamp(value, min, max);
    }

    /**
     * Finds a parameter by its preset key name (e.g. {@code "breath-gain"}).
     *
     * @throws IllegalArgumentException if no parameter has that key
     */
    public static EwiUsbParameter fromKey(String key) {
        Objects.requireNonNull(key, "key");
        for (EwiUsbParameter p : values()) {
            if (p.key.equals(key)) {
                return p;
            }
        }
        throw new IllegalArgumentException("unknown EWI-USB parameter key: " + key);
    }

    /**
     * Finds a parameter by its NRPN MSB (bank) and LSB.
     *
     * @return the matching parameter, or {@code null} if unknown
     */
    public static EwiUsbParameter fromNrpn(int msb, int lsb) {
        for (EwiUsbParameter p : values()) {
            if (p.msb == msb && p.lsb == lsb) {
                return p;
            }
        }
        return null;
    }
}
