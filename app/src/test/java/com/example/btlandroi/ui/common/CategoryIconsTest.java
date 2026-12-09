package com.example.btlandroi.ui.common;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.HashSet;
import java.util.Set;

public class CategoryIconsTest {

    @Test public void knownKeyGivesEmoji() {
        assertNotNull(CategoryIcons.emojiFor("ic_cat_food"));
        assertEquals(CategoryIcons.emojiFor("ic_cat_food"), CategoryIcons.glyph("ic_cat_food", "Ăn uống"));
    }

    @Test public void unknownOrNullKeyFallsBackToFirstLetter() {
        assertNull(CategoryIcons.emojiFor("khong_co"));
        assertEquals("Ă", CategoryIcons.glyph(null, "ăn uống"));
        assertEquals("?", CategoryIcons.glyph("khong_co", ""));
        assertEquals("?", CategoryIcons.glyph(null, null));
    }

    @Test public void keysAreUniqueAndDefaultExists() {
        Set<String> keys = new HashSet<>();
        for (String[] p : CategoryIcons.ALL) assertTrue(p[0], keys.add(p[0]));
        assertNotNull(CategoryIcons.emojiFor(CategoryIcons.DEFAULT_KEY));
    }
}
