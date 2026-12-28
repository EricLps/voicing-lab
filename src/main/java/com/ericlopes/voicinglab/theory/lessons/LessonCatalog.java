package com.ericlopes.voicinglab.theory.lessons;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Immutable catalogue of the theory lessons bundled in {@code theory/lessons.json}.
 * The whole file is validated while loading, so a typo fails at once instead of on a card.
 */
public final class LessonCatalog {

    private static final String RESOURCE = "/theory/lessons.json";

    private final List<LessonLevel> levels;
    private final List<Lesson> lessons;

    private LessonCatalog(List<LessonLevel> levels, List<Lesson> lessons) {
        this.levels = List.copyOf(levels);
        this.lessons = List.copyOf(lessons);
    }

    private static final class Holder {
        private static final LessonCatalog INSTANCE = load();
    }

    /** Shared catalogue, loaded on first use. */
    public static LessonCatalog get() {
        return Holder.INSTANCE;
    }

    private static LessonCatalog load() {
        try (InputStream in = LessonCatalog.class.getResourceAsStream(RESOURCE)) {
            if (in == null) {
                throw new IllegalStateException("Missing resource " + RESOURCE);
            }
            return parse(new InputStreamReader(in, StandardCharsets.UTF_8));
        } catch (IOException ex) {
            throw new IllegalStateException("Could not read " + RESOURCE, ex);
        }
    }

    static LessonCatalog parse(Reader reader) {
        FileJson file;
        try {
            file = new Gson().fromJson(reader, FileJson.class);
        } catch (JsonParseException ex) {
            throw new IllegalStateException("Malformed lesson catalogue", ex);
        }
        if (file == null || file.levels() == null || file.lessons() == null || file.lessons().isEmpty()) {
            throw new IllegalStateException("Empty lesson catalogue");
        }
        List<Lesson> lessons = new ArrayList<>();
        Set<String> ids = new HashSet<>();
        for (LessonJson raw : file.lessons()) {
            Lesson lesson = convert(raw, lessons.size());
            if (!ids.add(lesson.id()) || !file.levels().contains(lesson.level())) {
                throw new IllegalStateException("Duplicate id or unknown level in lesson " + lesson.id());
            }
            for (LessonCard card : lesson.cards()) {
                LessonRenderer.render(card, 0);
            }
            lessons.add(lesson);
        }
        List<LessonLevel> levels = file.levels().stream()
                .map(name -> new LessonLevel(name, lessons.stream().filter(l -> l.level().equals(name)).toList()))
                .toList();
        return new LessonCatalog(levels, lessons);
    }

    private static Lesson convert(LessonJson raw, int index) {
        List<ExamSpec.Topic> topics = raw.exam().stream().map(t -> {
            ExerciseKind kind = ExerciseKind.fromId(t.kind())
                    .orElseThrow(() -> new IllegalStateException("Unknown exercise kind " + t.kind()));
            if (!kind.acceptsDetail(t.detail())) {
                throw new IllegalStateException("Invalid detail " + t.detail() + " for " + t.kind());
            }
            return new ExamSpec.Topic(kind, t.detail());
        }).toList();
        if (raw.examGoal() < 1 || topics.isEmpty() || raw.cards().isEmpty()) {
            throw new IllegalStateException("Incomplete lesson " + raw.id());
        }
        return new Lesson(raw.id(), index, raw.level(), raw.title(), raw.subtitle(),
                new ExamSpec(raw.examGoal(), topics), raw.cards());
    }

    public List<LessonLevel> levels() {
        return levels;
    }

    public List<Lesson> lessons() {
        return lessons;
    }

    public int size() {
        return lessons.size();
    }

    public Lesson lesson(int index) {
        return lessons.get(index);
    }

    public Optional<Lesson> byId(String id) {
        return lessons.stream().filter(l -> l.id().equals(id)).findFirst();
    }

    private record FileJson(List<String> levels, List<LessonJson> lessons) {
    }

    private record LessonJson(String id, String level, String title, String subtitle, int examGoal,
                              List<TopicJson> exam, List<LessonCard> cards) {
    }

    private record TopicJson(String kind, int detail) {
    }
}
