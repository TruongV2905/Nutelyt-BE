package com.nqt.nutelyt_be.model.response;

import com.nqt.nutelyt_be.constant.RevenuePeriod;
import java.time.Instant;
import java.time.LocalDate;

public record RevenueResponse(RevenuePeriod period, LocalDate date, LocalDate fromDate,
                              LocalDate toDate, String timezone, String currency,
                              long totalRevenue, long paidOrders, Instant generatedAt) { }
