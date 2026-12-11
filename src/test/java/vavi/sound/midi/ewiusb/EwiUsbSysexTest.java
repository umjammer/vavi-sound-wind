/*
 * Copyright (c) 2026 by Naohide Sano, All rights reserved.
 *
 * Programmed by Naohide Sano
 */

package vavi.sound.midi.ewiusb;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import javax.sound.midi.MidiMessage;
import javax.sound.midi.Receiver;
import javax.sound.midi.ShortMessage;
import javax.sound.midi.SysexMessage;
import javax.sound.midi.Transmitter;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;


/**
 * EwiUsbSysexTest.
 *
 * @author <a href="mailto:umjammer@gmail.com">Naohide Sano</a> (nsano)
 * @version 0.00 2026-12-03 nsano initial version <br>
 */
class EwiUsbSysexTest {

    @Test
    void requestBankBuildsExactWireBytes() {
        byte[] bank0 = EwiUsbSysex.requestSensorBank().getMessage();
        assertArrayEquals(new byte[] {
                (byte) 0xf0, 0x47, 0x7f, 0x6d, 0x40, 0x00, 0x00, (byte) 0xf7
        }, bank0);

        byte[] bank2 = EwiUsbSysex.requestMidiBank().getMessage();
        assertArrayEquals(new byte[] {
                (byte) 0xf0, 0x47, 0x7f, 0x6d, 0x42, 0x00, 0x00, (byte) 0xf7
        }, bank2);
    }

    @Test
    void enableAndDisableSysexBuildExactNrpnTriplets() {
        ShortMessage[] enable = EwiUsbSysex.enableSysex(0);
        assertEquals(3, enable.length);
        assertArrayEquals(new byte[] {(byte) 0xb0, 99, 1}, enable[0].getMessage());
        assertArrayEquals(new byte[] {(byte) 0xb0, 98, 4}, enable[1].getMessage());
        assertArrayEquals(new byte[] {(byte) 0xb0, 6, 0x20}, enable[2].getMessage());

        ShortMessage[] disable = EwiUsbSysex.disableSysex(3);
        assertEquals(3, disable.length);
        assertArrayEquals(new byte[] {(byte) 0xb3, 99, 1}, disable[0].getMessage());
        assertArrayEquals(new byte[] {(byte) 0xb3, 98, 4}, disable[1].getMessage());
        assertArrayEquals(new byte[] {(byte) 0xb3, 6, 0x10}, disable[2].getMessage());
    }

    @Test
    void parameterTripletClampsAndEncodesNrpn() {
        ShortMessage[] msgs = EwiUsbSysex.parameter(2, EwiUsbParameter.FINGERING, 99);
        assertEquals(3, msgs.length);
        assertArrayEquals(new byte[] {(byte) 0xb2, 99, 2}, msgs[0].getMessage());
        assertArrayEquals(new byte[] {(byte) 0xb2, 98, 1}, msgs[1].getMessage());
        assertArrayEquals(new byte[] {(byte) 0xb2, 6, 5}, msgs[2].getMessage());
    }

    @Test
    void presetDefaultsMatchHardwareSpec() {
        EwiUsbPreset preset = new EwiUsbPreset();
        assertEquals(64, preset.getBreathGain());
        assertEquals(64, preset.getBiteGain());
        assertEquals(64, preset.getBiteAcGain());
        assertEquals(64, preset.getPitchBendGain());
        assertEquals(8, preset.getKeyDelay());
        assertEquals(0, preset.getMidiChannel());
        assertEquals(EwiUsbFingering.EWI_STANDARD, preset.getFingering());
        assertEquals(0, preset.getTranspose());
        assertEquals(64, preset.get(EwiUsbParameter.TRANSPOSE));
        assertEquals(0, preset.getVelocity());
        assertEquals(2, preset.getBreathCc1());
        assertEquals(0, preset.getBreathCc2());
        assertEquals(1, preset.getBiteCc1());
        assertEquals(0, preset.getBiteCc2());
        assertEquals(127, preset.getPitchBendUpCc());
        assertEquals(127, preset.getPitchBendDownCc());
    }

