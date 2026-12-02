package core;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.DataLine;
import javax.sound.sampled.SourceDataLine;
import java.util.EnumMap;
import java.util.Map;
import java.util.Random;

/**
 * Software Audio Mixer & Cyberpunk Synthesizer murni Java SE (javax.sound.sampled).
 * Mendukung BGM dinamis unik per Sektor (Sektor 1-4, Menu, Boss, Victory) + 28 SFX prosedural.
 */
public class SoundManager {

    public enum Sfx {
        JUMP,
        DOUBLE_JUMP,
        DODGE,
        SLASH_HEAVY,
        SLASH_FAST,
        SHOOT_PLAYER,
        SHIELD_ACTIVATE,
        CHARGED_BEAM,
        PHASE_DASH,
        HEAL_START,
        HEAL_COMPLETE,
        HIT_ENEMY,
        HIT_PLAYER,
        ENEMY_SHOOT,
        ENEMY_DEATH,
        BOSS_TELEGRAPH,
        BOSS_SLAM,
        BOSS_LASER,
        BOSS_PHASE2,
        BOSS_DEFEAT,
        CHECKPOINT,
        PICKUP_SP,
        GATE_OPEN,
        SECTOR_TRANSITION,
        PLAYER_DEATH,
        UI_MOVE,
        UI_CONFIRM,
        UI_ERROR
    }

    public enum BgmTrack {
        NONE,
        MENU,
        EXPLORE,
        EXPLORE_S2,
        EXPLORE_S3,
        SANCTUM_S4,
        BOSS,
        VICTORY
    }

    private static final float SAMPLE_RATE = 44100.0f;
    private static final int BUFFER_SAMPLES = 1024;
    private static final int MAX_VOICES = 20;

    private static final SoundManager INSTANCE = new SoundManager();

    private static class Voice {
        short[] samples;
        int index;
        float gain;
        boolean active;
    }

    private final Map<Sfx, short[]> sfxBank = new EnumMap<>(Sfx.class);
    private final Voice[] voices = new Voice[MAX_VOICES];
    private final Object voiceLock = new Object();

    private volatile boolean running = false;
    private volatile boolean muted = false;
    private volatile boolean bgmEnabled = true;
    private volatile boolean ducked = false;
    private volatile BgmTrack currentTrack = BgmTrack.MENU;

    private SourceDataLine line;
    private Thread mixerThread;

    // State Synthesizer BGM Real-Time
    private BgmTrack activeSynthTrack = BgmTrack.NONE;
    private int bgmStep = 0;
    private double bgmStepSampleAccum = 0.0;
    private double bassPhase = 0.0;
    private double arpPhase = 0.0;
    private double padPhase1 = 0.0;
    private double padPhase2 = 0.0;
    private double padPhase3 = 0.0;
    private double kickPhase = 0.0;
    private double bassFilter = 0.0;
    private double currentBassFreq = 73.42;
    private double currentArpFreq = 293.66;
    private double padFreq1 = 146.83, padFreq2 = 174.61, padFreq3 = 220.00;
    private double bassEnv = 0.0;
    private double arpEnv = 0.0;
    private double kickEnv = 0.0;
    private double snareEnv = 0.0;
    private double hatEnv = 0.0;
    private double bgmGainSmooth = 0.20;
    private final Random bgmNoise = new Random(42);

    // MENU (D minor atmospheric)
    private static final int[] MENU_ARP = {
        62, 65, 69, 72, 69, 65, 62, 0,
        58, 62, 65, 69, 65, 62, 58, 0,
        60, 64, 67, 72, 67, 64, 60, 0,
        57, 60, 64, 69, 64, 60, 57, 0
    };
    private static final int[] MENU_BASS = { 38, 34, 36, 33 };

    // SEKTOR 1: Zona Pendaratan (D minor — Open Sky Synthwave)
    private static final int[] S1_BASS = {
        38, 38, 50, 38, 38, 38, 50, 45,
        34, 34, 46, 34, 36, 36, 48, 36,
        38, 38, 50, 38, 41, 41, 53, 41,
        36, 36, 48, 36, 33, 33, 45, 33
    };
    private static final int[] S1_ARP = {
        62, 0, 65, 0, 69, 0, 65, 69,
        62, 0, 70, 0, 67, 0, 64, 0,
        62, 0, 65, 0, 69, 0, 72, 0,
        67, 0, 64, 0, 61, 0, 64, 0
    };

