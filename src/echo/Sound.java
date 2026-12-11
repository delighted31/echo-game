package echo;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.SourceDataLine;

/** Tiny synthesiser, so the project needs no audio files. */
final class Sound {
    private static final int RATE = 22050;

    private Sound() { }

    /** Plays a tone that slides from one pitch to another and fades out. */
    static void sweep(double fromHz, double toHz, int millis) {
        Thread thread = new Thread(() -> {
            int samples = RATE * millis / 1000;
            byte[] data = new byte[samples];
            double phase = 0;
            for (int i = 0; i < samples; i++) {
                double t = (double) i / samples;
                phase += 2 * Math.PI * (fromHz + (toHz - fromHz) * t) / RATE;
                data[i] = (byte) (Math.sin(phase) * 50 * (1 - t));
            }
            AudioFormat format = new AudioFormat(RATE, 8, 1, true, false);
            try (SourceDataLine line = AudioSystem.getSourceDataLine(format)) {
                line.open(format);
                line.start();
                line.write(data, 0, data.length);
                line.drain();
            } catch (Exception ignored) {
                // No sound device: keep playing silently.
            }
        });
        thread.setDaemon(true);
        thread.start();
    }
}
