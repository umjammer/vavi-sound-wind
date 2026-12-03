/*
 * Copyright (c) 2026 by Naohide Sano, All rights reserved.
 *
 * Programmed by Naohide Sano
 */

package vavi.sound.midi.ewiusb;


/**
 * EwiUsbFingering. the fingering modes supported by the Akai EWI-USB.
 *
 * @author <a href="mailto:umjammer@gmail.com">Naohide Sano</a> (nsano)
 * @version 0.00 2026-12-03 nsano initial version <br>
 */
public enum EwiUsbFingering {

    EWI_STANDARD(0, "EWI Standard"),
    SAXOPHONE(1, "Saxophone"),
    FLUTE(2, "Flute"),
    OBOE(3, "Oboe"),
    EVI_VALVE_1(4, "EVI Valve 1"),
    EVI_VALVE_2(5, "EVI Valve 2");

    private final int value;
    private final String label;

    EwiUsbFingering(int value, String label) {
        this.value = value;
        this.label = label;
    }

    /** raw MIDI/SysEx parameter value (0..5) */
    public int value() {
        return value;
    }

    /** human-readable display name */
    public String label() {
        return label;
    }

    /**
     * Returns the fingering mode for the given raw value (0..5).
     *
     * @throws IllegalArgumentException if {@code value} is out of range
     */
    public static EwiUsbFingering of(int value) {
        for (EwiUsbFingering f : values()) {
            if (f.value == value) {
                return f;
            }
        }
        throw new IllegalArgumentException("invalid EWI-USB fingering: " + value);
    }
}
