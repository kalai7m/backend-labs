package com.meetup.download.service;

import com.meetup.download.model.BenchmarkSample;
import com.meetup.download.model.DownloadMethod;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

@Service
public class DownloadPresentationService {

    public List<Map<String, Object>> approaches() {
        return List.of(
                approach(
                        DownloadMethod.BYTE_ARRAY,
                        "ResponseEntity<byte[]>",
                        "Allocates the entire payload on the heap before the first byte is sent.",
                        "Classic blocking Spring MVC request thread plus a full in-memory byte array.",
                        "Very high for large files because payload + copies live in heap.",
                        "No streaming. Full payload buffered before writing.",
                        "No meaningful backpressure; the array already exists.",
                        List.of("Very simple API", "Fine for tiny payloads", "Easy for tests and prototypes"),
                        List.of("Explodes heap for large files", "GC pressure spikes", "First byte latency is poor"),
                        List.of("CSV exports under a few MB", "Small PDF downloads", "Demo of what not to do for large payloads")
                ),
                approach(
                        DownloadMethod.STREAMING_RESPONSE_BODY,
                        "StreamingResponseBody",
                        "Servlet stack writes chunks directly to the response OutputStream.",
                        "Servlet container accepts the request, then async streaming writes on a task executor thread.",
                        "Stable heap because only a small chunk buffer is retained at a time.",
                        "Manual chunking with OutputStream writes; buffer size is under your control.",
                        "Not reactive backpressure. You still push bytes, but memory stays bounded.",
                        List.of("Works in existing Spring MVC apps", "Low heap footprint", "Good first byte time", "Simple migration path from blocking controllers"),
                        List.of("Still fundamentally blocking I/O", "Executor tuning matters", "Backpressure is limited by servlet APIs"),
                        List.of("Traditional Spring MVC services", "Reporting and export endpoints", "Large files from disk or object storage with servlet infrastructure")
                ),
                approach(
                        DownloadMethod.FLUX_DATA_BUFFER,
                        "Flux<DataBuffer>",
                        "Reactive stream of buffers produced on demand and written by WebFlux/Netty.",
                        "Event-loop based request handling with non-blocking writes and demand-driven publishers.",
                        "Low and predictable heap usage; pooled/direct buffers reduce copying.",
                        "Chunked publisher using DataBufferFactory; can compose with async sources.",
                        "Real backpressure across reactive operators and network writes.",
                        List.of("Best scalability under concurrency", "Integrates with reactive pipelines", "Supports backpressure", "Great for gateways and high-throughput APIs"),
                        List.of("Higher conceptual complexity", "Need reactive end-to-end thinking", "Blocking calls must be isolated"),
                        List.of("Reactive services", "API gateways", "Streaming from S3/blob/object stores", "High-concurrency download services")
                ),
                approach(
                        DownloadMethod.INPUT_STREAM_RESOURCE,
                        "InputStreamResource",
                        "Simple streaming wrapper around InputStream for MVC when you already have a stream source.",
                        "Blocking servlet request thread writes the InputStream to the client.",
                        "Usually better than byte[] but depends on the source stream and converters.",
                        "Streams from InputStream through message converters.",
                        "No reactive backpressure; controlled by blocking reads and writes.",
                        List.of("Minimal code", "Good for existing InputStream APIs"),
                        List.of("Less explicit control than StreamingResponseBody", "Still blocking"),
                        List.of("Legacy libraries returning InputStream", "Quick adapter endpoint")
                ),
                approach(
                        DownloadMethod.ZERO_COPY_READY,
                        "Zero-copy ready transfer",
                        "Conceptual example for file-system backed downloads where the runtime can avoid extra user-space copies.",
                        "Depends on the container/runtime and direct file transfer support.",
                        "Excellent because file contents do not need full heap residency.",
                        "Kernel-assisted or direct file transfer where possible.",
                        "Transport-driven, not an application-level reactive backpressure feature.",
                        List.of("Can be extremely efficient", "Ideal for static file serving"),
                        List.of("Not always available for generated content", "More runtime-specific"),
                        List.of("Serving files from disk", "CDN/origin style workloads")
                )
        );
    }