    // SEKTOR 2: Distrik Transisi (F minor — Punchy Industrial Groove)
    private static final int[] S2_BASS = {
        41, 0, 41, 53, 41, 44, 41, 48,
        37, 0, 37, 49, 39, 0, 39, 51,
        41, 0, 41, 53, 44, 44, 48, 44,
        39, 39, 51, 39, 36, 0, 48, 39
    };
    private static final int[] S2_ARP = {
        65, 68, 0, 72, 68, 0, 75, 72,
        61, 65, 0, 68, 63, 67, 0, 70,
        65, 68, 72, 0, 75, 72, 68, 0,
        63, 0, 67, 70, 72, 0, 67, 65
    };

    // SEKTOR 3: Koridor Menara Kendali (C# minor — High-Tension Infiltration)
    private static final int[] S3_BASS = {
        37, 37, 49, 37, 40, 37, 44, 37,
        37, 37, 49, 37, 42, 40, 39, 37,
        33, 33, 45, 33, 35, 35, 47, 35,
        37, 37, 44, 37, 36, 36, 48, 36
    };
    private static final int[] S3_ARP = {
        61, 64, 68, 73, 68, 64, 61, 68,
        61, 64, 71, 73, 71, 68, 64, 61,
        57, 61, 64, 69, 59, 63, 66, 71,
        61, 64, 68, 73, 72, 68, 64, 63
    };

    // SEKTOR 4: Ruang Kendali Utama (Pre-Boss Ominous Reactor Drone)
    private static final int[] S4_BASS = { 33, 33, 34, 32 };
    private static final int[] S4_ARP = {
        57, 0, 0, 0, 64, 0, 0, 0,
        58, 0, 0, 0, 64, 0, 0, 0,
        57, 0, 0, 0, 65, 0, 0, 0,
        56, 0, 0, 0, 63, 0, 0, 0
    };

    // BOSS (E minor industrial tempo cepat)
    private static final int[] BOSS_BASS = {
        40, 40, 52, 40, 41, 40, 43, 40,
        40, 40, 52, 40, 46, 45, 43, 41,
        40, 40, 52, 40, 43, 43, 47, 43,
        41, 41, 45, 41, 39, 39, 43, 39
    };
    private static final int[] BOSS_ARP = {
        64, 67, 71, 76, 71, 67, 65, 64,
        64, 67, 70, 76, 70, 67, 65, 64,
        64, 71, 74, 76, 74, 71, 67, 64,
        65, 69, 72, 77, 72, 69, 63, 67
    };

    // VICTORY (C major heroic)
    private static final int[] VICTORY_BASS = { 36, 43, 45, 41 };
    private static final int[] VICTORY_ARP = {
        60, 64, 67, 72, 76, 72, 67, 64,
        67, 71, 74, 79, 74, 71, 67, 71,
        69, 72, 76, 81, 76, 72, 69, 72,
        65, 69, 72, 77, 72, 69, 65, 69
    };

    private SoundManager() {
        for (int i = 0; i < MAX_VOICES; i++) {
            voices[i] = new Voice();
        }
        generateSfxBank();
        startMixerThread();
    }

    public static SoundManager getInstance() {
        return INSTANCE;
    }

    public void play(Sfx sfx) {
        play(sfx, 1.0f);
    }

    public void play(Sfx sfx, float volume) {
        if (!running || muted || sfx == null) {
            return;
        }
        short[] data = sfxBank.get(sfx);
        if (data == null || data.length == 0) {
            return;
        }
        synchronized (voiceLock) {
            Voice slot = null;
            int oldestIdx = 0;
            int maxPos = -1;
            for (int i = 0; i < MAX_VOICES; i++) {
                if (!voices[i].active) {
                    slot = voices[i];
                    break;
                }
                if (voices[i].index > maxPos) {
                    maxPos = voices[i].index;
                    oldestIdx = i;
                }
            }
            if (slot == null) {
                slot = voices[oldestIdx];
            }
            slot.samples = data;
            slot.index = 0;
            slot.gain = Math.max(0.05f, Math.min(1.25f, volume));
            slot.active = true;
        }
    }

    public void setBgmTrack(BgmTrack track) {
        if (track != null) {
            this.currentTrack = track;
        }
    }

    public void setDucked(boolean ducked) {
        this.ducked = ducked;
    }

    public void toggleMute() { this.muted = !this.muted; }
    public void toggleBgm() { this.bgmEnabled = !this.bgmEnabled; }
    public boolean isMuted() { return muted; }
    public boolean isBgmEnabled() { return bgmEnabled; }

    public void shutdown() {
        running = false;
        if (line != null) {
            try {
                line.stop();
                line.close();
            } catch (Exception ignored) {
            }
        }
    }

