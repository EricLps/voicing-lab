package com.ericlopes.voicinglab.theory.lessons;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

import java.io.StringReader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Checks the lesson file: it resolves in every key, and the music does what the words around it say. */
class LessonContentTest {

    private static final LessonCatalog CATALOG = LessonCatalog.get();

    /** Semitones above the root for every chord suffix the lessons use as an example name. */
    private static final Map<String, Set<Integer>> CHORDS = Map.ofEntries(
            Map.entry("", Set.of(0, 4, 7)), Map.entry(" maior", Set.of(0, 4, 7)),
            Map.entry("m", Set.of(0, 3, 7)), Map.entry(" menor", Set.of(0, 3, 7)),
            Map.entry(" diminuto", Set.of(0, 3, 6)), Map.entry("°", Set.of(0, 3, 6)),
            Map.entry(" aumentado", Set.of(0, 4, 8)), Map.entry("°7", Set.of(0, 3, 6, 9)),
            Map.entry("sus2", Set.of(0, 2, 7)), Map.entry("sus4", Set.of(0, 5, 7)),
            Map.entry("(add9)", Set.of(0, 2, 4, 7)), Map.entry("6", Set.of(0, 4, 7, 9)),
            Map.entry("6(9)", Set.of(0, 2, 4, 7, 9)), Map.entry("7M", Set.of(0, 4, 7, 11)),
            Map.entry("7", Set.of(0, 4, 7, 10)), Map.entry("m7", Set.of(0, 3, 7, 10)),
            Map.entry("m7(b5)", Set.of(0, 3, 6, 10)), Map.entry("7M(9)", Set.of(0, 2, 4, 7, 11)),
            Map.entry("7M(#11)", Set.of(0, 4, 6, 7, 11)), Map.entry("7M(13)", Set.of(0, 4, 7, 9, 11)),
            Map.entry("m7(9)", Set.of(0, 2, 3, 7, 10)), Map.entry("m11", Set.of(0, 2, 3, 5, 7, 10)),
            Map.entry("m7(13)", Set.of(0, 3, 7, 9, 10)), Map.entry("7(9)", Set.of(0, 2, 4, 7, 10)),
            Map.entry("7(13)", Set.of(0, 4, 7, 9, 10)), Map.entry("7(b9)", Set.of(0, 1, 4, 7, 10)),
            Map.entry("7(#9)", Set.of(0, 3, 4, 7, 10)), Map.entry("7(b13)", Set.of(0, 4, 7, 8, 10)),
            Map.entry("7(4/9)", Set.of(0, 2, 5, 7, 10)), Map.entry("7(#11)", Set.of(0, 4, 6, 7, 10)),
            Map.entry("7(#9/b13)", Set.of(0, 3, 4, 7, 8, 10)), Map.entry("7(b9/13)", Set.of(0, 1, 4, 7, 9, 10)),
            Map.entry("7(9/#11/13)", Set.of(0, 2, 4, 6, 7, 9, 10)), Map.entry("7alt", Set.of(0, 3, 4, 7, 8, 10)),
            Map.entry("m7M(9)", Set.of(0, 2, 3, 7, 11)));

    private static final Map<String, Integer> INTERVALS = Map.ofEntries(
            Map.entry("Segunda maior", 2), Map.entry("Terça menor", 3), Map.entry("Terça maior", 4),
            Map.entry("Quarta justa", 5), Map.entry("Trítono", 6), Map.entry("Quinta justa", 7),
            Map.entry("Quinta", 7), Map.entry("Sexta maior", 9), Map.entry("Sétima menor", 10),
            Map.entry("Sétima maior", 11), Map.entry("Segunda menor", 1), Map.entry("Meio tom", 1),
            Map.entry("Tônica", 0));

    private interface ExampleCheck {
        void check(String where, LessonExample raw, RenderedExample example);
    }

    private static void eachExample(int key, ExampleCheck check) {
        for (Lesson lesson : CATALOG.lessons()) {
            for (int c = 0; c < lesson.cards().size(); c++) {
                LessonCard card = lesson.cards().get(c);
                RenderedCard rendered = LessonRenderer.render(card, key);
                for (int e = 0; e < card.examples().size(); e++) {
                    LessonExample raw = card.examples().get(e);
                    check.check(lesson.id() + " card " + c + " \"" + raw.label() + "\"", raw,
                            rendered.examples().get(e));
                }
            }
        }
    }

