package com.itmecasey.anvil.forge.dev;

import java.io.IOException;
import java.nio.file.Path;
import java.text.ParseException;
import jdk.jfr.Configuration;
import jdk.jfr.Recording;

/** A recording of only the part being measured, so loading and warming up are not in the profile. */
final class Recorder {
    private static Recording recording;

    private Recorder() {
    }

    static void start() {
        try {
            recording = new Recording(Configuration.getConfiguration("profile"));
            recording.start();
        } catch (IOException | ParseException e) {
            throw new IllegalStateException(e);
        }
    }

    static void stop(String name) {
        try {
            recording.stop();
            recording.dump(Path.of(System.getenv("ANVIL_BENCH_OUT"), name + ".jfr"));
            recording.close();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