    private void startMixerThread() {
        try {
            AudioFormat format = new AudioFormat(SAMPLE_RATE, 16, 1, true, false);
            DataLine.Info info = new DataLine.Info(SourceDataLine.class, format);
            if (!AudioSystem.isLineSupported(info)) {
                return;
            }
            line = (SourceDataLine) AudioSystem.getLine(info);
            line.open(format, BUFFER_SAMPLES * 4);
            line.start();
            running = true;

            mixerThread = new Thread(this::mixerLoop, "ProtocolSkyline-AudioMixer");
            mixerThread.setDaemon(true);
            mixerThread.setPriority(Thread.MAX_PRIORITY - 1);
            mixerThread.start();

            Runtime.getRuntime().addShutdownHook(new Thread(this::shutdown));
        } catch (Exception ignored) {
            running = false;
        }
    }

    private void mixerLoop() {
        byte[] byteBuf = new byte[BUFFER_SAMPLES * 2];

        while (running) {
            BgmTrack targetTrack = currentTrack;
            if (targetTrack != activeSynthTrack) {
                activeSynthTrack = targetTrack;
                bgmStep = 0;
                bgmStepSampleAccum = 0.0;
                bassEnv = 0.0;
                arpEnv = 0.0;
                kickEnv = 0.0;
                snareEnv = 0.0;
                hatEnv = 0.0;
            }

            double targetBgmGain = (muted || !bgmEnabled || activeSynthTrack == BgmTrack.NONE)
                ? 0.0
                : (ducked ? 0.08 : (activeSynthTrack == BgmTrack.BOSS ? 0.24 : 0.20));

            for (int i = 0; i < BUFFER_SAMPLES; i++) {
                bgmGainSmooth += (targetBgmGain - bgmGainSmooth) * 0.0025;
                double mix = 0.0;

                if (bgmGainSmooth > 0.0005 && activeSynthTrack != BgmTrack.NONE) {
                    mix += nextBgmSample(activeSynthTrack) * bgmGainSmooth;
                }

                if (!muted) {
                    synchronized (voiceLock) {
                        for (int v = 0; v < MAX_VOICES; v++) {
                            Voice voice = voices[v];
                            if (!voice.active) continue;
                            mix += (voice.samples[voice.index++] / 32768.0) * voice.gain * 0.72;
                            if (voice.index >= voice.samples.length) {
                                voice.active = false;
                            }
                        }
                    }
                }

                double clipped = Math.tanh(mix * 1.15);
                short pcm = (short) Math.max(-32767, Math.min(32767, (int) Math.round(clipped * 32000.0)));
                byteBuf[i * 2] = (byte) (pcm & 0xFF);
                byteBuf[i * 2 + 1] = (byte) ((pcm >> 8) & 0xFF);
            }

            try {
                line.write(byteBuf, 0, byteBuf.length);
            } catch (Exception e) {
                running = false;
            }
        }
    }

