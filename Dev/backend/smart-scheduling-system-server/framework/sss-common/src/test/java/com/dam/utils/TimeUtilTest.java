package com.dam.utils;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

/**
 * 测试说明：测试日期工具的月初、月末等日期计算逻辑。
 */
public class TimeUtilTest {

    @Test
    public void getMonthFirstAndLastDayFromDateString() throws Exception {
        assertEquals("2024-02-01", TimeUtil.getMonthFirstDay("2024-02-15", "yyyy-MM-dd"));
        assertEquals("2024-02-29", TimeUtil.getMonthLastDay("2024-02-15", "yyyy-MM-dd"));
    }
}
