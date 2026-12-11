/*
 * Copyright (c) 2026 by Naohide Sano, All rights reserved.
 *
 * Programmed by Naohide Sano
 */

package vavi.sound.wind;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;


/**
 * IfwEngineTest.
 *
 * @author <a href="mailto:umjammer@gmail.com">Naohide Sano</a> (nsano)
 * @version 0.00 2026-09-04 nsano initial version <br>
 */
class IfwEngineTest {

    static final float SAMPLE_RATE = 44100;

    final float[] left = new float[(int) SAMPLE_RATE];
    final float[] right = new float[(int) SAMPLE_RATE];

    /** */
    static boolean soundsExist() {
        return IfwProgramTest.soundsExist();
    }

    /** */
    static Stream<Path> tones() throws IOException {
        return IfwProgramTest.tones();
    }

    /** an engine on the IFW initial program */
    static IfwEngine engine() {
        return new IfwEngine(SAMPLE_RATE);
    }

    /** one plain sine, wide open, so that a measurement means what it looks like */
    static IfwProgram sine() {
        IfwProgram program = new IfwProgram();
        program.set(IfwParameter.Osc1SawLevel, 0);
        program.set(IfwParameter.Osc1TriLevel, 10);
        program.set(IfwParameter.Osc1Waveform2, Waveform.SIN);
        program.set(IfwParameter.Osc2SawLevel, 0);
        program.set(IfwParameter.Filter1Frequency, 10);
        program.set(IfwParameter.Filter1Resonance, 0);
        program.set(IfwParameter.Filter1Breath, 0);
        program.set(IfwParameter.Mod1Depth, 0);
        return program;
    }

    /** */
    float rms(int offset, int length) {
        double sum = 0;
        for (int i = 0; i < length; i++) {
            sum += left[offset + i] * left[offset + i];
        }
        return (float) Math.sqrt(sum / length);
    }

    /** how many cycles the left channel completes over a stretch of the buffer */
    int cycles(int offset, int length) {
        int count = 0;
        for (int i = offset + 1; i < offset + length; i++) {
            if (left[i - 1] < 0 && left[i] >= 0) {
                count++;
            }
        }
        return count;
    }

    /** */
    void render(IfwEngine engine, int offset, int length) {
        engine.render(left, right, offset, length);
    }

    @Test
    void aNoteSoundsAndStopsWhenItIsLetGo() {
        IfwEngine engine = engine();
        assertFalse(engine.isActive());

        engine.setBreath(1);
        engine.noteOn(60, 100);
        assertTrue(engine.isActive());
        render(engine, 0, 22050);
        assertTrue(rms(11025, 11025) > .01f, "the note should be audible");

        engine.setBreath(0);
        engine.noteOff(60);
        render(engine, 22050, 22050);
        assertTrue(rms(40000, 4000) < 1e-4f, "the tail should be gone");
        assertFalse(engine.isActive(), "the engine should have gone idle");
    }

    @Test
    void theBreathControllerDrivesTheLevel() {
        float quiet = level(.25f);
        float half = level(.5f);
        float full = level(1);
        assertEquals(0, level(0), 1e-6f, "no breath should be silent");
        assertTrue(quiet < half, quiet + " should be under " + half);
        assertTrue(half < full, half + " should be under " + full);
    }

    /** the steady level of the initial program at one breath position */
    private float level(float breath) {
        IfwEngine engine = engine();
        engine.setBreath(breath);
        engine.noteOn(60, 100);
        Arrays.fill(left, 0);
        render(engine, 0, 22050);
        return rms(11025, 11025);
    }

    @Test
    void velocityStandsInUntilABreathControllerIsHeard() {
        IfwEngine engine = engine();
        engine.noteOn(60, 127);
        render(engine, 0, 22050);
        assertTrue(rms(11025, 11025) > .01f, "a keyboard should still be audible");
    }

    @Test
    void aNoteIsAtThePitchItAsksFor() {
        IfwEngine engine = engine();
        engine.setProgram(sine());
        engine.setBreath(1);
        engine.noteOn(69, 100);
        render(engine, 0, (int) SAMPLE_RATE);
        // A4 is 440 Hz, so 220 cycles over the second half second
        assertEquals(220, cycles(22050, 22050), 2);
    }

