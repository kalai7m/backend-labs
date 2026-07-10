package com.meetup.download.controller;

import com.meetup.download.model.DownloadMethod;
import com.meetup.download.service.DownloadPresentationService;
import com.meetup.download.service.FileGenerationService;
import com.meetup.download.service.MetricsService;
import com.meetup.download.service.MetricsService.Snapshot;
import org.springframework.core.io.InputStreamResource;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

import java.io.IOException;
import java.io.InputStream;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class DownloadController {

    private static final int BUFFER_SIZE = 16 * 1024;

    private final FileGenerationService fileGenerationService;
    private final MetricsService metricsService;
    private final DownloadPresentationService presentationService;

    public DownloadController(FileGenerationService fileGenerationService,
                              MetricsService metricsService,
                              DownloadPresentationService presentationService) {
        this.fileGenerationService = fileGenerationService;
        this.metricsService = metricsService;
        this.presentationService = presentationService;
    }


    @GetMapping("/downloads/sample/byte-array")
    public ResponseEntity<byte[]> downloadSampleFileAsByteArray(@RequestParam String type) throws IOException {
        Resource resource = fileGenerationService.sampleFile(type);
        byte[] payload;
        try (InputStream inputStream = resource.getInputStream()) {
            payload = inputStream.readAllBytes();
        }
        return ResponseEntity.ok()
                .headers(downloadHeaders(resource, type, DownloadMethod.BYTE_ARRAY))
                .body(payload);
    }

    @GetMapping("/downloads/sample/streaming-response")
    public ResponseEntity<StreamingResponseBody> downloadSampleFileWithStreamingResponse(@RequestParam String type) throws IOException {
        Resource resource = fileGenerationService.sampleFile(type);
        StreamingResponseBody body = outputStream -> {
            try (InputStream inputStream = resource.getInputStream()) {
                byte[] buffer = new byte[BUFFER_SIZE];
                int bytesRead;
                while ((bytesRead = inputStream.read(buffer)) != -1) {
                    outputStream.write(buffer, 0, bytesRead);
                }
                outputStream.flush();
            }
        };
        return ResponseEntity.ok()
                .headers(downloadHeaders(resource, type, DownloadMethod.STREAMING_RESPONSE_BODY))
                .body(body);
    }

    @GetMapping("/downloads/sample/input-stream-resource")
    public ResponseEntity<InputStreamResource> downloadSampleFileAsInputStreamResource(@RequestParam String type) throws IOException {
        Resource resource = fileGenerationService.sampleFile(type);
        return ResponseEntity.ok()
                .headers(downloadHeaders(resource, type, DownloadMethod.INPUT_STREAM_RESOURCE))
                .body(new InputStreamResource(resource.getInputStream()));
    }

    @GetMapping("/dashboard/metrics")
    public MetricsService.DashboardMetrics metrics() {
        return metricsService.currentMetrics();
    }

    @GetMapping("/dashboard/approaches")
    public List<Map<String, Object>> approaches() {
        return presentationService.approaches();
    }

    @GetMapping("/dashboard/diagrams")
    public Map<String, Object> diagrams() {
        return presentationService.diagrams();
    }

    @GetMapping("/dashboard/benchmarks")
    public Map<String, Object> benchmarks() {
        return presentationService.benchmarkReport();
    }

    @GetMapping("/dashboard/sample-sizes")
    public List<Map<String, Object>> sampleSizes() {
        return List.of(
                Map.<String, Object>of("label", "3 MB JPG", "type", "3mb-jpg"),
                Map.<String, Object>of("label", "100 MB PDF", "type", "100mb-pdf"),
                Map.<String, Object>of("label", "1000 MB TXT", "type", "1000mb-txt")
        );
    }


    @org.springframework.web.bind.annotation.ExceptionHandler({DownloadException.class, IllegalArgumentException.class, IllegalStateException.class})
    public ResponseEntity<Map<String, Object>> handleDownloadException(RuntimeException exception) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(new LinkedHashMap<>(Map.of("error", exception.getMessage())));
    }

    private HttpHeaders downloadHeaders(Resource resource, String type, DownloadMethod method) throws IOException {
        String requestId = metricsService.nextRequestId();
        Snapshot before = metricsService.snapshot();
        long start = System.nanoTime();
        long contentLength = resource.contentLength();
        Snapshot after = metricsService.snapshot();
        metricsService.record(
                requestId,
                method,
                contentLength,
                before,
                after,
                Duration.ofNanos(System.nanoTime() - start).toMillis(),
                "Downloaded real sample file from classpath.",
                Map.of("type", type, "filename", resource.getFilename(), "bufferSize", BUFFER_SIZE)
        );
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(mediaType(type));
        headers.setContentLength(contentLength);
        headers.setContentDisposition(ContentDisposition.attachment().filename(resource.getFilename()).build());
        headers.add("X-Request-Id", requestId);
        headers.add("X-Download-Method", method.displayName());
        return headers;
    }

    private MediaType mediaType(String type) {
        return switch (type.toLowerCase()) {
            case "1000mb-txt", "txt" -> MediaType.TEXT_PLAIN;
            case "100mb-pdf", "pdf" -> MediaType.APPLICATION_PDF;
            case "3mb-jpg", "jpg", "image" -> MediaType.IMAGE_JPEG;
            default -> MediaType.APPLICATION_OCTET_STREAM;
        };
    }

    private static final class DownloadException extends RuntimeException {
        private DownloadException(String message) {
            super(message);
        }
    }
}
