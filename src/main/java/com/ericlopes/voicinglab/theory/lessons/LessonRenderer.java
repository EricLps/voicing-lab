package com.ericlopes.voicinglab.theory.lessons;

import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Resolves raw cards for a key. In texts, <code>{k}</code> is the tonic and <code>{b7}</code> the name of that
 * degree. In degrees, {@code !} pins the card to C, {@code |} separates chords and {@code ^} requires the bass.
 */
public final class LessonRenderer {

    private static final Pattern PLACEHOLDER = Pattern.compile("\\{([^}]*)}");
    /** Groups whose average step is at most this many semitones are heard as a scale. */
    private static final double MAX_SCALE_STEP = 2.2;

    private LessonRenderer() {
    }

    public static RenderedCard render(LessonCard card, int keyPc) {
        boolean fixed = card.isFixedToC();
        int key = fixed ? 0 : Math.floorMod(keyPc, 12);
        List<RenderedExample> examples = card.examples().stream().map(e -> renderExample(e, key)).toList();
        Challenge raw = card.challenge();
        RenderedChallenge challenge = raw == null ? null : new RenderedChallenge(
                text(raw.prompt(), key),
                DegreeSpeller.tones(key, DegreeSpeller.keyName(key), raw.degrees().replaceAll("[!^]", "")),
                raw.degrees().contains("^"));
        return new RenderedCard(text(card.title(), key), text(card.text(), key),
                card.tip() == null ? "" : text(card.tip(), key), key, fixed, examples, challenge);
    }

    /** Replaces every placeholder of {@code raw}; an unknown one is a content error and throws. */
    public static String text(String raw, int keyPc) {
        Matcher matcher = PLACEHOLDER.matcher(raw);
        return matcher.replaceAll(m -> Matcher.quoteReplacement("k".equals(m.group(1))
                ? DegreeSpeller.keyName(keyPc)
                : DegreeSpeller.nameOf(keyPc, m.group(1))));
    }

    private static RenderedExample renderExample(LessonExample example, int key) {
        List<String> groups = Arrays.stream(example.degrees().replace("!", "").split("\\|"))
                .map(String::trim).toList();
        List<List<LessonTone>> chords = DegreeSpeller.sequence(key, DegreeSpeller.keyName(key), groups);
        PlaybackStyle style = chords.size() > 1 ? PlaybackStyle.SEQUENCE
                : isScale(chords.get(0)) ? PlaybackStyle.SCALE : PlaybackStyle.CHORD;
        return new RenderedExample(text(example.label(), key), text(example.caption(), key), chords, style);
    }

    private static boolean isScale(List<LessonTone> tones) {
        int last = tones.size() - 1;
        return last == 1
                || (last > 1 && (tones.get(last).midi() - tones.get(0).midi()) / (double) last <= MAX_SCALE_STEP);
    }
}