    @Test
    void transposeMovesThePitch() {
        IfwProgram program = sine();
        program.set(IfwParameter.Transpose, -12);
        IfwEngine engine = engine();
        engine.setProgram(program);
        engine.setBreath(1);
        engine.noteOn(69, 100);
        render(engine, 0, (int) SAMPLE_RATE);
        // an octave under A4 is 220 Hz, so 110 cycles over half a second
        assertEquals(110, cycles(22050, 22050), 2);
    }

    @Test
    void aLegatoNoteGlidesToItsPitch() {
        IfwProgram program = sine();
        program.set(IfwParameter.GlideSpeed, 5);
        IfwEngine engine = engine();
        engine.setProgram(program);
        engine.setBreath(1);

        engine.noteOn(60, 100);
        render(engine, 0, 4410);
        engine.noteOn(72, 100);
        render(engine, 4410, 26460);

        // the glide is a straight line that takes 375 ms, so halfway along it is halfway up
        int during = cycles(4410 + 8268, 2205);
        // and by the end of it the note is C5, 523 Hz, so 26 cycles per 50 ms
        int after = cycles(28000, 2205);
        assertTrue(during > 14 && during < 25, "mid glide, but " + during + " cycles per 50 ms");
        assertEquals(26, after, 2);
    }

    @Test
    void aPatchThatWouldClipIsHeldInsideFullScale() {
        IfwProgram program = new IfwProgram();
        // every oscillator, every slot, into both busses and so into both amps
        for (int i = 1; i <= 4; i++) {
            program.set(IfwParameter.valueOf("Osc" + i + "SawLevel"), 10);
            program.set(IfwParameter.valueOf("Osc" + i + "TriLevel"), 10);
            program.set(IfwParameter.valueOf("Osc" + i + "Output1"), Bool.On);
            program.set(IfwParameter.valueOf("Osc" + i + "Output2"), Bool.On);
        }
        program.set(IfwParameter.FilterConnection, FilterConnection.Parallel2);
        program.set(IfwParameter.Filter1Frequency, 10);
        program.set(IfwParameter.Filter2Frequency, 10);

        IfwEngine engine = engine();
        engine.setProgram(program);
        engine.setBreath(1);
        engine.noteOn(60, 127);
        render(engine, 0, 22050);

        float peak = 0;
        float limited = 0;
        for (int i = 0; i < 22050; i++) {
            peak = Math.max(peak, Math.abs(left[i]));
            limited = Math.max(limited, Math.abs(Limiter.process(left[i])));
        }
        // IFW has no limiter of its own: a tone dialled like this is what its CLIP lamp is for
        assertTrue(peak > 1, "it should be over full scale, but peaks at " + peak);
        assertTrue(limited <= 1, "the limiter should hold it, but it peaks at " + limited);
    }

    @Test
    void anExternalInputWaveformReadsTheHost() {
        IfwProgram program = sine();
        program.set(IfwParameter.Osc1Waveform2, Waveform.ExtInL);

        IfwEngine engine = engine();
        engine.setProgram(program);
        engine.setBreath(1);
        engine.noteOn(60, 100);
        for (int i = 0; i < 22050; i++) {
            engine.setExternalInput((float) Math.sin(2 * Math.PI * 440 * i / SAMPLE_RATE), 0);
            render(engine, i, 1);
        }
        assertTrue(rms(11025, 11025) > .01f, "the host input should come through");
    }

    @Test
    void aProgramWithAnInstrumentWaveSounds() {
        IfwProgram program = sine();
        program.set(IfwParameter.Osc1Waveform2, Waveform.Clarinet);

        IfwEngine engine = engine();
        engine.setProgram(program);
        engine.setBreath(1);
        engine.noteOn(60, 100);
        render(engine, 0, 22050);
        assertTrue(rms(11025, 11025) > .01f, "the instrument wave should be audible");
    }

    /** the loudest sample of the left channel over a stretch of the buffer */
    float peak(int offset, int length) {
        float peak = 0;
        for (int i = 0; i < length; i++) {
            peak = Math.max(peak, Math.abs(left[offset + i]));
        }
        return peak;
    }

    @Test
    void aPlainToneArrivesWhereTheOtherThreeOscillatorsLeaveRoomForIt() {
        IfwEngine engine = engine();
        engine.setProgram(sine());
        engine.setBreath(1);
        engine.noteOn(69, 100);
        render(engine, 0, 22050);

        // an oscillator is worth a quarter of a bus whether or not the other three are used,
        // which is what leaves a plain tone at a quarter of full scale
        float peak = peak(11025, 11025);
        assertEquals(.25f, peak, .03f, "a plain tone sits a quarter of the way up");
    }

