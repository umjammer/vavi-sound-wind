/*
 * Copyright (c) 2026 by Naohide Sano, All rights reserved.
 *
 * Programmed by Naohide Sano
 */

package vavi.sound.midi.ewiusb;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import javax.sound.midi.InvalidMidiDataException;
import javax.sound.midi.ShortMessage;
import javax.sound.midi.SysexMessage;


/**
 * EwiUsbSysex. builds and parses the MIDI SysEx and NRPN messages used to configure an
 * Akai EWI-USB.
 * <p>
 * the EWI-USB configuration protocol uses two kinds of MIDI messages:
 * <ul>
 * <li><b>NRPN Control Change triplets</b> (CC 99 MSB, CC 98 LSB, CC 6 Data Entry MSB) to
 * write individual parameters and to toggle SysEx edit mode ({@code MSB=1, LSB=4, Data=0x20}
 * to enable, {@code 0x10} to disable).</li>
 * <li><b>Akai SysEx bank requests and dumps</b> to read the instrument's current settings:
 * <ul>
 * <li>Request (8 bytes): {@code F0 47 7F 6D (0x40 + bank) 00 00 F7}</li>
 * <li>Bank 0 dump (14 bytes, sensor gains &amp; key delay):
 * {@code F0 47 <dev> 6D 00 <lenH> <lenL> <breath> <bite> <biteAc> <bend> <keyDelay> <pad> F7}</li>
 * <li>Bank 2 dump (19 bytes, MIDI &amp; CC assignments):
 * {@code F0 47 <dev> 6D 02 <lenH> <lenL> <ch> <fing> <trans> <vel> <br1> <br2> <res> <bt1> <bt2> <bu> <bd> F7}</li>
 * </ul>
 * </li>
 * </ul>
 *
 * @author <a href="mailto:umjammer@gmail.com">Naohide Sano</a> (nsano)
 * @version 0.00 2026-12-03 nsano initial version <br>
 * @see EwiUsbParameter
 * @see EwiUsbPreset
 * @see EwiUsbDevice
 */
public final class EwiUsbSysex {

    /** Akai Professional MIDI manufacturer ID */
    public static final int MANUFACTURER_ID = 0x47;

    /** broadcast MIDI device ID used in requests */
    public static final int DEVICE_ID_BROADCAST = 0x7f;

    /** Akai EWI-USB product ID */
    public static final int PRODUCT_ID = 0x6d;

    /** SysEx bank 0: sensor gains and key delay */
    public static final int BANK_SENSOR = 0x00;

    /** SysEx bank 2: MIDI channel, fingering, transpose, velocity, and CC assignments */
    public static final int BANK_MIDI = 0x02;

    /** command byte offset added to a bank number in a bank request SysEx */
    public static final int BANK_REQUEST_OFFSET = 0x40;

    /** total wire length (including F0 and F7) of a bank 0 dump */
    public static final int BANK_SENSOR_DUMP_LENGTH = 14;

    /** total wire length (including F0 and F7) of a bank 2 dump */
    public static final int BANK_MIDI_DUMP_LENGTH = 19;

    /** MIDI CC 99: NRPN MSB */
    public static final int CC_NRPN_MSB = 99;

    /** MIDI CC 98: NRPN LSB */
    public static final int CC_NRPN_LSB = 98;

    /** MIDI CC 6: Data Entry MSB */
    public static final int CC_DATA_ENTRY_MSB = 6;

    /** NRPN MSB for EWI-USB system commands */
    public static final int SYSTEM_NRPN_MSB = 1;

    /** NRPN LSB for EWI-USB SysEx mode toggle */
    public static final int SYSTEM_NRPN_LSB = 4;

    /** Data Entry value to enable SysEx mode before requesting banks */
    public static final int SYSEX_ENABLE = 0x20;

    /** Data Entry value to exit SysEx mode after reading banks */
    public static final int SYSEX_DISABLE = 0x10;