    @Test
    void catalogHasTheWholeCourse() {
        assertEquals(24, CATALOG.size());
        assertEquals(130, CATALOG.lessons().stream().mapToInt(l -> l.cards().size()).sum());
        assertEquals(List.of("Base", "Harmonia", "Cor", "Movimento"),
                CATALOG.levels().stream().map(LessonLevel::name).toList());
        CATALOG.levels().forEach(level -> assertEquals(6, level.lessons().size()));
        for (Lesson lesson : CATALOG.lessons()) {
            assertEquals(lesson, CATALOG.lesson(lesson.index()));
            assertEquals(lesson, CATALOG.byId(lesson.id()).orElseThrow());
            assertTrue(lesson.cards().stream().anyMatch(c -> c.challenge() != null), lesson.id());
        }
    }

    @Test
    void everyCardResolvesInEveryKey() {
        for (Lesson lesson : CATALOG.lessons()) {
            for (LessonCard raw : lesson.cards()) {
                for (int key = 0; key < 12; key++) {
                    RenderedCard card = LessonRenderer.render(raw, key);
                    List<String> texts = new ArrayList<>(List.of(card.title(), card.text(), card.tip()));
                    List<LessonTone> tones = new ArrayList<>();
                    for (RenderedExample example : card.examples()) {
                        texts.add(example.label());
                        texts.add(example.caption());
                        example.chords().forEach(tones::addAll);
                        assertFalse(example.schedule().isEmpty());
                    }
                    if (card.hasChallenge()) {
                        texts.add(card.challenge().prompt());
                        tones.addAll(card.challenge().tones());
                    }
                    String where = lesson.id() + " \"" + raw.title() + "\" in " + key;
                    for (String text : texts) {
                        assertNotNull(text, where);
                        assertFalse(text.contains("{") || text.contains("}") || text.contains("—"), where + ": " + text);
                    }
                    for (LessonTone tone : tones) {
                        assertTrue(tone.midi() >= 41 && tone.midi() <= 76, where + ": " + tone);
                        assertEquals(nameToPc(tone.name()), tone.pc(), where);
                    }
                    assertEquals(raw.isFixedToC() ? 0 : key, card.keyPc());
                }
            }
        }
    }

    @Test
    void statedDistancesMatchTheNotes() {
        List<Executable> checks = new ArrayList<>();
        Pattern plain = Pattern.compile("(?:^|, )(\\d+) semitons$");
        Pattern stacked = Pattern.compile("^(\\d) \\+ (\\d)(?: semitons)?$");
        eachExample(0, (where, raw, example) -> {
            List<LessonTone> tones = example.chords().get(0);
            for (String text : List.of(raw.label(), raw.caption())) {
                Matcher m = plain.matcher(text);
                if (m.find() && !stacked.matcher(text).find()) {
                    int distance = tones.get(1).midi() - tones.get(0).midi();
                    checks.add(() -> assertEquals(Integer.parseInt(m.group(1)), distance, where));
                }
                Matcher s = stacked.matcher(text);
                if (s.find()) {
                    List<Integer> steps = List.of(tones.get(1).midi() - tones.get(0).midi(),
                            tones.get(2).midi() - tones.get(1).midi());
                    checks.add(() -> assertEquals(
                            List.of(Integer.parseInt(s.group(1)), Integer.parseInt(s.group(2))), steps, where));
                }
            }
            if (example.chords().size() == 1 && tones.size() == 2) {
                for (String text : List.of(raw.label(), raw.caption())) {
                    Integer expected = INTERVALS.get(text);
                    if (expected != null) {
                        checks.add(() -> assertEquals(expected,
                                tones.get(1).midi() - tones.get(0).midi(), where + " " + text));
                    }
                }
            }
        });
        assertTrue(checks.size() >= 25, "claims found: " + checks.size());
        assertAll(checks);
    }

    /** Examples named after a chord, such as {k}7(b9), hold exactly that chord; only the fifth may be missing. */
    @Test
    void chordNamesMatchTheNotes() {
        List<Executable> checks = new ArrayList<>();
        Pattern named = Pattern.compile("^\\{([^}]+)}(.*)$");
        for (int key : new int[]{0, 6, 9}) {
            eachExample(key, (where, raw, example) -> {
                if (example.chords().size() > 1) {
                    return;
                }
                for (String text : List.of(raw.label(), raw.caption())) {
                    Matcher m = named.matcher(text);
                    boolean label = text.equals(raw.label());
                    if (!m.matches() || !CHORDS.containsKey(m.group(2)) || example.style() == PlaybackStyle.SCALE
                            || example.chords().get(0).size() < 3 || (!label && m.group(2).isEmpty())) {
                        continue;
                    }
                    int root = "k".equals(m.group(1)) ? 0 : DegreeSpeller.semitones(m.group(1));
                    checks.add(() -> assertChord(where + " as " + text,
                            example.chords().get(0), Math.floorMod(key + root, 12), m.group(2)));
                }
            });
        }
        assertTrue(checks.size() >= 150, "claims found: " + checks.size());
        assertAll(checks);
    }