    private double nextBgmSample(BgmTrack track) {
        double bpm;
        switch (track) {
            case BOSS: bpm = 138.0; break;
            case EXPLORE_S3: bpm = 128.0; break;
            case EXPLORE_S2: bpm = 122.0; break;
            case EXPLORE: bpm = 112.0; break;
            case VICTORY: bpm = 112.0; break;
            case SANCTUM_S4: bpm = 86.0; break;
            default: bpm = 94.0; break;
        }
        double samplesPerStep = (SAMPLE_RATE * 60.0) / (bpm * 4.0);

        if (bgmStepSampleAccum <= 0.0) {
            triggerBgmStep(track, bgmStep);
            bgmStep = (bgmStep + 1) % 32;
            bgmStepSampleAccum += samplesPerStep;
        }
        bgmStepSampleAccum -= 1.0;

        double sample = 0.0;

        if (bassEnv > 0.001) {
            bassPhase += currentBassFreq / SAMPLE_RATE;
            if (bassPhase >= 1.0) bassPhase -= 1.0;
            double saw = 2.0 * bassPhase - 1.0;
            double sub = Math.sin(2.0 * Math.PI * bassPhase);
            double rawBass = saw * 0.65 + sub * 0.55;
            double cutoff = (track == BgmTrack.BOSS || track == BgmTrack.EXPLORE_S3) ? 0.19
                          : (track == BgmTrack.SANCTUM_S4 ? 0.08 : 0.13);
            bassFilter += cutoff * (rawBass - bassFilter);
            sample += bassFilter * bassEnv * 0.55;
            bassEnv *= (track == BgmTrack.MENU || track == BgmTrack.SANCTUM_S4) ? 0.99980 : 0.99935;
        }

        if (arpEnv > 0.001) {
            arpPhase += currentArpFreq / SAMPLE_RATE;
            if (arpPhase >= 1.0) arpPhase -= 1.0;
            double tri = 4.0 * Math.abs(arpPhase - 0.5) - 1.0;
            double pulse = (arpPhase < 0.35) ? 1.0 : -1.0;
            double lead = (track == BgmTrack.BOSS || track == BgmTrack.EXPLORE_S3)
                ? (tri * 0.50 + pulse * 0.50) : (tri * 0.80 + pulse * 0.20);
            sample += lead * arpEnv * 0.26;
            arpEnv *= (track == BgmTrack.MENU || track == BgmTrack.VICTORY || track == BgmTrack.SANCTUM_S4)
                ? 0.99968 : 0.99920;
        }

        if (track == BgmTrack.MENU || track == BgmTrack.VICTORY || track == BgmTrack.SANCTUM_S4) {
            padPhase1 += padFreq1 / SAMPLE_RATE;
            padPhase2 += padFreq2 / SAMPLE_RATE;
            padPhase3 += padFreq3 / SAMPLE_RATE;
            if (padPhase1 >= 1.0) padPhase1 -= 1.0;
            if (padPhase2 >= 1.0) padPhase2 -= 1.0;
            if (padPhase3 >= 1.0) padPhase3 -= 1.0;
            double pad = (Math.sin(2.0 * Math.PI * padPhase1)
                        + Math.sin(2.0 * Math.PI * padPhase2) * 0.85
                        + Math.sin(2.0 * Math.PI * padPhase3) * 0.75) / 3.0;
            sample += pad * (track == BgmTrack.SANCTUM_S4 ? 0.36 : 0.28);
        }

        if (kickEnv > 0.002) {
            double kFreq = 42.0 + 105.0 * kickEnv * kickEnv;
            kickPhase += kFreq / SAMPLE_RATE;
            if (kickPhase >= 1.0) kickPhase -= 1.0;
            sample += Math.sin(2.0 * Math.PI * kickPhase) * kickEnv * 0.62;
            kickEnv *= 0.9986;
        }

        if (snareEnv > 0.002) {
            double n = bgmNoise.nextDouble() * 2.0 - 1.0;
            sample += n * snareEnv * 0.32;
            snareEnv *= 0.9982;
        }

        if (hatEnv > 0.002) {
            double n = bgmNoise.nextDouble() * 2.0 - 1.0;
            sample += n * hatEnv * 0.14;
            hatEnv *= 0.9945;
        }

        return sample;
    }

