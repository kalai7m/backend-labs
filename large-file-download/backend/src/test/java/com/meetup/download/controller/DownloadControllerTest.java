package com.meetup.download.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.AutoConfigureWebTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.reactive.server.WebTestClient;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWebTestClient
class DownloadControllerTest {

    @Autowired
    private WebTestClient webTestClient;


    @Test
    void samplePdfDownloadReturns100MbPdf() {
        webTestClient.get()
                .uri(uriBuilder -> uriBuilder.path("/api/downloads/sample/streaming-response").queryParam("type", "100mb-pdf").build())
                .exchange()
                .expectStatus().isOk()
                .expectHeader().contentType("application/pdf")
                .expectHeader().valueMatches("Content-Disposition", ".*sample-100mb\\.pdf.*")
                .expectHeader().valueEquals("X-Download-Method", "StreamingResponseBody")
                .expectHeader().exists("Content-Length");
    }

    @Test
    void sampleImageDownloadReturns3MbJpg() {
        webTestClient.get()
                .uri(uriBuilder -> uriBuilder.path("/api/downloads/sample/input-stream-resource").queryParam("type", "3mb-jpg").build())
                .exchange()
                .expectStatus().isOk()
                .expectHeader().contentType("image/jpeg")
                .expectHeader().valueMatches("Content-Disposition", ".*sample-3mb\\.jpg.*")
                .expectHeader().valueEquals("X-Download-Method", "InputStreamResource")
                .expectHeader().exists("Content-Length");
    }

    @Test
    void sampleByteArrayDownloadReturnsByteArrayVariant() {
        webTestClient.get()
                .uri(uriBuilder -> uriBuilder.path("/api/downloads/sample/byte-array").queryParam("type", "3mb-jpg").build())
                .exchange()
                .expectStatus().isOk()
                .expectHeader().contentType("image/jpeg")
                .expectHeader().valueEquals("X-Download-Method", "ResponseEntity<byte[]>")
                .expectHeader().exists("Content-Length");
    }

    @Test
    void dashboardEndpointsExposeMetadata() {
        webTestClient.get()
                .uri("/api/dashboard/approaches")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$[0].title").exists();

        webTestClient.get()
                .uri("/api/dashboard/benchmarks")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.samples").isArray();
    }
}
