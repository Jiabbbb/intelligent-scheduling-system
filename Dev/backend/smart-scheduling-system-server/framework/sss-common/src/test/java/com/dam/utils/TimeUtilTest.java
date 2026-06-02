package com.dam.utils;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class TimeUtilTest {

    @Test
    public void getMonthFirstAndLastDayFromDateString() throws Exception {
        assertEquals("2024-02-01", TimeUtil.getMonthFirstDay("2024-02-15", "yyyy-MM-dd"));
        assertEquals("2024-02-29", TimeUtil.getMonthLastDay("2024-02-15", "yyyy-MM-dd"));
    }
}
