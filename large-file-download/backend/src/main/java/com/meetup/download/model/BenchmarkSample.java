package com.meetup.download.model;

public record BenchmarkSample(
        DownloadMethod method,
        String label,
        long fileSizeBytes,
        long responseTimeMillis,
        double throughputMbps,
        long heapUsageBytes,
        int threadCount,
        long gcCountDelta,
        String scalability,
        String summary
) {
    public static BenchmarkSample of(
            DownloadMethod method,
            String label,
            long fileSizeBytes,
            long responseTimeMillis,
            double throughputMbps,
            long heapUsageBytes,
            int threadCount,
            long gcCountDelta,
            String scalability,
            String summary) {
        return new BenchmarkSample(method, label, fileSizeBytes, responseTimeMillis, throughputMbps, heapUsageBytes, threadCount, gcCountDelta, scalability, summary);
    }
}
