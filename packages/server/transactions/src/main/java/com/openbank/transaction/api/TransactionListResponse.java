package com.openbank.transaction.api;

import java.util.List;

public record TransactionListResponse(
        List<TransactionResponse> transactions,
        String nextCursor,
        boolean hasMore
) {
}
