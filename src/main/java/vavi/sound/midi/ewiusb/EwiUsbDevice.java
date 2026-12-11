/*
 * Copyright (c) 2026 by Naohide Sano, All rights reserved.
 *
 * Programmed by Naohide Sano
 */

package vavi.sound.midi.ewiusb;

import java.lang.System.Logger;
import java.lang.System.Logger.Level;
import java.time.Duration;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.sound.midi.MidiDevice;
import javax.sound.midi.MidiMessage;
import javax.sound.midi.MidiSystem;
import javax.sound.midi.MidiUnavailableException;
import javax.sound.midi.Receiver;
import javax.sound.midi.ShortMessage;
import javax.sound.midi.SysexMessage;
import javax.sound.midi.Transmitter;

import static java.lang.System.getLogger;


/**
 * EwiUsbDevice. high-level helper for reading and writing Akai EWI-USB hardware settings
 * over standard {@code javax.sound.midi} ports.
 *
 * @author <a href="mailto:umjammer@gmail.com">Naohide Sano</a> (nsano)
 * @version 0.00 2026-12-03 nsano initial version <br>
 * @see EwiUsbSysex
 * @see EwiUsbPreset
 */
public final class EwiUsbDevice {

    private static final Logger logger = getLogger(EwiUsbDevice.class.getName());

    /** default USB MIDI port name reported by Akai EWI-USB */
    public static final String DEVICE_NAME = "EWI-USB";

    /** default timeout when waiting for both SysEx bank dumps from hardware */
    public static final Duration DEFAULT_READ_TIMEOUT = Duration.ofSeconds(2);

    private EwiUsbDevice() {
    }

    /**
     * Finds the first MIDI input device (Transmitter) whose name contains {@value #DEVICE_NAME}.
     */
    public static Optional<MidiDevice.Info> findInputDevice() {
        return findDevice(true);
    }

    /**
     * Finds the first MIDI output device (Receiver) whose name contains {@value #DEVICE_NAME}.
     */
    public static Optional<MidiDevice.Info> findOutputDevice() {
        return findDevice(false);
    }

    private static Optional<MidiDevice.Info> findDevice(boolean input) {
        for (MidiDevice.Info info : MidiSystem.getMidiDeviceInfo()) {
            if (info.getName() == null || !info.getName().contains(DEVICE_NAME)) {
                continue;
            }
            try {
                MidiDevice device = MidiSystem.getMidiDevice(info);
                boolean matches = input ? device.getMaxTransmitters() != 0 : device.getMaxReceivers() != 0;
                if (matches) {
                    return Optional.of(info);
                }
            } catch (MidiUnavailableException e) {
logger.log(Level.DEBUG, "skipping unavailable device " + info.getName(), e);
            }
        }
        return Optional.empty();
    }

    /**
     * Sends a single parameter change to the EWI-USB.
     *
     * @param receiver  MIDI output connected to the EWI-USB
     * @param channel   0-based MIDI channel (0..15)
     * @param parameter parameter to update
     * @param value     new raw value (clamped to the parameter's valid range)
     */
    public static void sendParameter(Receiver receiver, int channel, EwiUsbParameter parameter, int value) {
        Objects.requireNonNull(receiver, "receiver");
        sendTriplet(receiver, EwiUsbSysex.parameter(channel, parameter, value));
    }

    /**
     * Sends all fifteen parameters of {@code preset} to the EWI-USB on
     * {@code preset.getMidiChannel()}, pacing each parameter by {@link EwiUsbSysex#PARAMETER_DELAY_MS}.
     */
    public static void sendPreset(Receiver receiver, EwiUsbPreset preset) throws InterruptedException {
        Objects.requireNonNull(preset, "preset");
        sendPreset(receiver, preset.getMidiChannel(), preset, EwiUsbSysex.PARAMETER_DELAY_MS);
    }

