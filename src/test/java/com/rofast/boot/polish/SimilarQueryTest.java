package com.rofast.boot.polish;

import com.rofast.boot.polish.support.SimilarQuery;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SimilarQueryTest {

    @Test
    void constructor_fieldAndRawValue() {
        var sq = new SimilarQuery("content", "测试文本");
        assertEquals("content", sq.getSourceField());
        assertEquals("测试文本", sq.getRawValue());
        assertEquals(1.0f, sq.getWeight());
        assertFalse(sq.isVectorized());
    }

    @Test
    void constructor_fieldRawValueAndWeight() {
        var sq = new SimilarQuery("content", "文本", 0.5f);
        assertEquals(0.5f, sq.getWeight());
    }

    @Test
    void isVectorized_beforeAndAfterSetVectorString() {
        var sq = new SimilarQuery("content", "文本");
        assertFalse(sq.isVectorized());

        sq.setVectorString("[0.1,0.2]");
        assertTrue(sq.isVectorized());
    }

    @Test
    void settersAndGetters() {
        var sq = new SimilarQuery();
        sq.setSourceField("title");
        sq.setRawValue("搜索");
        sq.setWeight(0.3f);
        assertEquals("title", sq.getSourceField());
        assertEquals("搜索", sq.getRawValue());
        assertEquals(0.3f, sq.getWeight());
    }
}