    @Test
    void aPlainToneNeverTouchesTheLimiter() {
        IfwEngine engine = engine();
        engine.setProgram(sine());
        engine.setBreath(1);
        engine.noteOn(69, 100);
        render(engine, 0, 22050);

        // a sine at full breath is not what a limiter is for
        for (int i = 11025; i < 22050; i++) {
            assertTrue(Math.abs(left[i]) < .85f, "in the knee at sample " + i + ", " + left[i]);
        }
    }

    @Test
    void stackingOscillatorsThickensAToneRatherThanShoutingIt() {
        IfwProgram program = sine();
        // the initial program detunes oscillator 2, and a beat would hide what is measured here
        program.set(IfwParameter.Osc2Tune, 0);
        for (int i = 2; i <= 4; i++) {
            program.set(IfwParameter.valueOf("Osc" + i + "TriLevel"), 10);
            program.set(IfwParameter.valueOf("Osc" + i + "Waveform2"), Waveform.SIN);
            program.set(IfwParameter.valueOf("Osc" + i + "Output1"), Bool.On);
        }
        IfwEngine engine = engine();
        engine.setProgram(program);
        engine.setBreath(1);
        engine.noteOn(69, 100);
        render(engine, 0, 22050);

        // a quarter each, so four of them in step fill the bus and no more, less what the
        // ladder and the decimation filter take off the top of it
        float peak = peak(11025, 11025);
        assertEquals(1f, peak, .12f, "four oscillators fill the bus, but peak " + peak);
    }

    @Test
    void theBreathResponseSpreadsTheLoudnessOverTheTravel() {
        IfwProgram program = sine();  // its filter is wide open, so this is the amp alone
        assertEquals(BreathResponse.DEFAULT, engine().getBreathResponse());

        float straight = dB(program, BreathResponse.LINEAR, .5f);
        float shaped = dB(program, BreathResponse.DEFAULT, .5f);
        // straight through, half breath is the 6 dB that makes the top of the sensor dull
        assertEquals(-6.02f, straight, .3f);
        assertEquals(-11.6f, shaped, .5f);
    }

    @Test
    void theBreathResponseLeavesTheTonesOwnFiltersAlone() {
        // the amp is taken out of breath, so what is left answers breath only through filter 1
        IfwProgram program = sine();
        program.set(IfwParameter.Amp1Breath, 10);
        program.set(IfwParameter.Amp1Level, 0);
        program.set(IfwParameter.Amp2Breath, 0);
        program.set(IfwParameter.Amp2Level, 0);
        program.set(IfwParameter.Mod1Source1, ModSource.Gate);
        program.set(IfwParameter.Mod1Source2, ModSource.None);
        program.set(IfwParameter.Mod1Destination, ModDestination.Amp1Level);
        program.set(IfwParameter.Mod1Depth, 10);
        program.set(IfwParameter.Filter1Frequency, 0);
        program.set(IfwParameter.Filter1Breath, 7);

        float linearHalf = dB(program, BreathResponse.LINEAR, .5f);
        float shapedHalf = dB(program, BreathResponse.DEFAULT, .5f);
        float linearLow = dB(program, BreathResponse.LINEAR, .2f);
        float shapedLow = dB(program, BreathResponse.DEFAULT, .2f);
        assertTrue(Float.isFinite(linearHalf) && linearHalf < -0.5f, "filter should attenuate at half breath: " + linearHalf);
        assertTrue(Float.isFinite(linearLow) && linearLow < linearHalf, "filter should attenuate more at low breath: " + linearLow);
        assertEquals(linearHalf, shapedHalf, 1e-3f);
        assertEquals(linearLow, shapedLow, 1e-3f);
    }