    /** CC assignment value: sensor output disabled */
    public static final int CC_OFF = 0;

    /** CC assignment value: Pitch Bend Up */
    public static final int CC_PITCH_BEND_UP = 124;

    /** CC assignment value: Pitch Bend Down */
    public static final int CC_PITCH_BEND_DOWN = 125;

    /** CC assignment value: Pitch Bend Up-Down */
    public static final int CC_PITCH_BEND_UP_DOWN = 126;

    /** CC assignment value: Pitch Bend Down-Up */
    public static final int CC_PITCH_BEND_DOWN_UP = 127;

    /** recommended inter-parameter pause in milliseconds when writing to hardware */
    public static final long PARAMETER_DELAY_MS = 2L;

    /** recommended wait in milliseconds after requesting a SysEx bank from hardware */
    public static final long BANK_REQUEST_DELAY_MS = 100L;

    private EwiUsbSysex() {
    }

    /**
     * Builds a SysEx bank request message: {@code F0 47 7F 6D (0x40 + bank) 00 00 F7}.
     *
     * @param bank bank number ({@link #BANK_SENSOR} = 0 or {@link #BANK_MIDI} = 2)
     */
    public static SysexMessage requestBank(int bank) {
        if (bank < 0 || bank > 0x3f) {
            throw new IllegalArgumentException("bank out of range: " + bank);
        }
        byte[] data = {
                (byte) 0xf0,
                (byte) MANUFACTURER_ID,
                (byte) DEVICE_ID_BROADCAST,
                (byte) PRODUCT_ID,
                (byte) ((BANK_REQUEST_OFFSET + bank) & 0x7f),
                0x00,
                0x00,
                (byte) 0xf7
        };
        return sysex(data);
    }

    /** Builds a SysEx request for Bank 0 (sensor gains and key delay). */
    public static SysexMessage requestSensorBank() {
        return requestBank(BANK_SENSOR);
    }

    /** Builds a SysEx request for Bank 2 (MIDI channel, fingering, transpose, velocity, CCs). */
    public static SysexMessage requestMidiBank() {
        return requestBank(BANK_MIDI);
    }

    /**
     * Builds a SysEx bank dump message representing the given preset's Bank 0 or Bank 2 data.
     *
     * @param bank   {@link #BANK_SENSOR} (0) or {@link #BANK_MIDI} (2)
     * @param preset preset values to encode
     */
    public static SysexMessage bankDump(int bank, EwiUsbPreset preset) {
        Objects.requireNonNull(preset, "preset");
        return switch (bank) {
            case BANK_SENSOR -> sysex(new byte[] {
                    (byte) 0xf0,
                    (byte) MANUFACTURER_ID,
                    0x00,
                    (byte) PRODUCT_ID,
                    (byte) BANK_SENSOR,
                    0x00,
                    0x06,
                    (byte) preset.get(EwiUsbParameter.BREATH_GAIN),
                    (byte) preset.get(EwiUsbParameter.BITE_GAIN),
                    (byte) preset.get(EwiUsbParameter.BITE_AC_GAIN),
                    (byte) preset.get(EwiUsbParameter.PITCH_BEND_GAIN),
                    (byte) preset.get(EwiUsbParameter.KEY_DELAY),
                    0x00,
                    (byte) 0xf7
            });
            case BANK_MIDI -> sysex(new byte[] {
                    (byte) 0xf0,
                    (byte) MANUFACTURER_ID,
                    0x00,
                    (byte) PRODUCT_ID,
                    (byte) BANK_MIDI,
                    0x00,
                    0x0b,
                    (byte) preset.get(EwiUsbParameter.MIDI_CHANNEL),
                    (byte) preset.get(EwiUsbParameter.FINGERING),
                    (byte) preset.get(EwiUsbParameter.TRANSPOSE),
                    (byte) preset.get(EwiUsbParameter.VELOCITY),
                    (byte) preset.get(EwiUsbParameter.BREATH_CC1),
                    (byte) preset.get(EwiUsbParameter.BREATH_CC2),
                    0x00,
                    (byte) preset.get(EwiUsbParameter.BITE_CC1),
                    (byte) preset.get(EwiUsbParameter.BITE_CC2),
                    (byte) preset.get(EwiUsbParameter.PITCH_BEND_UP_CC),
                    (byte) preset.get(EwiUsbParameter.PITCH_BEND_DOWN_CC),
                    (byte) 0xf7
            });
            default -> throw new IllegalArgumentException("unsupported EWI-USB bank: " + bank);
        };
    }