    /**
     * Sends all fifteen parameters of {@code preset} to the EWI-USB on {@code channel}, pausing
     * {@code parameterDelayMs} milliseconds after each parameter triplet.
     */
    public static void sendPreset(Receiver receiver, int channel, EwiUsbPreset preset, long parameterDelayMs)
            throws InterruptedException {
        Objects.requireNonNull(receiver, "receiver");
        Objects.requireNonNull(preset, "preset");
        for (EwiUsbParameter p : EwiUsbParameter.values()) {
            sendTriplet(receiver, EwiUsbSysex.parameter(channel, p, preset.get(p)));
            if (parameterDelayMs > 0) {
                Thread.sleep(parameterDelayMs);
            }
        }
    }

    /**
     * Reads both settings banks (Bank 2 and Bank 0) from an EWI-USB using the standard
     * enable-SysEx / request / disable-SysEx handshake.
     *
     * @param out     MIDI output connected to the EWI-USB
     * @param in      MIDI input receiving SysEx dumps from the EWI-USB
     * @param channel 0-based MIDI channel (0..15)
     * @param timeout maximum time to wait for both bank dumps to arrive
     * @return the populated {@link EwiUsbPreset}
     * @throws IllegalStateException if either bank dump does not arrive before {@code timeout}
     */
    public static EwiUsbPreset readPreset(Receiver out, Transmitter in, int channel, Duration timeout)
            throws InterruptedException {
        return readPreset(out, in, channel, timeout, EwiUsbSysex.BANK_REQUEST_DELAY_MS);
    }

    /**
     * Reads both settings banks from an EWI-USB with a configurable inter-bank request delay.
     */
    public static EwiUsbPreset readPreset(Receiver out, Transmitter in, int channel, Duration timeout, long bankDelayMs)
            throws InterruptedException {
        Objects.requireNonNull(out, "out");
        Objects.requireNonNull(in, "in");
        Objects.requireNonNull(timeout, "timeout");

        EwiUsbPreset preset = new EwiUsbPreset();
        AtomicBoolean gotBank0 = new AtomicBoolean();
        AtomicBoolean gotBank2 = new AtomicBoolean();
        CountDownLatch latch = new CountDownLatch(2);

        Receiver previous = in.getReceiver();
        Receiver collector = new Receiver() {
            @Override
            public void send(MidiMessage message, long timeStamp) {
                if (message instanceof SysexMessage sysex) {
                    int bank = EwiUsbSysex.parseBank(sysex, preset);
                    if (bank == EwiUsbSysex.BANK_SENSOR && gotBank0.compareAndSet(false, true)) {
                        latch.countDown();
                    } else if (bank == EwiUsbSysex.BANK_MIDI && gotBank2.compareAndSet(false, true)) {
                        latch.countDown();
                    }
                }
                if (previous != null) {
                    previous.send(message, timeStamp);
                }
            }

            @Override
            public void close() {
            }
        };

        in.setReceiver(collector);
        try {
            // match Akai EWI USB Control.app readPreset() sequence:
            // enable SysEx -> request Bank 2 -> pause -> enable SysEx -> request Bank 0 -> pause -> disable SysEx
            sendTriplet(out, EwiUsbSysex.enableSysex(channel));
            out.send(EwiUsbSysex.requestMidiBank(), -1);
            if (bankDelayMs > 0) {
                Thread.sleep(bankDelayMs);
            }

            sendTriplet(out, EwiUsbSysex.enableSysex(channel));
            out.send(EwiUsbSysex.requestSensorBank(), -1);
            if (bankDelayMs > 0) {
                Thread.sleep(bankDelayMs);
            }

            sendTriplet(out, EwiUsbSysex.disableSysex(channel));

            if (!latch.await(timeout.toMillis(), TimeUnit.MILLISECONDS)) {
                throw new IllegalStateException(
                        "timed out waiting for EWI-USB SysEx banks (bank0=" + gotBank0.get() + ", bank2=" + gotBank2.get() + ")");
            }
            return preset;
        } finally {
            in.setReceiver(previous);
        }
    }

    private static void sendTriplet(Receiver receiver, ShortMessage[] triplet) {
        for (ShortMessage m : triplet) {
            receiver.send(m, -1);
        }
    }
}