    @Test
    void ampBreathIsOuterLevelAndAmpLevelIsBreathDepth() {
        // FM Bubble Bell / TAKARAJIMA pattern: Amp1Breath=10 (outer level), Amp1Level=0 (no direct breath),
        // driven via Mod Matrix into AMP 1 Level
        IfwProgram modDriven = sine();
        modDriven.set(IfwParameter.Amp1Breath, 10);
        modDriven.set(IfwParameter.Amp1Level, 0);
        modDriven.set(IfwParameter.Mod1Source1, ModSource.Gate);
        modDriven.set(IfwParameter.Mod1Source2, ModSource.None);
        modDriven.set(IfwParameter.Mod1Destination, ModDestination.Amp1Level);
        modDriven.set(IfwParameter.Mod1Depth, 10);

        IfwEngine engine = engine();
        engine.setProgram(modDriven);
        engine.setBreath(0);
        engine.noteOn(69, 100);
        Arrays.fill(left, 0);
        render(engine, 0, 22050);
        assertTrue(rms(11025, 11025) > .1f, "gate-modulated Amp1Level should sound when Amp1Breath is open");

        // when Amp1Breath (outer level) is 0, the amp is silenced even if Amp1Level and breath are full
        IfwProgram muted = sine();
        muted.set(IfwParameter.Amp1Breath, 0);
        muted.set(IfwParameter.Amp1Level, 10);
        engine = engine();
        engine.setProgram(muted);
        engine.setBreath(1);
        engine.noteOn(69, 100);
        Arrays.fill(left, 0);
        render(engine, 0, 22050);
        assertEquals(0, rms(11025, 11025), 1e-6f, "Amp1Breath=0 should silence amp 1");
    }

    @Test
    void modulationMatrixReachesFullNormalizedRangeOnEffectsAndNoise() {
        // EnhancerDelay (in seconds) + EnhancerMix modulated by Gate should separate left and right
        IfwProgram enhancerMod = sine();
        enhancerMod.set(IfwParameter.EnhancerDelayL, 0);
        enhancerMod.set(IfwParameter.EnhancerDelayR, 10);
        enhancerMod.set(IfwParameter.EnhancerMix, 0);
        enhancerMod.set(IfwParameter.Mod1Source1, ModSource.Gate);
        enhancerMod.set(IfwParameter.Mod1Source2, ModSource.None);
        enhancerMod.set(IfwParameter.Mod1Destination, ModDestination.EnhancerDelay);
        enhancerMod.set(IfwParameter.Mod1Depth, 10);
        enhancerMod.set(IfwParameter.Mod2Source1, ModSource.Gate);
        enhancerMod.set(IfwParameter.Mod2Source2, ModSource.None);
        enhancerMod.set(IfwParameter.Mod2Destination, ModDestination.EnhancerMix);
        enhancerMod.set(IfwParameter.Mod2Depth, 10);

        IfwEngine engine = engine();
        engine.setProgram(enhancerMod);
        engine.setBreath(1);
        engine.noteOn(69, 100);
        Arrays.fill(left, 0);
        Arrays.fill(right, 0);
        render(engine, 0, 22050);
        float maxStereoDiff = 0;
        for (int i = 11025; i < 22050; i++) {
            maxStereoDiff = Math.max(maxStereoDiff, Math.abs(left[i] - right[i]));
        }
        assertTrue(maxStereoDiff > .05f, "EnhancerDelay/Mix mod should create stereo separation, got " + maxStereoDiff);

        // ExciterMix modulated by Gate should alter a sawtooth noticeably compared to unmodulated
        IfwProgram exciterBase = new IfwProgram();
        exciterBase.set(IfwParameter.Filter1Frequency, 10);
        exciterBase.set(IfwParameter.Filter1Resonance, 0);
        exciterBase.set(IfwParameter.Filter1Breath, 0);
        exciterBase.set(IfwParameter.Mod1Depth, 0);
        exciterBase.set(IfwParameter.ExciterFrequency, 5);
        exciterBase.set(IfwParameter.ExciterMix, 0);

        IfwProgram exciterMod = new IfwProgram(exciterBase);
        exciterMod.set(IfwParameter.Mod1Source1, ModSource.Gate);
        exciterMod.set(IfwParameter.Mod1Source2, ModSource.None);
        exciterMod.set(IfwParameter.Mod1Destination, ModDestination.ExciterMix);
        exciterMod.set(IfwParameter.Mod1Depth, 10);

        float dryRms = renderRms(exciterBase, 69);
        float wetRms = renderRms(exciterMod, 69);
        assertTrue(Math.abs(wetRms - dryRms) > .02f,
                "ExciterMix mod should meaningfully change the signal: dry=" + dryRms + " wet=" + wetRms);

        // Osc4PwmPhase actually modulates Osc4NoiseLoFi in IFW
        IfwProgram noiseDry = sine();
        noiseDry.set(IfwParameter.Osc1TriLevel, 0);
        noiseDry.set(IfwParameter.Osc1Output1, Bool.Off);
        noiseDry.set(IfwParameter.Osc4NoiseLevel, 10);
        noiseDry.set(IfwParameter.Osc4NoiseLoFi, 0);
        noiseDry.set(IfwParameter.Osc4Output1, Bool.On);

        IfwProgram noiseMod = new IfwProgram(noiseDry);
        noiseMod.set(IfwParameter.Mod1Source1, ModSource.Gate);
        noiseMod.set(IfwParameter.Mod1Source2, ModSource.None);
        noiseMod.set(IfwParameter.Mod1Destination, ModDestination.Osc4PwmPhase);
        noiseMod.set(IfwParameter.Mod1Depth, 10);

        float[] drySamples = renderCopy(noiseDry, 69);
        float[] modSamples = renderCopy(noiseMod, 69);
        float maxNoiseDiff = 0;
        for (int i = 11025; i < 22050; i++) {
            maxNoiseDiff = Math.max(maxNoiseDiff, Math.abs(drySamples[i] - modSamples[i]));
        }
        assertTrue(maxNoiseDiff > .01f, "Osc4PwmPhase mod should affect Osc 4 noise Lo-Fi, diff=" + maxNoiseDiff);
    }