    private void triggerBgmStep(BgmTrack track, int step) {
        if (track == BgmTrack.MENU) {
            if (step % 8 == 0) {
                int root = MENU_BASS[(step / 8) % MENU_BASS.length];
                currentBassFreq = midiToFreq(root);
                bassEnv = 0.85;
                padFreq1 = midiToFreq(root + 12);
                padFreq2 = midiToFreq(root + 15);
                padFreq3 = midiToFreq(root + 19);
            }
            int note = MENU_ARP[step % MENU_ARP.length];
            if (note > 0) { currentArpFreq = midiToFreq(note); arpEnv = 0.65; }
            if (step % 8 == 0) kickEnv = 0.45;
        } else if (track == BgmTrack.EXPLORE) {
            currentBassFreq = midiToFreq(S1_BASS[step % S1_BASS.length]);
            bassEnv = (step % 2 == 0) ? 0.88 : 0.58;
            int note = S1_ARP[step % S1_ARP.length];
            if (note > 0) { currentArpFreq = midiToFreq(note); arpEnv = 0.70; }
            if (step % 4 == 0) kickEnv = 0.76;
            if (step % 8 == 4) snareEnv = 0.58;
            if (step % 2 == 1) hatEnv = 0.48;
        } else if (track == BgmTrack.EXPLORE_S2) {
            int b = S2_BASS[step % S2_BASS.length];
            if (b > 0) { currentBassFreq = midiToFreq(b); bassEnv = 0.95; }
            int note = S2_ARP[step % S2_ARP.length];
            if (note > 0) { currentArpFreq = midiToFreq(note); arpEnv = 0.76; }
            if (step % 4 == 0 || step % 16 == 10) kickEnv = 0.88;
            if (step % 8 == 4) snareEnv = 0.75;
            hatEnv = (step % 2 == 1) ? 0.68 : 0.28;
        } else if (track == BgmTrack.EXPLORE_S3) {
            currentBassFreq = midiToFreq(S3_BASS[step % S3_BASS.length]);
            bassEnv = (step % 2 == 0) ? 0.94 : 0.70;
            int note = S3_ARP[step % S3_ARP.length];
            if (note > 0) { currentArpFreq = midiToFreq(note); arpEnv = 0.72; }
            if (step % 4 == 0 || step % 16 == 14) kickEnv = 0.84;
            if (step % 8 == 4) snareEnv = 0.70;
            hatEnv = (step % 2 == 0) ? 0.35 : 0.65;
        } else if (track == BgmTrack.SANCTUM_S4) {
            if (step % 8 == 0) {
                int root = S4_BASS[(step / 8) % S4_BASS.length];
                currentBassFreq = midiToFreq(root);
                bassEnv = 0.95;
                padFreq1 = midiToFreq(root + 12);
                padFreq2 = midiToFreq(root + 18); // Tritone / ominous sanctum tension
                padFreq3 = midiToFreq(root + 19);
            }
            int note = S4_ARP[step % S4_ARP.length];
            if (note > 0) { currentArpFreq = midiToFreq(note); arpEnv = 0.52; }
            // Detak jantung reaktor pelan
            if (step % 8 == 0 || step % 8 == 2) kickEnv = (step % 8 == 0) ? 0.78 : 0.45;
        } else if (track == BgmTrack.BOSS) {
            currentBassFreq = midiToFreq(BOSS_BASS[step % BOSS_BASS.length]);
            bassEnv = 1.0;
            int note = BOSS_ARP[step % BOSS_ARP.length];
            if (note > 0) { currentArpFreq = midiToFreq(note); arpEnv = (step % 2 == 0) ? 0.85 : 0.60; }
            if (step % 4 == 0 || step % 16 == 14) kickEnv = 1.0;
            if (step % 8 == 4) snareEnv = 0.88;
            hatEnv = (step % 2 == 0) ? 0.42 : 0.70;
        } else if (track == BgmTrack.VICTORY) {
            if (step % 8 == 0) {
                int chordIdx = (step / 8) % VICTORY_BASS.length;
                int root = VICTORY_BASS[chordIdx];
                currentBassFreq = midiToFreq(root);
                bassEnv = 0.85;
                int third = (chordIdx == 2) ? 15 : 16;
                padFreq1 = midiToFreq(root + 12);
                padFreq2 = midiToFreq(root + third);
                padFreq3 = midiToFreq(root + 19);
            }
            int note = VICTORY_ARP[step % VICTORY_ARP.length];
            if (note > 0) { currentArpFreq = midiToFreq(note); arpEnv = 0.78; }
            if (step % 4 == 0) kickEnv = 0.55;
            if (step % 8 == 4) snareEnv = 0.40;
        }
    }

    private static double midiToFreq(int midi) {
        return 440.0 * Math.pow(2.0, (midi - 69) / 12.0);
    }

    private void generateSfxBank() {
        sfxBank.put(Sfx.JUMP, synthSweep(0.11, 210, 520, 0.55, 0.0, 1));
        sfxBank.put(Sfx.DOUBLE_JUMP, synthDoubleJump());
        sfxBank.put(Sfx.DODGE, synthWhoosh(0.16, 480, 140, 0.58));

        sfxBank.put(Sfx.SLASH_HEAVY, synthSlash(0.18, 420, 95, 0.78, 0.42));
        sfxBank.put(Sfx.SLASH_FAST, synthSlash(0.10, 920, 260, 0.65, 0.35));
        sfxBank.put(Sfx.SHOOT_PLAYER, synthSweep(0.11, 1180, 290, 0.62, 0.12, 2));

        sfxBank.put(Sfx.SHIELD_ACTIVATE, synthChord(0.32, new double[] { 330, 495, 660 }, 0.65, true));
        sfxBank.put(Sfx.CHARGED_BEAM, synthBeam(0.34, 640, 140, 0.90));
        sfxBank.put(Sfx.PHASE_DASH, synthWhoosh(0.22, 1400, 220, 0.80));

        sfxBank.put(Sfx.HEAL_START, synthSweep(0.24, 320, 640, 0.48, 0.0, 0));
        sfxBank.put(Sfx.HEAL_COMPLETE, synthArpChime(new double[] { 523.25, 659.25, 783.99, 1046.5 }, 0.065, 0.65));

        sfxBank.put(Sfx.HIT_ENEMY, synthImpact(0.10, 260, 70, 0.78, 0.55));
        sfxBank.put(Sfx.HIT_PLAYER, synthImpact(0.18, 160, 42, 0.90, 0.65));
        sfxBank.put(Sfx.ENEMY_SHOOT, synthSweep(0.12, 760, 210, 0.52, 0.15, 2));
        sfxBank.put(Sfx.ENEMY_DEATH, synthExplosion(0.32, 220, 38, 0.82));

        sfxBank.put(Sfx.BOSS_TELEGRAPH, synthDoublePing(0.24, 880, 1175, 0.70));
        sfxBank.put(Sfx.BOSS_SLAM, synthExplosion(0.42, 130, 28, 0.95));
        sfxBank.put(Sfx.BOSS_LASER, synthBeam(0.42, 480, 95, 0.95));
        sfxBank.put(Sfx.BOSS_PHASE2, synthPhase2Roar());
        sfxBank.put(Sfx.BOSS_DEFEAT, synthBossDefeat());

        sfxBank.put(Sfx.CHECKPOINT, synthArpChime(new double[] { 440.0, 554.37, 659.25, 880.0 }, 0.09, 0.72));
        sfxBank.put(Sfx.PICKUP_SP, synthArpChime(new double[] { 659.25, 880.0, 1174.66 }, 0.055, 0.68));
        sfxBank.put(Sfx.GATE_OPEN, synthSweep(0.38, 110, 340, 0.72, 0.25, 1));
        sfxBank.put(Sfx.SECTOR_TRANSITION, synthSectorTransition());
        sfxBank.put(Sfx.PLAYER_DEATH, synthSweep(0.55, 390, 52, 0.85, 0.22, 2));

        sfxBank.put(Sfx.UI_MOVE, synthSweep(0.045, 740, 860, 0.36, 0.0, 0));
        sfxBank.put(Sfx.UI_CONFIRM, synthArpChime(new double[] { 587.33, 880.0 }, 0.055, 0.52));
        sfxBank.put(Sfx.UI_ERROR, synthSweep(0.16, 175, 110, 0.58, 0.0, 2));
    }

