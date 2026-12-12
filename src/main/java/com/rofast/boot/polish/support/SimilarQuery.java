package com.rofast.boot.polish.support;

import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class SimilarQuery {

    private String sourceField;

    private String vectorString;

    private String vectorFieldSqlKey;

    private Object rawValue;

    private float weight = 1.0f;

    public SimilarQuery(String sourceField, Object rawValue) {
        this.sourceField = sourceField;
        this.rawValue = rawValue;
    }

    public SimilarQuery(String sourceField, Object rawValue, float weight) {
        this.sourceField = sourceField;
        this.rawValue = rawValue;
        this.weight = weight;
    }

    public boolean isVectorized() {
        return vectorString != null;
    }
}