    @Test
    void hardSyncSupportsOsc1HiddenMasterAndChainedOsc3ToOsc2() {
        // Osc1Sync=On with Osc1Semi=+7 (non-integer ratio) should hard-sync Osc 1 to the hidden base-pitch master
        IfwProgram osc1Sync = sine();
        osc1Sync.set(IfwParameter.Osc1Sync, Bool.On);
        osc1Sync.set(IfwParameter.Osc1Semi, 7);
        osc1Sync.set(IfwParameter.Osc1TriLevel, 0);
        osc1Sync.set(IfwParameter.Osc1SawLevel, 10);

        IfwProgram osc1Free = new IfwProgram(osc1Sync);
        osc1Free.set(IfwParameter.Osc1Sync, Bool.Off);

        float[] synced = renderCopy(osc1Sync, 57);
        float[] free = renderCopy(osc1Free, 57);
        float maxDiff = 0;
        for (int i = 11025; i < 22050; i++) {
            maxDiff = Math.max(maxDiff, Math.abs(synced[i] - free[i]));
        }
        assertTrue(maxDiff > .05f, "Osc1Sync should reset Osc 1 against the hidden base-pitch master");

        // Osc3Sync=On with Osc2Sync=Off should follow Osc 2 (not Osc 1), even when Osc 2 is unrouted
        IfwProgram osc3SyncedLow = sine();
        osc3SyncedLow.set(IfwParameter.Osc1Output1, Bool.Off);
        osc3SyncedLow.set(IfwParameter.Osc2Output1, Bool.Off);
        osc3SyncedLow.set(IfwParameter.Osc2Sync, Bool.Off);
        osc3SyncedLow.set(IfwParameter.Osc2Semi, -12);
        osc3SyncedLow.set(IfwParameter.Osc3Sync, Bool.On);
        osc3SyncedLow.set(IfwParameter.Osc3Semi, 7);
        osc3SyncedLow.set(IfwParameter.Osc3SawLevel, 10);
        osc3SyncedLow.set(IfwParameter.Osc3Output1, Bool.On);

        IfwProgram osc3SyncedHigh = new IfwProgram(osc3SyncedLow);
        osc3SyncedHigh.set(IfwParameter.Osc2Semi, 5);

        float[] a = renderCopy(osc3SyncedLow, 60);
        float[] b = renderCopy(osc3SyncedHigh, 60);
        float chainDiff = 0;
        for (int i = 11025; i < 22050; i++) {
            chainDiff = Math.max(chainDiff, Math.abs(a[i] - b[i]));
        }
        assertTrue(chainDiff > .05f, "Osc3Sync should follow Osc 2 as its sync master");
    }

    @Test
    void filterKeyTrackFollowsTranspose() {
        // Keep the oscillator at the same sounding frequency while Transpose shifts basePitch up/down
        IfwProgram low = sine();
        low.set(IfwParameter.Transpose, -24);
        low.set(IfwParameter.Osc1Semi, 24);
        low.set(IfwParameter.Filter1Frequency, 3);
        low.set(IfwParameter.Filter1KeyTrack, 10);

        IfwProgram high = new IfwProgram(low);
        high.set(IfwParameter.Transpose, 24);
        high.set(IfwParameter.Osc1Semi, -24);

        float lowRms = renderRms(low, 69);
        float highRms = renderRms(high, 69);
        assertTrue(highRms > lowRms * 1.5f,
                "positive Transpose should raise Filter Key Track cutoff: low=" + lowRms + " high=" + highRms);
    }