    private short[] synthSectorTransition() {
        short[] whoosh = synthWhoosh(0.45, 720, 110, 0.72);
        short[] chime = synthArpChime(new double[] { 293.66, 440.0, 587.33 }, 0.085, 0.58);
        int total = Math.max(whoosh.length, (int) (SAMPLE_RATE * 0.16) + chime.length);
        short[] out = new short[total];
        int offset = (int) (SAMPLE_RATE * 0.16);
        for (int i = 0; i < total; i++) {
            int val = 0;
            if (i < whoosh.length) val += whoosh[i];
            if (i >= offset && (i - offset) < chime.length) val += chime[i - offset];
            out[i] = (short) Math.max(-32767, Math.min(32767, val));
        }
        return out;
    }

    private short[] synthSweep(double dur, double fStart, double fEnd, double amp, double noiseAmt, int waveType) {
        int n = (int) (SAMPLE_RATE * dur);
        short[] out = new short[n];
        Random rng = new Random((long) (fStart * 100 + fEnd));
        double phase = 0.0;

        for (int i = 0; i < n; i++) {
            double t = (double) i / n;
            double freq = fStart + (fEnd - fStart) * t;
            phase += freq / SAMPLE_RATE;
            if (phase >= 1.0) phase -= 1.0;

            double osc;
            if (waveType == 0) osc = Math.sin(2.0 * Math.PI * phase);
            else if (waveType == 1) osc = 4.0 * Math.abs(phase - 0.5) - 1.0;
            else osc = 2.0 * phase - 1.0;

            double noise = (rng.nextDouble() * 2.0 - 1.0) * noiseAmt;
            double attack = Math.min(1.0, i / (SAMPLE_RATE * 0.005));
            double env = attack * Math.pow(1.0 - t, 1.45);
            out[i] = toSample((osc * (1.0 - noiseAmt) + noise) * env * amp);
        }
        return out;
    }

    private short[] synthDoubleJump() {
        int n = (int) (SAMPLE_RATE * 0.16);
        short[] out = new short[n];
        Random rng = new Random(77);
        double phase = 0.0;
        double lp = 0.0;

        for (int i = 0; i < n; i++) {
            double t = (double) i / n;
            double freq = 260 + 520 * t;
            phase += freq / SAMPLE_RATE;
            if (phase >= 1.0) phase -= 1.0;
            double tone = 4.0 * Math.abs(phase - 0.5) - 1.0;
            double jet = rng.nextDouble() * 2.0 - 1.0;
            lp += 0.25 * (jet - lp);
            double env = Math.min(1.0, i / 160.0) * Math.pow(1.0 - t, 1.3);
            out[i] = toSample((tone * 0.52 + lp * 0.65) * env * 0.68);
        }
        return out;
    }