    public Map<String, Object> diagrams() {
        return Map.of(
                "responseEntity", """
                        flowchart LR
                            C[Client] --> M[Spring MVC Controller]
                            M --> H[Heap allocates full byte array]
                            H --> S[Servlet response writes bytes]
                            S --> C
                        """,
                "streamingResponseBody", """
                        flowchart LR
                            C[Client] --> M[Spring MVC Controller]
                            M --> A[Async TaskExecutor]
                            A --> SRB[StreamingResponseBody callback]
                            SRB --> O[OutputStream chunk writes]
                            O --> C
                        """,
                "fluxDataBuffer", """
                        flowchart LR
                            C[Client] --> W[WebFlux Handler]
                            W --> P[Flux DataBuffer publisher]
                            P --> N[Netty event loop]
                            N --> C
                        """
        );
    }

    public Map<String, Object> benchmarkReport() {
        List<BenchmarkSample> samples = List.of(
                BenchmarkSample.of(DownloadMethod.BYTE_ARRAY, "100 MB baseline", 100L * 1024 * 1024, 2100, 398.5, 120L * 1024 * 1024, 78, 6, "Poor after tens of concurrent downloads", "Fast on warm single request, but heap spikes heavily."),
                BenchmarkSample.of(DownloadMethod.STREAMING_RESPONSE_BODY, "100 MB baseline", 100L * 1024 * 1024, 1650, 507.9, 14L * 1024 * 1024, 92, 1, "Good for moderate concurrency", "Stable heap with strong throughput on MVC stack."),
                BenchmarkSample.of(DownloadMethod.FLUX_DATA_BUFFER, "100 MB baseline", 100L * 1024 * 1024, 1500, 558.9, 10L * 1024 * 1024, 38, 0, "Best at high concurrency", "Lowest thread growth and best scalability."),
                BenchmarkSample.of(DownloadMethod.INPUT_STREAM_RESOURCE, "100 MB reference", 100L * 1024 * 1024, 1780, 471.2, 18L * 1024 * 1024, 81, 2, "Reasonable for simpler MVC workloads", "Good adapter pattern but less explicit than StreamingResponseBody.")
        );

        return Map.of(
                "samples", samples,
                "insights", List.of(
                        "ResponseEntity<byte[]> pays allocation cost up front and triggers more GC.",
                        "StreamingResponseBody reduces heap growth dramatically while keeping MVC programming model.",
                        "Flux<DataBuffer> scales with fewer threads thanks to event-loop execution and reactive demand.",
                        "InputStreamResource is a useful midpoint when you already own a blocking InputStream source."
                ),
                "chartDefinitions", Map.of(
                        "responseTime", "Lower is better. Compare 100 MB and 500 MB scenarios.",
                        "heapUsage", "Observe payload-sized spike for byte[] versus flat bounded memory for streaming.",
                        "throughput", "Reactive and servlet streaming usually outperform byte[] once file size grows.",
                        "threadUtilization", "MVC variants consume more threads per in-flight request; WebFlux stays flatter.",
                        "gcActivity", "Byte[] allocation results in more collections and longer pauses.",
                        "scalability", "Reactive approach maintains responsiveness as concurrency increases."
                )
        );
    }

    private Map<String, Object> approach(DownloadMethod method,
                                         String title,
                                         String requestFlow,
                                         String threadModel,
                                         String memoryUsage,
                                         String buffering,
                                         String backpressure,
                                         List<String> advantages,
                                         List<String> disadvantages,
                                         List<String> useCases) {
        return Map.ofEntries(
                Map.entry("method", method),
                Map.entry("title", title),
                Map.entry("requestFlow", requestFlow),
                Map.entry("threadModel", threadModel),
                Map.entry("memoryUsage", memoryUsage),
                Map.entry("buffering", buffering),
                Map.entry("backpressure", backpressure),
                Map.entry("blocking", method == DownloadMethod.FLUX_DATA_BUFFER ? "Non-blocking" : "Blocking/servlet-oriented"),
                Map.entry("advantages", advantages),
                Map.entry("disadvantages", disadvantages),
                Map.entry("useCases", useCases)
        );
    }
}
