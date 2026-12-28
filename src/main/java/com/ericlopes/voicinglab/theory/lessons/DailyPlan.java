package com.ericlopes.voicinglab.theory.lessons;

import com.ericlopes.voicinglab.theory.CurriculumCatalog;
import com.ericlopes.voicinglab.theory.CurriculumCatalog.LessonModule;
import com.ericlopes.voicinglab.theory.ModeId;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * Short training session for today, worked out from what the user has really done.
 *
 * @param items         what to do, in order
 * @param voicingLesson voicing lesson in progress, or the next one to start
 * @param resumed       false when the user never studied {@code voicingLesson}
 */
public record DailyPlan(List<Item> items, LessonModule voicingLesson, boolean resumed) {

    private static final int TRAIL_CHORDS = 3;

    /** Where an item leads. */
    public enum Target {
        THEORY_LESSON(ModeId.THEORY),
        MIXED_EXERCISES(ModeId.EXERCISES),
        VOICING_LESSON(ModeId.LESSONS),
        TRAIL(ModeId.WORKOUT),
        EAR(ModeId.EAR);

        private final ModeId mode;

        Target(ModeId mode) {
            this.mode = mode;
        }

        public ModeId mode() {
            return mode;
        }
    }

    /**
     * One activity.
     *
     * @param lesson index of the theory lesson, or -1
     * @param chord  first trail chord to practise, or null
     */
    public record Item(Target target, String title, String reason, int minutes, int lesson, ChordKey chord) {
    }

    public DailyPlan {
        items = List.copyOf(items);
    }

    public int minutes() {
        return items.stream().mapToInt(Item::minutes).sum();
    }

    /**
     * @param finishedVoicings ids of the voicing lessons marked as done
     * @param lastVoicing      id of the voicing lesson last studied, or empty
     */
    public static DailyPlan of(LessonCatalog catalog, TheoryProgress theory, ChordMastery mastery,
                               Collection<String> finishedVoicings, String lastVoicing) {
        List<LessonModule> modules = CurriculumCatalog.lessonModules();
        LessonModule last = modules.stream().filter(m -> m.id().equals(lastVoicing)).findFirst().orElse(null);
        LessonModule current = last != null && !finishedVoicings.contains(last.id()) ? last
                : modules.stream().filter(m -> !finishedVoicings.contains(m.id())).findFirst()
                .orElse(last == null ? modules.get(0) : last);
        boolean resumed = current == last;

        List<Item> items = new ArrayList<>();
        items.add(theoryItem(catalog, theory));
        items.add(new Item(Target.VOICING_LESSON,
                (resumed ? "Retomar a aula " : "Começar a aula ") + name(current), current.subtitle(), 5, -1, null));
        items.add(trailItem(mastery));
        items.add(new Item(Target.EAR, "Treinar o ouvido", ModeId.EAR.guideGoal(), 3, -1, null));
        return new DailyPlan(items, current, resumed);
    }

    /** Title without its number: {@code Universo 7M(9)}. */
    public static String name(LessonModule module) {
        return module.title().replaceFirst("^\\d+\\.\\s*", "");
    }

    private static Item theoryItem(LessonCatalog catalog, TheoryProgress theory) {
        Lesson lesson = catalog.lessons().stream().filter(l -> !theory.isCompleted(l)).findFirst().orElse(null);
        if (lesson == null) {
            return new Item(Target.MIXED_EXERCISES, "Exercícios misturados",
                    "Você concluiu todas as lições. Agora é manter.", 4, -1, null);
        }
        int[] challenges = IntStream.range(0, lesson.cards().size())
                .filter(i -> lesson.cards().get(i).challenge() != null).toArray();
        long solved = IntStream.of(challenges).filter(i -> theory.isChallengeSolved(lesson, i)).count();
        String reason = solved == 0 ? "Teoria: " + lesson.subtitle().substring(0, 1).toLowerCase(Locale.ROOT)
                + lesson.subtitle().substring(1) + "."
                : solved == challenges.length ? "Só falta a prova."
                : "Você já resolveu " + solved + " de " + challenges.length + " desafios.";
        return new Item(Target.THEORY_LESSON, "Lição " + lesson.number() + ": " + lesson.title(), reason, 4,
                lesson.index(), null);
    }

    private static Item trailItem(ChordMastery mastery) {
        List<ChordKey> started = mastery.snapshot().keySet().stream()
                .flatMap(id -> ChordKey.parse(id).stream())
                .filter(k -> !mastery.isMastered(k))
                .sorted(Comparator.comparingInt((ChordKey k) -> mastery.progress(k).points())
                        .thenComparingInt(ChordKey::rootPc).thenComparing(ChordKey::quality))
                .limit(TRAIL_CHORDS).toList();
        List<ChordKey> chords = new ArrayList<>(started);
        for (int i = 0; i < 12 && chords.size() < TRAIL_CHORDS; i++) {
            for (TrailQuality quality : TrailQuality.values()) {
                // Keys in fifths, the order the trail itself follows.
                ChordKey key = new ChordKey(i * 7 % 12, quality);
                if (chords.size() < TRAIL_CHORDS && mastery.progress(key).points() == 0) {
                    chords.add(key);
                }
            }
        }
        if (chords.isEmpty()) {
            return new Item(Target.TRAIL, "Repassar a trilha", "Os 216 acordes estão dominados.", 3, -1,
                    new ChordKey(0, TrailQuality.MAJ));
        }
        String names = chords.stream().map(ChordKey::symbol).collect(Collectors.joining(", "))
                .replaceFirst(", ([^,]*)$", " e $1");
        return started.isEmpty()
                ? new Item(Target.TRAIL, "Montar os primeiros acordes da trilha", names + ", sem ver as notas.", 3, -1, chords.get(0))
                : new Item(Target.TRAIL, "Firmar os acordes mais fracos", names + ", os menos treinados da trilha.", 3, -1, chords.get(0));
    }
}