    private short[] synthWhoosh(double dur, double fStart, double fEnd, double amp) {
        int n = (int) (SAMPLE_RATE * dur);
        short[] out = new short[n];
        Random rng = new Random(19);
        double lp = 0.0;
        double phase = 0.0;

        for (int i = 0; i < n; i++) {
            double t = (double) i / n;
            double freq = fStart + (fEnd - fStart) * t;
            phase += freq / SAMPLE_RATE;
            if (phase >= 1.0) phase -= 1.0;
            double nVal = rng.nextDouble() * 2.0 - 1.0;
            double cut = 0.08 + 0.30 * (1.0 - t);
            lp += cut * (nVal - lp);
            double env = Math.sin(Math.PI * t);
            out[i] = toSample((lp * 0.78 + Math.sin(2.0 * Math.PI * phase) * 0.28) * env * amp);
        }
        return out;
    }

    private short[] synthSlash(double dur, double fStart, double fEnd, double amp, double noiseAmt) {
        int n = (int) (SAMPLE_RATE * dur);
        short[] out = new short[n];
        Random rng = new Random(33);
        double phase = 0.0;
        double lp = 0.0;

        for (int i = 0; i < n; i++) {
            double t = (double) i / n;
            double freq = fStart * Math.pow(fEnd / fStart, t);
            phase += freq / SAMPLE_RATE;
            if (phase >= 1.0) phase -= 1.0;
            double saw = 2.0 * phase - 1.0;
            double nVal = rng.nextDouble() * 2.0 - 1.0;
            lp += 0.35 * (nVal - lp);
            double env = Math.min(1.0, i / 120.0) * Math.pow(1.0 - t, 1.6);
            out[i] = toSample((saw * (1.0 - noiseAmt) + lp * noiseAmt * 1.4) * env * amp);
        }
        return out;
    }

    private short[] synthImpact(double dur, double fStart, double fEnd, double amp, double noiseAmt) {
        int n = (int) (SAMPLE_RATE * dur);
        short[] out = new short[n];
        Random rng = new Random(101);
        double phase = 0.0;

        for (int i = 0; i < n; i++) {
            double t = (double) i / n;
            double freq = fStart * Math.pow(fEnd / fStart, Math.sqrt(t));
            phase += freq / SAMPLE_RATE;
            if (phase >= 1.0) phase -= 1.0;
            double body = Math.sin(2.0 * Math.PI * phase);
            double crack = (rng.nextDouble() * 2.0 - 1.0) * Math.pow(1.0 - t, 2.8);
            double env = Math.pow(1.0 - t, 1.8);
            out[i] = toSample((body * (1.0 - noiseAmt * 0.4) + crack * noiseAmt) * env * amp);
        }
        return out;
    }

    private short[] synthBeam(double dur, double fHigh, double fLow, double amp) {
        int n = (int) (SAMPLE_RATE * dur);
        short[] out = new short[n];
        Random rng = new Random(505);
        double p1 = 0.0, p2 = 0.0;

        for (int i = 0; i < n; i++) {
            double t = (double) i / n;
            double f1 = fHigh - (fHigh - fLow) * t * 0.65;
            double f2 = f1 * 0.502;
            p1 += f1 / SAMPLE_RATE;
            p2 += f2 / SAMPLE_RATE;
            if (p1 >= 1.0) p1 -= 1.0;
            if (p2 >= 1.0) p2 -= 1.0;

            double saw1 = 2.0 * p1 - 1.0;
            double saw2 = 2.0 * p2 - 1.0;
            double roar = rng.nextDouble() * 2.0 - 1.0;
            double attack = Math.min(1.0, i / 200.0);
            double release = (t > 0.72) ? ((1.0 - t) / 0.28) : 1.0;
            out[i] = toSample((saw1 * 0.38 + saw2 * 0.42 + roar * 0.24) * attack * release * amp);
        }
        return out;
    }

    private short[] synthExplosion(double dur, double fStart, double fEnd, double amp) {
        int n = (int) (SAMPLE_RATE * dur);
        short[] out = new short[n];
        Random rng = new Random(808);
        double phase = 0.0;
        double lp = 0.0;

        for (int i = 0; i < n; i++) {
            double t = (double) i / n;
            double freq = fStart * Math.pow(fEnd / fStart, t);
            phase += freq / SAMPLE_RATE;
            if (phase >= 1.0) phase -= 1.0;
            double sub = Math.sin(2.0 * Math.PI * phase);
            double raw = rng.nextDouble() * 2.0 - 1.0;
            lp += (0.28 * (1.0 - t * 0.7)) * (raw - lp);
            double env = Math.min(1.0, i / 120.0) * Math.pow(1.0 - t, 1.5);
            out[i] = toSample((sub * 0.58 + lp * 0.85) * env * amp);
        }
        return out;
    }

