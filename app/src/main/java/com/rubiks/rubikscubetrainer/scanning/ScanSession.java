package com.rubiks.rubikscubetrainer.scanning;

import java.util.ArrayList;
import java.util.regex.Pattern;

final class ScanSession {
    static final String[] FACES = {"front", "left", "back", "right", "top", "bottom"};
    private static final Pattern FACE_COLORS = Pattern.compile("[ROYGBW]{9}");
    private final ArrayList<String> samples = new ArrayList<>();

    int size() { return samples.size(); }
    ArrayList<String> snapshot() { return new ArrayList<>(samples); }

    void back() {
        if (!samples.isEmpty()) samples.remove(samples.size() - 1);
    }

    static boolean hasRecognizedStickers(String sample) {
        return sample != null && FACE_COLORS.matcher(sample).matches();
    }

    String capture(String sample) {
        if (samples.size() == FACES.length) return "All faces are captured.";
        if (!hasRecognizedStickers(sample))
            return "Hold still with one sticker inside each square. Try brighter, even light.";
        for (String saved : samples) {
            if (saved.charAt(4) == sample.charAt(4))
                return "That center color is already saved. Turn the whole cube to the next face.";
        }
        samples.add(sample);
        return null;
    }
}
