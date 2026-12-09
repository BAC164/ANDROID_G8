package com.example.btlandroi.ui.common;

import static org.junit.Assert.assertEquals;

import com.example.btlandroi.R;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

/** Kiểm thử luật tên danh mục/ví (T2.6, T2.8). */
public class NameRulesTest {

    @Test
    public void clean_trimsAndCollapsesSpaces() {
        assertEquals("Ăn uống", NameRules.clean("  Ăn   uống  "));
        assertEquals("", NameRules.clean(null));
    }

    @Test
    public void emptyName_isRejected() {
        assertEquals(R.string.name_error_empty, NameRules.validate("", Collections.emptyList()));
    }

    @Test
    public void length_boundary() {
        String ok = "a".repeat(30);
        String tooLong = "a".repeat(31);
        assertEquals(0, NameRules.validate(ok, Collections.emptyList()));
        assertEquals(R.string.name_error_too_long, NameRules.validate(tooLong, Collections.emptyList()));
    }

    @Test
    public void duplicate_ignoresCase_includingVietnamese() {
        assertEquals(R.string.name_error_duplicate,
                NameRules.validate("ĂN UỐNG", Arrays.asList("Di chuyển", "Ăn uống")));
        assertEquals(0, NameRules.validate("Ăn tối", Arrays.asList("Ăn uống")));
    }
}