    /** Bare suffixes used as labels, such as m7(9) or sus4, are built on the tonic. */
    @Test
    void bareSuffixesMatchTheNotes() {
        List<Executable> checks = new ArrayList<>();
        eachExample(0, (where, raw, example) -> {
            if (example.chords().size() == 1 && !raw.label().isEmpty() && CHORDS.containsKey(raw.label())) {
                checks.add(() -> assertChord(where, example.chords().get(0), 0, raw.label()));
            }
        });
        assertTrue(checks.size() >= 15, "claims found: " + checks.size());
        assertAll(checks);
    }

    /** Labels or captions written as roman numerals describe each chord: root, third and seventh. */
    @Test
    void romanNumeralsMatchTheChords() {
        List<Executable> checks = new ArrayList<>();
        Pattern numeral = Pattern.compile("^([b#]?)(III|II|IV|I|VII|VI|V|iii|ii|iv|i|vii|vi|v)(°|7M|7)?$");
        eachExample(0, (where, raw, example) -> {
            if (raw.caption().endsWith("{4}m7")) {
                return; // Counted from {4}, the minor chord it resolves to; its names are checked below.
            }
            for (String text : List.of(raw.label(), raw.caption())) {
                List<Matcher> tokens = Arrays.stream(
                                text.replaceAll(" em \\{k}$| menor$|:.*$", "").split("[ ,]+| e "))
                        .filter(t -> !t.isEmpty() && !"e".equals(t)).map(numeral::matcher).toList();
                if (tokens.isEmpty() || !tokens.stream().allMatch(Matcher::matches)
                        || tokens.size() != example.chords().size()) {
                    continue;
                }
                for (int i = 0; i < tokens.size(); i++) {
                    Matcher token = tokens.get(i);
                    List<LessonTone> chord = example.chords().get(i);
                    checks.add(() -> assertNumeral(where + " as " + text, token, chord));
                }
            }
        });
        assertTrue(checks.size() >= 70, "claims found: " + checks.size());
        assertAll(checks);
    }

    /** Captions that list chord names, such as "{2}m7, {5}7, {k}7M", name each chord of the sequence. */
    @Test
    void listedChordNamesMatchTheSequence() {
        List<Executable> checks = new ArrayList<>();
        Pattern named = Pattern.compile("\\{([^}]+)}([^{ ]*)");
        eachExample(0, (where, raw, example) -> {
            List<String> parts = List.of(raw.caption().split(", "));
            if (parts.size() < 2 || parts.size() != example.chords().size()
                    || !parts.stream().allMatch(p -> named.matcher(p).matches())
                    || parts.stream().allMatch(p -> p.endsWith("}"))) {
                return;
            }
            for (int i = 0; i < parts.size(); i++) {
                Matcher m = named.matcher(parts.get(i));
                assertTrue(m.matches());
                int root = "k".equals(m.group(1)) ? 0 : DegreeSpeller.semitones(m.group(1));
                List<LessonTone> chord = example.chords().get(i);
                checks.add(() -> assertChord(where, chord, root % 12, m.group(2)));
            }
        });
        assertTrue(checks.size() >= 9, "claims found: " + checks.size());
        assertAll(checks);
    }

    private static void assertNumeral(String where, Matcher token, List<LessonTone> chord) {
        String upper = token.group(2).toUpperCase(java.util.Locale.ROOT);
        int root = Map.of("I", 0, "II", 2, "III", 4, "IV", 5, "V", 7, "VI", 9, "VII", 11).get(upper)
                + ("b".equals(token.group(1)) ? -1 : "#".equals(token.group(1)) ? 1 : 0);
        Set<Integer> intervals = intervals(chord, root);
        boolean minor = !upper.equals(token.group(2)) || "°".equals(token.group(3));
        String description = where + ", " + token.group() + " " + chord;
        assertTrue(intervals.contains(0), description);
        assertTrue(intervals.contains(minor ? 3 : 4), description);
        if ("°".equals(token.group(3))) {
            assertTrue(intervals.contains(6), description);
        } else if (token.group(3) != null) {
            assertTrue(intervals.contains("7M".equals(token.group(3)) ? 11 : 10), description);
        }
    }

