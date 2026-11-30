package com.zjude.web.service.impl;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import org.junit.jupiter.api.Test;

class ZjudgRefundServiceImplTest
{
    private static final LocalDate APPOINTMENT_DAY = LocalDate.of(2026, 11, 29);
    private static final LocalTime APPOINTMENT_START = LocalTime.of(11, 30);

    @Test
    void allowsRefundMoreThanTwoHoursBeforeAppointment()
    {
        assertTrue(ZjudgRefundServiceImpl.isRefundWindowOpen(
                APPOINTMENT_DAY, APPOINTMENT_START, LocalDateTime.of(2026, 11, 29, 9, 29)));
    }

    @Test
    void blocksRefundAtExactlyTwoHoursBeforeAppointment()
    {
        assertFalse(ZjudgRefundServiceImpl.isRefundWindowOpen(
                APPOINTMENT_DAY, APPOINTMENT_START, LocalDateTime.of(2026, 11, 29, 9, 30)));
    }

    @Test
    void blocksRefundLessThanTwoHoursBeforeAppointment()
    {
        assertFalse(ZjudgRefundServiceImpl.isRefundWindowOpen(
                APPOINTMENT_DAY, APPOINTMENT_START, LocalDateTime.of(2026, 11, 29, 9, 31)));
    }
}
