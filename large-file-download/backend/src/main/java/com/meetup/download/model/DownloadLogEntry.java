package com.meetup.download.model;

import java.time.Instant;
import java.util.Map;

public record DownloadLogEntry(
        Instant timestamp,
        String requestId,
        DownloadMethod method,
        long requestedBytes,
        long durationMillis,
        double throughputMbps,
        long heapUsedBefore,
        long heapUsedAfter,
        long heapDelta,
        int threadCount,
        long gcCountDelta,
        long gcTimeDelta,
        String notes,
        Map<String, Object> extra
) {
}
