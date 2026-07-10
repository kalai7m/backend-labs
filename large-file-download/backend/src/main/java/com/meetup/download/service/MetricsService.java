package com.meetup.download.service;

import com.meetup.download.model.DownloadLogEntry;
import com.meetup.download.model.DownloadMethod;
import org.springframework.stereotype.Service;

import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.lang.management.MemoryMXBean;
import java.lang.management.MemoryUsage;
import java.lang.management.ThreadMXBean;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedDeque;

@Service
public class MetricsService {

    private static final int MAX_LOGS = 200;

    private final MemoryMXBean memoryMXBean = ManagementFactory.getMemoryMXBean();
    private final ThreadMXBean threadMXBean = ManagementFactory.getThreadMXBean();
    private final List<GarbageCollectorMXBean> gcBeans = ManagementFactory.getGarbageCollectorMXBeans();
    private final Deque<DownloadLogEntry> logs = new ConcurrentLinkedDeque<>();

    public Snapshot snapshot() {
        MemoryUsage heapUsage = memoryMXBean.getHeapMemoryUsage();
        long gcCount = gcBeans.stream().mapToLong(bean -> Math.max(bean.getCollectionCount(), 0)).sum();
        long gcTime = gcBeans.stream().mapToLong(bean -> Math.max(bean.getCollectionTime(), 0)).sum();
        return new Snapshot(heapUsage.getUsed(), heapUsage.getCommitted(), threadMXBean.getThreadCount(), gcCount, gcTime);
    }

    public String nextRequestId() {
        return UUID.randomUUID().toString();
    }

    public DownloadLogEntry record(String requestId,
                                   DownloadMethod method,
                                   long sizeInBytes,
                                   Snapshot before,
                                   Snapshot after,
                                   long durationMillis,
                                   String notes,
                                   Map<String, Object> extra) {
        double throughputMbps = durationMillis == 0
                ? 0.0
                : ((sizeInBytes * 8.0) / 1_000_000.0) / (durationMillis / 1000.0);
        DownloadLogEntry entry = new DownloadLogEntry(
                Instant.now(),
                requestId,
                method,
                sizeInBytes,
                durationMillis,
                throughputMbps,
                before.heapUsed(),
                after.heapUsed(),
                after.heapUsed() - before.heapUsed(),
                after.threadCount(),
                after.gcCount() - before.gcCount(),
                after.gcTime() - before.gcTime(),
                notes,
                extra
        );
        logs.addFirst(entry);
        while (logs.size() > MAX_LOGS) {
            logs.removeLast();
        }
        return entry;
    }

    public DashboardMetrics currentMetrics() {
        Snapshot snapshot = snapshot();
        return new DashboardMetrics(snapshot.heapUsed(), snapshot.heapCommitted(), snapshot.threadCount(), snapshot.gcCount(), snapshot.gcTime(), List.copyOf(logs));
    }

    public List<DownloadLogEntry> recentLogs() {
        return List.copyOf(logs);
    }

    public record Snapshot(long heapUsed, long heapCommitted, int threadCount, long gcCount, long gcTime) {
    }

    public record DashboardMetrics(
            long heapUsed,
            long heapCommitted,
            int threadCount,
            long gcCount,
            long gcTime,
            List<DownloadLogEntry> recentLogs
    ) {
    }
}