    /**
     * Builds the three NRPN Control Change messages (CC 99 MSB, CC 98 LSB, CC 6 Data Entry MSB)
     * that write a raw EWI-USB parameter or system command.
     *
     * @param channel 0-based MIDI channel (0..15)
     * @param msb     NRPN MSB (0..127)
     * @param lsb     NRPN LSB (0..127)
     * @param value   Data Entry MSB value (0..127)
     */
    public static ShortMessage[] parameter(int channel, int msb, int lsb, int value) {
        int ch = Math.clamp(channel, 0, 15);
        return new ShortMessage[] {
                cc(ch, CC_NRPN_MSB, msb & 0x7f),
                cc(ch, CC_NRPN_LSB, lsb & 0x7f),
                cc(ch, CC_DATA_ENTRY_MSB, value & 0x7f)
        };
    }

    /**
     * Builds the three NRPN Control Change messages for an {@link EwiUsbParameter}, clamping
     * {@code value} into the parameter's valid range.
     */
    public static ShortMessage[] parameter(int channel, EwiUsbParameter parameter, int value) {
        Objects.requireNonNull(parameter, "parameter");
        return parameter(channel, parameter.msb(), parameter.lsb(), parameter.clamp(value));
    }

    /** Builds the NRPN triplet that enables EWI-USB SysEx edit mode ({@code 1, 4, 0x20}). */
    public static ShortMessage[] enableSysex(int channel) {
        return parameter(channel, SYSTEM_NRPN_MSB, SYSTEM_NRPN_LSB, SYSEX_ENABLE);
    }

    /** Builds the NRPN triplet that exits EWI-USB SysEx edit mode ({@code 1, 4, 0x10}). */
    public static ShortMessage[] disableSysex(int channel) {
        return parameter(channel, SYSTEM_NRPN_MSB, SYSTEM_NRPN_LSB, SYSEX_DISABLE);
    }

    /**
     * Builds all 45 NRPN Control Change messages (15 parameters &times; 3 CCs) to send a full
     * {@link EwiUsbPreset} to the instrument on {@code preset.getMidiChannel()}.
     */
    public static List<ShortMessage> preset(EwiUsbPreset preset) {
        Objects.requireNonNull(preset, "preset");
        return preset(preset.getMidiChannel(), preset);
    }

    /**
     * Builds all 45 NRPN Control Change messages (15 parameters &times; 3 CCs) to send a full
     * {@link EwiUsbPreset} on the specified 0-based MIDI channel.
     */
    public static List<ShortMessage> preset(int channel, EwiUsbPreset preset) {
        Objects.requireNonNull(preset, "preset");
        List<ShortMessage> messages = new ArrayList<>(EwiUsbParameter.values().length * 3);
        for (EwiUsbParameter p : EwiUsbParameter.values()) {
            ShortMessage[] triplet = parameter(channel, p, preset.get(p));
            messages.add(triplet[0]);
            messages.add(triplet[1]);
            messages.add(triplet[2]);
        }
        return messages;
    }

