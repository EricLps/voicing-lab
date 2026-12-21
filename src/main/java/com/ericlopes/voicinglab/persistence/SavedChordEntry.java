package com.ericlopes.voicinglab.persistence;

import java.util.Objects;

/**
 * Serialized representation of a chord slot in builder or custom metronome lists.
 */
public class SavedChordEntry {

    private static final int MAX_FIELD_LENGTH = 64;

    private int offset;
    private String qualityKey;
    private String voicingName;
    private String funcId;

    public SavedChordEntry() {
        this(0, "", "", "");
    }

    public SavedChordEntry(int offset, String qualityKey, String voicingName, String funcId) {
        this.offset = offset;
        this.qualityKey = qualityKey == null ? "" : qualityKey;
        this.voicingName = voicingName == null ? "" : voicingName;
        this.funcId = funcId == null ? "" : funcId;
    }

    public int getOffset() {
        return offset;
    }

    public void setOffset(int offset) {
        this.offset = offset;
    }

    public String getQualityKey() {
        return qualityKey;
    }

    public void setQualityKey(String qualityKey) {
        this.qualityKey = qualityKey;
    }

    public String getVoicingName() {
        return voicingName;
    }

    public void setVoicingName(String voicingName) {
        this.voicingName = voicingName;
    }

    public String getFuncId() {
        return funcId;
    }

    public void setFuncId(String funcId) {
        this.funcId = funcId;
    }

    public SavedChordEntry copy() {
        return new SavedChordEntry(offset, qualityKey, voicingName, funcId);
    }

    public void sanitize() {
        offset = AppState.clamp(offset, 0, 11);
        qualityKey = AppState.cleanString(qualityKey, MAX_FIELD_LENGTH, "");
        voicingName = AppState.cleanString(voicingName, MAX_FIELD_LENGTH, "");
        funcId = AppState.cleanString(funcId, MAX_FIELD_LENGTH, "");
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof SavedChordEntry that)) {
            return false;
        }
        return offset == that.offset
                && Objects.equals(qualityKey, that.qualityKey)
                && Objects.equals(voicingName, that.voicingName)
                && Objects.equals(funcId, that.funcId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(offset, qualityKey, voicingName, funcId);
    }

    @Override
    public String toString() {
        return "SavedChordEntry{offset=" + offset
                + ", qualityKey='" + qualityKey + '\''
                + ", voicingName='" + voicingName + '\''
                + ", funcId='" + funcId + '\''
                + '}';
    }
}
