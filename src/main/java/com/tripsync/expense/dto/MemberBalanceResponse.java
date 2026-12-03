package com.tripsync.expense.dto;

import java.math.BigDecimal;

public record MemberBalanceResponse(
        Long userId,
        String fullName,
        BigDecimal totalPaid,
        BigDecimal totalShare,
        BigDecimal settlementSent,
        BigDecimal settlementReceived,
        BigDecimal netBalance
) {
}