    @Test
    void envelopeRetriggerRampsFromCurrentLevelWithoutZeroSnap() {
        Envelope envelope = new Envelope(SAMPLE_RATE);
        envelope.set(2f, 5f, 10f, 5f);
        envelope.gateOn(false);
        float level = 0;
        for (int i = 0; i < 2000; i++) {
            level = envelope.process(1);
        }
        assertTrue(level > .5f, "envelope should have risen: " + level);

        envelope.set(5f, 5f, 10f, 5f);
        envelope.gateOn(true);
        float next = envelope.process(1);
        assertTrue(next >= level - 1e-4f, "retrigger should continue from current level " + level + ", got " + next);
    }

    @Test
    void glideSmoothTimeSmoothsPortamentoControllerAndGlideSource() {
        IfwProgram program = sine();
        program.set(IfwParameter.Amp1Breath, 10);
        program.set(IfwParameter.Amp1Level, 0);
        program.set(IfwParameter.GlideSmoothTime, 200);
        program.set(IfwParameter.Mod1Source1, ModSource.Glide);
        program.set(IfwParameter.Mod1Source2, ModSource.None);
        program.set(IfwParameter.Mod1Destination, ModDestination.Amp1Level);
        program.set(IfwParameter.Mod1Depth, 10);

        IfwEngine engine = engine();
        engine.setProgram(program);
        engine.setBreath(1);
        engine.setPortamentoTime(0);
        engine.noteOn(69, 100);
        render(engine, 0, 4410);
        assertEquals(0, rms(2205, 2205), 1e-5f);

        engine.setPortamentoTime(1);
        render(engine, 4410, 22050);
        float early = rms(4410, 441);
        float late = rms(22050, 4410);
        assertTrue(early < late * .5f && late > .1f,
                "ModSource.Glide should smooth over GlideSmoothTime: early=" + early + " late=" + late);
    }

    private float renderRms(IfwProgram program, int note) {
        IfwEngine engine = engine();
        engine.setProgram(program);
        engine.setBreath(1);
        engine.noteOn(note, 100);
        Arrays.fill(left, 0);
        Arrays.fill(right, 0);
        render(engine, 0, 22050);
        return rms(11025, 11025);
    }

    private float[] renderCopy(IfwProgram program, int note) {
        IfwEngine engine = engine();
        engine.setProgram(program);
        engine.setBreath(1);
        engine.noteOn(note, 100);
        Arrays.fill(left, 0);
        Arrays.fill(right, 0);
        render(engine, 0, 22050);
        return Arrays.copyOf(left, 22050);
    }

    /** the steady level at one breath position, in dB under the same tone at full breath */
    private float dB(IfwProgram program, BreathResponse response, float breath) {
        return 20 * (float) Math.log10(level(program, response, breath) / level(program, response, 1));
    }

    /** */
    private float level(IfwProgram program, BreathResponse response, float breath) {
        IfwEngine engine = engine();
        engine.setProgram(program);
        engine.setBreathResponse(response);
        engine.setBreath(breath);
        engine.noteOn(69, 100);
        Arrays.fill(left, 0);
        render(engine, 0, 22050);
        return rms(11025, 11025);
    }

    @ParameterizedTest
    @MethodSource("tones")
    @EnabledIf("soundsExist")
    void everyInstalledToneRendersCleanly(Path path) throws Exception {
        IfwProgram program;
        try (InputStream in = Files.newInputStream(path)) {
            program = IfwProgram.read(in);
        }
        IfwEngine engine = engine();
        engine.setProgram(program);
        engine.setBreath(.8f);
        engine.noteOn(72, 100);
        Arrays.fill(left, 0);
        Arrays.fill(right, 0);
        render(engine, 0, 22050);
        engine.setBreath(0);
        engine.noteOff(72);
        render(engine, 22050, 22050);

        for (int i = 0; i < left.length; i++) {
            assertTrue(Float.isFinite(left[i]) && Float.isFinite(right[i]),
                    program.getName() + " went off the rails at sample " + i);
            assertTrue(Math.abs(Limiter.process(left[i])) <= 1 && Math.abs(Limiter.process(right[i])) <= 1,
                    program.getName() + " left full scale at sample " + i);
        }

        // the longest release the installed tones ask for is a bit over a second
        for (int second = 0; second < 4 && engine.isActive(); second++) {
            render(engine, 0, left.length);
        }
        assertFalse(engine.isActive(), program.getName() + " never let go of the note");
    }
}
