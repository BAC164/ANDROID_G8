package com.example.btlandroi.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;

public class TagsTest {

    @Test public void normalize_cleansAndDedupes() {
        assertEquals("#du-lịch #đà-lạt", Tags.normalize("#Du-Lịch  đà-lạt, #du-lịch"));
        assertEquals("#a #b", Tags.normalize("##a;b"));
        assertEquals("#công_tác", Tags.normalize("công_tác!"));
        assertNull(Tags.normalize("   "));
        assertNull(Tags.normalize(null));
        assertNull(Tags.normalize("# ## !!"));
    }

    @Test public void normalize_limitsCountAndLength() {
        assertEquals("#a #b #c #d #e", Tags.normalize("a b c d e f g"));
        String longTag = "abcdefghijabcdefghijabcdefghijXYZ";
        assertEquals("#" + longTag.substring(0, Tags.MAX_LENGTH).toLowerCase(), Tags.normalize(longTag));
    }

    @Test public void parse_returnsTagsWithoutHash() {
        assertEquals(Arrays.asList("du-lịch", "đà-lạt"), Tags.parse("#du-lịch #đà-lạt"));
        assertEquals(0, Tags.parse(null).size());
    }

    @Test public void likePattern_matchesWholeTagOnly() {
        assertEquals("% #đà-lạt %", Tags.likePattern("#Đà-Lạt"));
        assertEquals("% #a\\_b\\% %", Tags.likePattern("a_b%"));
    }

    @Test public void append_addsOnce() {
        assertEquals("#a #b ", Tags.append("#a", "b"));
        assertEquals("#a ", Tags.append("#a ", "#a"));
        assertEquals("#x ", Tags.append(null, "x"));
    }

    @Test public void tagStats_sumsPerTagAndSorts() {
        List<TagStats.Row> rows = Arrays.asList(
                new TagStats.Row(Constants.TYPE_EXPENSE, 100, "#đà-lạt #du-lịch"),
                new TagStats.Row(Constants.TYPE_EXPENSE, 50, "#đà-lạt"),
                new TagStats.Row(Constants.TYPE_INCOME, 30, "#du-lịch"),
                new TagStats.Row(Constants.TYPE_EXPENSE, 10, null));
        List<TagStats.Total> t = TagStats.aggregate(rows);
        assertEquals(2, t.size());
        assertEquals("đà-lạt", t.get(0).tag);
        assertEquals(150, t.get(0).expense);
        assertEquals(2, t.get(0).count);
        assertEquals("du-lịch", t.get(1).tag);
        assertEquals(100, t.get(1).expense);
        assertEquals(30, t.get(1).income);
        assertEquals(0, TagStats.aggregate(null).size());
    }

    @Test public void currencies_convertAndFormat() {
        assertEquals(35_000, Currencies.toVnd(35_000, 0, 1));
        assertEquals(317_500, Currencies.toVnd(1250, 2, 25_400));    // 12,50 USD
        assertEquals(17_000, Currencies.toVnd(100, 0, 170));         // 100 JPY
        assertEquals(2, Currencies.decimals("USD"));
        assertEquals(0, Currencies.decimals("JPY"));
        assertEquals(0, Currencies.decimals(null));
        assertEquals("12,50 $", CurrencyFormatter.format(1250, "USD"));
        assertEquals("1.234.567,89 €", CurrencyFormatter.format(123456789, "EUR"));
        assertEquals("100 ¥", CurrencyFormatter.format(100, "JPY"));
        assertEquals("1.250.000 ₫", CurrencyFormatter.format(1_250_000, "VND"));
    }
}