    /** Lists of names such as "{1}, {7M}, {6}" follow the lowest or the highest notes of the chords. */
    @Test
    void namedLinesMatchAnOuterVoice() {
        List<Executable> checks = new ArrayList<>();
        for (int key : new int[]{0, 7}) {
            eachExample(key, (where, raw, example) -> {
                if (example.chords().size() > 2 && raw.caption().matches("\\{[^}]+}(, \\{[^}]+})+")) {
                    List<String> line = List.of(example.caption().split(", "));
                    List<String> bass = example.chords().stream().map(c -> c.get(0).name()).toList();
                    List<String> top = example.chords().stream().map(c -> c.get(c.size() - 1).name()).toList();
                    checks.add(() -> assertTrue(line.equals(bass) || line.equals(top), where + " " + line));
                }
            });
        }
        assertTrue(checks.size() >= 6, "claims found: " + checks.size());
        assertAll(checks);
    }

    /** Examples about moving little, or about a bass that walks, really do so when played. */
    @Test
    void smoothExamplesDoNotJump() {
        for (int key = 0; key < 12; key++) {
            assertMaxMove(key, "t8", 3, "Ligado", 3);
            assertMaxMove(key, "t18", 0, "Conduzido", 3);
            assertMaxMove(key, "t18", 2, "3 e 7 no ii V I", 1);
            assertMaxMove(key, "t7", 2, "Resolvendo", 2);
            assertMaxMove(key, "t9", 3, "vii° e I", 2);
            assertMaxMove(key, "t11", 2, "Só o trítono resolvendo", 1);
            assertBassSteps(key, "t12", 3, "Descendo", -2, -1);
            assertBassSteps(key, "t12", 3, "Subindo", 1, 2);
            assertBassSteps(key, "t16", 3, "Descendo meio tom", -1, -1);
            assertBassSteps(key, "t19", 4, "Substituto", -1, -1);
            assertBassSteps(key, "t20", 2, "Com", 1, 1);
            assertBassSteps(key, "t20", 2, "Entre IV e V", 1, 1);
            assertBassSteps(key, "t20", 3, "iii bIII° ii", -1, -1);
            assertBassSteps(key, "t21", 2, "Final heroico", 2, 2);
            List<List<LessonTone>> falling = chords(key, "t18", 4, "Topo descendo");
            for (int i = 1; i < falling.size(); i++) {
                assertTrue(top(falling.get(i)) < top(falling.get(i - 1)), "key " + key);
            }
            List<List<LessonTone>> held = chords(key, "t18", 4, "Topo parado");
            assertEquals(1, held.stream().map(LessonContentTest::top).distinct().count(), "key " + key);
        }
    }

    @Test
    void examsPointAtTheTopicOfTheLesson() {
        assertEquals("quinta justa", detail("t6", 0));
        assertEquals("quarta justa", detail("t6", 1));
        assertEquals("Menor melódica", detail("t5", 2));
        assertEquals(List.of("sus2", "(add9)", "6(9)", "7(4/9)"),
                CATALOG.byId("t14").orElseThrow().exam().topics().stream()
                        .map(t -> t.kind().details().get(t.detail())).toList());
        assertEquals("7(#9/b13)", detail("t16", 4));
        assertEquals("m11", detail("t17", 1));
        assertEquals("7M(#11)", detail("t17", 2));
        assertEquals("Blues", detail("t23", 2));
    }

    @Test
    void placeholdersAndStylesFollowTheKey() {
        assertEquals("Eb e Bb", LessonRenderer.text("{k} e {5}", 3));
        assertThrows(IllegalArgumentException.class, () -> LessonRenderer.text("{10}", 0));
        assertEquals(PlaybackStyle.SCALE, example("t3", 0, "Escala de {k}").style());
        assertEquals(PlaybackStyle.CHORD, example("t7", 0, "{k} maior").style());
        RenderedExample sequence = example("t7", 1, "Um para o outro");
        assertEquals(PlaybackStyle.SEQUENCE, sequence.style());
        assertEquals(RenderedExample.CHORD_GAP_MS, sequence.schedule().get(3).startMs());
        assertEquals(1, sequence.schedule().get(3).chordIndex());
        assertEquals(300, example("t3", 0, "Escala de {k}").schedule().get(1).startMs());
    }

