package edu.cnu.mdi.spins.view;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** The experiments shipped as {@code /labs/lab-1.json}, {@code lab-2.json} and so on. */
final class Labs {

    private Labs() {
    }

    /** All labs, in teaching order. */
    static List<Setup> load() {
        List<Setup> labs = new ArrayList<>();
        for (int number = 1; ; number++) {
            try (InputStream in = Labs.class.getResourceAsStream("/labs/lab-" + number + ".json")) {
                if (in == null) {
                    return List.copyOf(labs);
                }
                labs.add(Setup.parse(new String(in.readAllBytes(), StandardCharsets.UTF_8)));
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
    }
}
