package com.rofast.boot.common.enums;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class EnumTest {

    @Test
    void metricType_shouldHaveTwoValues() {
        assertEquals(2, MetricType.values().length);
        assertNotNull(MetricType.valueOf("COSINE"));
        assertNotNull(MetricType.valueOf("EUCLIDEAN"));
    }

    @Test
    void metricType_getSelections_shouldReturnTwoItems() {
        var selections = MetricType.COSINE.getSelections();
        assertEquals(2, selections.size());
    }

    @Test
    void timeDefault_shouldHaveFiveValues() {
        assertEquals(5, TimeDefault.values().length);
        assertNotNull(TimeDefault.valueOf("NONE"));
        assertNotNull(TimeDefault.valueOf("NOW"));
        assertNotNull(TimeDefault.valueOf("TODAY"));
        assertNotNull(TimeDefault.valueOf("CUR_MONTH"));
        assertNotNull(TimeDefault.valueOf("CUR_YEAR"));
    }
}