    @Test
    void brokenCataloguesAreRejected() {
        String card = "{\"title\":\"a\",\"text\":\"%s\",\"examples\":[{\"label\":\"a\",\"degrees\":\"%s\","
                + "\"caption\":\"\"}],\"tip\":\"\"}";
        String lesson = "{\"levels\":[\"A\"],\"lessons\":[{\"id\":\"t1\",\"level\":\"A\",\"title\":\"\","
                + "\"subtitle\":\"\",\"examGoal\":1,\"exam\":[{\"kind\":\"%s\",\"detail\":%d}],\"cards\":[%s]}]}";
        assertEquals(1, parse(lesson.formatted("notas", 0, card.formatted("{k}", "1 3"))).size());
        for (String bad : List.of(
                lesson.formatted("notas", 0, card.formatted("{x}", "1 3")),
                lesson.formatted("notas", 0, card.formatted("", "1 10")),
                lesson.formatted("nada", 0, card.formatted("", "1")),
                lesson.formatted("notas", 4, card.formatted("", "1")),
                "{}", "[]", "")) {
            assertThrows(RuntimeException.class, () -> parse(bad), bad);
        }
    }

    // --- helpers ---

    private static LessonCatalog parse(String json) {
        return LessonCatalog.parse(new StringReader(json));
    }

    private static String detail(String lesson, int topic) {
        ExamSpec.Topic t = CATALOG.byId(lesson).orElseThrow().exam().topics().get(topic);
        return t.kind().details().get(t.detail());
    }

    private static RenderedExample example(String lesson, int card, String label) {
        LessonCard raw = CATALOG.byId(lesson).orElseThrow().cards().get(card);
        int index = raw.examples().stream().map(LessonExample::label).toList().indexOf(label);
        return LessonRenderer.render(raw, 0).examples().get(index);
    }

    private static List<List<LessonTone>> chords(int key, String lesson, int card, String label) {
        LessonCard raw = CATALOG.byId(lesson).orElseThrow().cards().get(card);
        int index = raw.examples().stream().map(LessonExample::label).toList().indexOf(label);
        return LessonRenderer.render(raw, key).examples().get(index).chords();
    }

    private static void assertMaxMove(int key, String lesson, int card, String label, int max) {
        List<List<LessonTone>> chords = chords(key, lesson, card, label);
        for (int c = 1; c < chords.size(); c++) {
            for (int v = 0; v < chords.get(c).size(); v++) {
                int move = Math.abs(chords.get(c).get(v).midi() - chords.get(c - 1).get(v).midi());
                assertTrue(move <= max, lesson + " " + label + " in key " + key + " moves " + move);
            }
        }
    }

    private static void assertBassSteps(int key, String lesson, int card, String label, int min, int max) {
        List<List<LessonTone>> chords = chords(key, lesson, card, label);
        for (int c = 1; c < chords.size(); c++) {
            int move = chords.get(c).get(0).midi() - chords.get(c - 1).get(0).midi();
            assertTrue(move >= min && move <= max, lesson + " " + label + " in key " + key + " moves " + move);
        }
    }

    private static int top(List<LessonTone> chord) {
        return chord.get(chord.size() - 1).midi();
    }

    private static Set<Integer> intervals(List<LessonTone> chord, int root) {
        return chord.stream().map(t -> Math.floorMod(t.midi() - root, 12)).collect(Collectors.toCollection(TreeSet::new));
    }

    private static void assertChord(String where, List<LessonTone> tones, int rootPc, String suffix) {
        Set<Integer> actual = intervals(tones, rootPc);
        Set<Integer> full = new TreeSet<>(CHORDS.get(suffix));
        if (suffix.contains("#11") || suffix.contains("13") || suffix.contains("alt")) {
            // Larger dominants and lydian chords usually carry the natural ninth without writing it.
            if (actual.contains(2)) {
                full.add(2);
            }
        }
        Set<Integer> withoutFifth = new TreeSet<>(full);
        withoutFifth.remove(7);
        assertTrue(actual.equals(full) || (full.size() > 3 && actual.equals(withoutFifth)),
                where + ": expected " + full + " but was " + actual);
    }

    private static int nameToPc(String name) {
        int pc = new int[]{9, 11, 0, 2, 4, 5, 7}[name.charAt(0) - 'A'];
        for (char c : name.substring(1).toCharArray()) {
            pc += c == '#' ? 1 : -1;
        }
        return Math.floorMod(pc, 12);
    }
}
