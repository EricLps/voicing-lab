package com.ericlopes.voicinglab.theory.lessons;

/** Effect of a note sent to a session. */
public enum NoteResult {
    /** Nothing changed: the question is over, or the note is a late echo of the previous chord. */
    IGNORED,
    /** The pressed notes changed but do not answer yet. */
    PENDING,
    /** One step was accepted and another one follows. */
    STEP_COMPLETED,
    /** The whole question was answered. */
    COMPLETED
}