    private short[] synthChord(double dur, double[] freqs, double amp, boolean shimmer) {
        int n = (int) (SAMPLE_RATE * dur);
        short[] out = new short[n];
        double[] phases = new double[freqs.length];

        for (int i = 0; i < n; i++) {
            double t = (double) i / n;
            double sum = 0.0;
            for (int f = 0; f < freqs.length; f++) {
                double mod = shimmer ? (1.0 + 0.015 * Math.sin(2.0 * Math.PI * 14.0 * t)) : 1.0;
                phases[f] += (freqs[f] * mod) / SAMPLE_RATE;
                if (phases[f] >= 1.0) phases[f] -= 1.0;
                sum += Math.sin(2.0 * Math.PI * phases[f]);
            }
            double attack = Math.min(1.0, i / 400.0);
            double env = attack * Math.pow(1.0 - t, 1.3);
            out[i] = toSample((sum / freqs.length) * env * amp);
        }
        return out;
    }

    private short[] synthArpChime(double[] notes, double stepDur, double amp) {
        int stepSamples = (int) (SAMPLE_RATE * stepDur);
        int total = stepSamples * notes.length + (int) (SAMPLE_RATE * 0.14);
        short[] out = new short[total];

        for (int idx = 0; idx < notes.length; idx++) {
            int start = idx * stepSamples;
            int noteLen = (int) (SAMPLE_RATE * (stepDur + 0.13));
            double phase = 0.0;
            double freq = notes[idx];
            for (int i = 0; i < noteLen && (start + i) < total; i++) {
                double t = (double) i / noteLen;
                phase += freq / SAMPLE_RATE;
                if (phase >= 1.0) phase -= 1.0;
                double tri = 4.0 * Math.abs(phase - 0.5) - 1.0;
                double sin = Math.sin(2.0 * Math.PI * phase);
                double env = Math.min(1.0, i / 120.0) * Math.pow(1.0 - t, 1.8);
                int mixed = out[start + i] + toSample((tri * 0.45 + sin * 0.55) * env * amp * 0.72);
                out[start + i] = (short) Math.max(-32767, Math.min(32767, mixed));
            }
        }
        return out;
    }

    private short[] synthDoublePing(double dur, double f1, double f2, double amp) {
        int n = (int) (SAMPLE_RATE * dur);
        short[] out = new short[n];
        int mid = n / 2;
        double phase = 0.0;

        for (int i = 0; i < n; i++) {
            boolean second = i >= mid;
            double localT = (double) (second ? (i - mid) : i) / mid;
            double freq = second ? f2 : f1;
            phase += freq / SAMPLE_RATE;
            if (phase >= 1.0) phase -= 1.0;
            double env = Math.min(1.0, localT * 18.0) * Math.pow(1.0 - localT, 1.6);
            out[i] = toSample((Math.sin(2.0 * Math.PI * phase) * 0.75 + (2.0 * phase - 1.0) * 0.25) * env * amp);
        }
        return out;
    }

    private short[] synthPhase2Roar() {
        int n = (int) (SAMPLE_RATE * 0.75);
        short[] out = new short[n];
        Random rng = new Random(999);
        double p1 = 0.0, p2 = 0.0, lp = 0.0;

        for (int i = 0; i < n; i++) {
            double t = (double) i / n;
            double f1 = 90 + 420 * t;
            double f2 = 62 + 180 * t;
            p1 += f1 / SAMPLE_RATE;
            p2 += f2 / SAMPLE_RATE;
            if (p1 >= 1.0) p1 -= 1.0;
            if (p2 >= 1.0) p2 -= 1.0;
            double raw = rng.nextDouble() * 2.0 - 1.0;
            lp += 0.22 * (raw - lp);
            double env = Math.min(1.0, t * 8.0) * Math.pow(1.0 - t, 0.9);
            out[i] = toSample(((2.0 * p1 - 1.0) * 0.42 + Math.sin(2.0 * Math.PI * p2) * 0.45 + lp * 0.35) * env * 0.90);
        }
        return out;
    }

    private short[] synthBossDefeat() {
        int n = (int) (SAMPLE_RATE * 0.95);
        short[] out = new short[n];
        short[] boom = synthExplosion(0.65, 180, 26, 0.95);
        short[] chime = synthArpChime(new double[] { 392.0, 493.88, 587.33, 783.99 }, 0.095, 0.75);
        for (int i = 0; i < n; i++) {
            int val = 0;
            if (i < boom.length) val += boom[i];
            int cIdx = i - (int) (SAMPLE_RATE * 0.22);
            if (cIdx >= 0 && cIdx < chime.length) val += chime[cIdx];
            out[i] = (short) Math.max(-32767, Math.min(32767, val));
        }
        return out;
    }

    private static short toSample(double value) {
        double clamped = Math.max(-1.0, Math.min(1.0, Math.tanh(value)));
        return (short) Math.round(clamped * 32000.0);
    }
}