    @Test
    void transposeConvertsBetweenSemitonesAndRaw() {
        EwiUsbPreset preset = new EwiUsbPreset();
        preset.setTranspose(-12);
        assertEquals(52, preset.get(EwiUsbParameter.TRANSPOSE));
        assertEquals(-12, preset.getTranspose());

        preset.setTranspose(12);
        assertEquals(76, preset.get(EwiUsbParameter.TRANSPOSE));
        assertEquals(12, preset.getTranspose());

        // out of range clamps to [-12, +12]
        preset.setTranspose(-20);
        assertEquals(-12, preset.getTranspose());
        preset.setTranspose(24);
        assertEquals(12, preset.getTranspose());
    }

    @Test
    void bankDumpAndParseRoundTripBothBanks() {
        EwiUsbPreset source = new EwiUsbPreset();
        source.setBreathGain(80);
        source.setBiteGain(55);
        source.setBiteAcGain(70);
        source.setPitchBendGain(90);
        source.setKeyDelay(12);
        source.setMidiChannel(4);
        source.setFingering(EwiUsbFingering.SAXOPHONE);
        source.setTranspose(-2); // Bb instrument
        source.setVelocity(100);
        source.setBreathCc1(2);
        source.setBreathCc2(11);
        source.setBiteCc1(1);
        source.setBiteCc2(74);
        source.setPitchBendUpCc(EwiUsbSysex.CC_PITCH_BEND_UP);
        source.setPitchBendDownCc(EwiUsbSysex.CC_PITCH_BEND_DOWN);

        SysexMessage dump0 = EwiUsbSysex.bankDump(EwiUsbSysex.BANK_SENSOR, source);
        SysexMessage dump2 = EwiUsbSysex.bankDump(EwiUsbSysex.BANK_MIDI, source);
        assertEquals(EwiUsbSysex.BANK_SENSOR_DUMP_LENGTH, dump0.getLength());
        assertEquals(EwiUsbSysex.BANK_MIDI_DUMP_LENGTH, dump2.getLength());

        EwiUsbPreset parsed = new EwiUsbPreset();
        assertEquals(EwiUsbSysex.BANK_SENSOR, EwiUsbSysex.parseBank(dump0, parsed));
        assertEquals(EwiUsbSysex.BANK_MIDI, EwiUsbSysex.parseBank(dump2, parsed));
        assertEquals(source, parsed);
    }

    @Test
    void parseBankAcceptsSequencerStyleSysexWithoutTrailingF7() throws Exception {
        byte[] body = {
                0x47, 0x00, 0x6d, 0x00, 0x00, 0x06,
                71, 72, 73, 74, 10, 0x00
        };
        SysexMessage message = new SysexMessage();
        message.setMessage(SysexMessage.SYSTEM_EXCLUSIVE, body, body.length);

        EwiUsbPreset target = new EwiUsbPreset();
        assertTrue(EwiUsbSysex.isEwiUsbBankDump(message));
        assertEquals(EwiUsbSysex.BANK_SENSOR, EwiUsbSysex.parseBank(message, target));
        assertEquals(71, target.getBreathGain());
        assertEquals(72, target.getBiteGain());
        assertEquals(73, target.getBiteAcGain());
        assertEquals(74, target.getPitchBendGain());
        assertEquals(10, target.getKeyDelay());
    }

    @Test
    void parseBankIgnoresNonEwiUsbSysex() throws Exception {
        byte[] gmOn = {(byte) 0xf0, 0x7e, 0x7f, 0x09, 0x01, (byte) 0xf7};
        SysexMessage other = new SysexMessage(gmOn, gmOn.length);
        EwiUsbPreset target = new EwiUsbPreset();
        assertFalse(EwiUsbSysex.isEwiUsbBankDump(other));
        assertEquals(-1, EwiUsbSysex.parseBank(other, target));
    }