    /**
     * Returns whether {@code message} is a recognized Akai EWI-USB Bank 0 or Bank 2 SysEx dump.
     */
    public static boolean isEwiUsbBankDump(SysexMessage message) {
        if (message == null || message.getStatus() != SysexMessage.SYSTEM_EXCLUSIVE) {
            return false;
        }
        byte[] data = message.getData();
        int len = bodyLength(data);
        if (len != BANK_SENSOR_DUMP_LENGTH - 2 && len != BANK_MIDI_DUMP_LENGTH - 2) {
            return false;
        }
        if ((data[0] & 0xff) != MANUFACTURER_ID || (data[2] & 0xff) != PRODUCT_ID) {
            return false;
        }
        int bank = data[3] & 0xff;
        return (bank == BANK_SENSOR && len == BANK_SENSOR_DUMP_LENGTH - 2)
                || (bank == BANK_MIDI && len == BANK_MIDI_DUMP_LENGTH - 2);
    }

    /**
     * Parses an incoming EWI-USB Bank 0 or Bank 2 SysEx dump into {@code target}.
     * <p>
     * accepts both wire-format SysEx messages (ending with {@code F7}) and sequencer-style
     * messages whose {@link SysexMessage#getData()} omits the trailing {@code F7}.
     *
     * @param message incoming SysEx message
     * @param target  preset to update with the decoded bank values
     * @return {@link #BANK_SENSOR} (0) or {@link #BANK_MIDI} (2) if parsed, or {@code -1} if
     *         {@code message} is not a recognized EWI-USB bank dump
     */
    public static int parseBank(SysexMessage message, EwiUsbPreset target) {
        Objects.requireNonNull(target, "target");
        if (!isEwiUsbBankDump(message)) {
            return -1;
        }
        byte[] data = message.getData();
        int bank = data[3] & 0xff;
        if (bank == BANK_SENSOR) {
            target.set(EwiUsbParameter.BREATH_GAIN, data[6] & 0xff);
            target.set(EwiUsbParameter.BITE_GAIN, data[7] & 0xff);
            target.set(EwiUsbParameter.BITE_AC_GAIN, data[8] & 0xff);
            target.set(EwiUsbParameter.PITCH_BEND_GAIN, data[9] & 0xff);
            target.set(EwiUsbParameter.KEY_DELAY, data[10] & 0xff);
            return BANK_SENSOR;
        } else if (bank == BANK_MIDI) {
            target.set(EwiUsbParameter.MIDI_CHANNEL, data[6] & 0xff);
            target.set(EwiUsbParameter.FINGERING, data[7] & 0xff);
            target.set(EwiUsbParameter.TRANSPOSE, data[8] & 0xff);
            target.set(EwiUsbParameter.VELOCITY, data[9] & 0xff);
            target.set(EwiUsbParameter.BREATH_CC1, data[10] & 0xff);
            target.set(EwiUsbParameter.BREATH_CC2, data[11] & 0xff);
            // data[12] (LSB 6) is reserved/unused on EWI-USB
            target.set(EwiUsbParameter.BITE_CC1, data[13] & 0xff);
            target.set(EwiUsbParameter.BITE_CC2, data[14] & 0xff);
            target.set(EwiUsbParameter.PITCH_BEND_UP_CC, data[15] & 0xff);
            target.set(EwiUsbParameter.PITCH_BEND_DOWN_CC, data[16] & 0xff);
            return BANK_MIDI;
        }
        return -1;
    }

    /** length of {@code SysexMessage.getData()} excluding an optional trailing {@code 0xF7} */
    private static int bodyLength(byte[] data) {
        int len = data.length;
        if (len > 0 && (data[len - 1] & 0xff) == SysexMessage.SPECIAL_SYSTEM_EXCLUSIVE) {
            len--;
        }
        return len;
    }

    private static SysexMessage sysex(byte[] data) {
        try {
            return new SysexMessage(data, data.length);
        } catch (InvalidMidiDataException e) {
            throw new IllegalStateException(e);
        }
    }

    private static ShortMessage cc(int channel, int controller, int value) {
        try {
            return new ShortMessage(ShortMessage.CONTROL_CHANGE, channel, controller, value);
        } catch (InvalidMidiDataException e) {
            throw new IllegalStateException(e);
        }
    }
}
