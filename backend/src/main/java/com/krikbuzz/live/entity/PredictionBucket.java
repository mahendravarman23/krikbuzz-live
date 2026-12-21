package com.krikbuzz.live.entity;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

public enum PredictionBucket {
    ZERO_TO_FIVE("0-5"),
    SIX_TO_TEN("6-10"),
    ELEVEN_PLUS("11+");

    private final String dbValue;

    PredictionBucket(String dbValue) {
        this.dbValue = dbValue;
    }

    public String getDbValue() {
        return dbValue;
    }

    public static PredictionBucket fromDbValue(String value) {
        for (PredictionBucket bucket : values()) {
            if (bucket.dbValue.equals(value)) {
                return bucket;
            }
        }
        throw new IllegalArgumentException("Unknown prediction bucket: " + value);
    }

    @Converter(autoApply = true)
    public static class JpaConverter implements AttributeConverter<PredictionBucket, String> {
        @Override
        public String convertToDatabaseColumn(PredictionBucket attribute) {
            return attribute == null ? null : attribute.getDbValue();
        }

        @Override
        public PredictionBucket convertToEntityAttribute(String dbData) {
            return dbData == null ? null : PredictionBucket.fromDbValue(dbData);
        }
    }
}