    @Test
    void presetGeneratesAllFortyFiveNrpnMessages() {
        EwiUsbPreset preset = new EwiUsbPreset();
        preset.setMidiChannel(5);
        List<ShortMessage> messages = EwiUsbSysex.preset(preset);
        assertEquals(15 * 3, messages.size());
        for (int i = 0; i < EwiUsbParameter.values().length; i++) {
            EwiUsbParameter p = EwiUsbParameter.values()[i];
            ShortMessage msb = messages.get(i * 3);
            ShortMessage lsb = messages.get(i * 3 + 1);
            ShortMessage data = messages.get(i * 3 + 2);
            assertEquals(5, msb.getChannel());
            assertEquals(EwiUsbSysex.CC_NRPN_MSB, msb.getData1());
            assertEquals(p.msb(), msb.getData2());
            assertEquals(EwiUsbSysex.CC_NRPN_LSB, lsb.getData1());
            assertEquals(p.lsb(), lsb.getData2());
            assertEquals(EwiUsbSysex.CC_DATA_ENTRY_MSB, data.getData1());
            assertEquals(preset.get(p), data.getData2());
        }
    }

    @Test
    void parameterLookupByKeyAndNrpn() {
        for (EwiUsbParameter p : EwiUsbParameter.values()) {
            assertEquals(p, EwiUsbParameter.fromKey(p.key()));
            assertEquals(p, EwiUsbParameter.fromNrpn(p.msb(), p.lsb()));
        }
        assertNull(EwiUsbParameter.fromNrpn(2, 6)); // reserved LSB 6
        assertThrows(IllegalArgumentException.class, () -> EwiUsbParameter.fromKey("no-such-key"));
    }

    @Test
    void readPresetHandshakeExchangesBothBanks() throws Exception {
        EwiUsbPreset hardware = new EwiUsbPreset();
        hardware.setBreathGain(95);
        hardware.setKeyDelay(5);
        hardware.setFingering(EwiUsbFingering.FLUTE);
        hardware.setTranspose(3);
        hardware.setBreathCc2(11);

        List<MidiMessage> sent = new ArrayList<>();
        MockTransmitter in = new MockTransmitter();
        Receiver out = new Receiver() {
            @Override
            public void send(MidiMessage message, long timeStamp) {
                sent.add(message);
                if (message instanceof SysexMessage sysex) {
                    byte[] raw = sysex.getMessage();
                    if (raw.length == 8 && raw[1] == 0x47 && raw[3] == 0x6d) {
                        int bank = (raw[4] & 0xff) - EwiUsbSysex.BANK_REQUEST_OFFSET;
                        in.emit(EwiUsbSysex.bankDump(bank, hardware));
                    }
                }
            }

            @Override
            public void close() {
            }
        };

        EwiUsbPreset read = EwiUsbDevice.readPreset(out, in, 0, Duration.ofSeconds(1), 0);
        assertEquals(hardware, read);
        // 3 (enable) + 1 (req bank 2) + 3 (enable) + 1 (req bank 0) + 3 (disable) = 11 messages
        assertEquals(11, sent.size());
    }

    @Test
    void readPresetTimesOutWhenDeviceDoesNotRespond() {
        MockTransmitter in = new MockTransmitter();
        Receiver noop = new Receiver() {
            @Override
            public void send(MidiMessage message, long timeStamp) {
            }

            @Override
            public void close() {
            }
        };
        assertThrows(IllegalStateException.class,
                () -> EwiUsbDevice.readPreset(noop, in, 0, Duration.ofMillis(50), 0));
    }

    private static final class MockTransmitter implements Transmitter {
        private Receiver receiver;

        @Override
        public void setReceiver(Receiver receiver) {
            this.receiver = receiver;
        }

        @Override
        public Receiver getReceiver() {
            return receiver;
        }

        void emit(MidiMessage message) {
            if (receiver != null) {
                receiver.send(message, -1);
            }
        }

        @Override
        public void close() {
        }
    }
}
