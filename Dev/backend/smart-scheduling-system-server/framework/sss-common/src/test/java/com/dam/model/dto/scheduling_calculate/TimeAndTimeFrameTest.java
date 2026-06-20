package com.dam.model.dto.scheduling_calculate;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

/**
 * 测试说明：测试排班时间值对象，重点看时间格式化、比较、时间差和异常时间段。
 */
public class TimeAndTimeFrameTest {

    @Test
    public void timeCanFormatAndCompare() {
        Time early = new Time(9, 5);
        Time late = new Time(10, 30);

        assertEquals("09:05", early.toFormatString());
        assertEquals(-1, early.compareTo(late));
        assertEquals(85, late.diff(early));
        assertEquals(85, early.absDiff(late));
    }

    @Test
    public void timeFrameCalculatesDurationInMinutes() {
        TimeFrame timeFrame = new TimeFrame(new Time(9, 0), new Time(11, 30));

        assertEquals(150.0, timeFrame.getDuration(), 0.001);
    }

    @Test(expected = RuntimeException.class)
    public void timeFrameRejectsEndBeforeStart() {
        new TimeFrame(new Time(12, 0), new Time(11, 0));
    }
}
