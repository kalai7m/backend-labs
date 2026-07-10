package com.meetup.download.model;

public enum DownloadMethod {
    BYTE_ARRAY,
    STREAMING_RESPONSE_BODY,
    FLUX_DATA_BUFFER,
    INPUT_STREAM_RESOURCE,
    ZERO_COPY_READY;

    public String key() {
        return name().toLowerCase();
    }

    public String displayName() {
        return switch (this) {
            case BYTE_ARRAY -> "ResponseEntity<byte[]>";
            case STREAMING_RESPONSE_BODY -> "StreamingResponseBody";
            case FLUX_DATA_BUFFER -> "Flux<DataBuffer>";
            case INPUT_STREAM_RESOURCE -> "InputStreamResource";
            case ZERO_COPY_READY -> "Zero-copy ready file transfer";
        };
    }
}
