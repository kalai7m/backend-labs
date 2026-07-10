package com.meetup.download.service;

import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;


@Service
public class FileGenerationService {


    public Resource sampleFile(String type) {
        String fileName = switch (type.toLowerCase()) {
            case "1000mb-txt", "txt" -> "1000mb.txt";
            case "100mb-pdf", "pdf" -> "sample-100mb.pdf";
            case "3mb-jpg", "jpg", "image" -> "sample-3mb.jpg";
            default -> throw new IllegalArgumentException("Supported sample types are 3mb-jpg, 100mb-pdf, and 1000mb-txt.");
        };
        Resource resource = new ClassPathResource("files/" + fileName);
        if (!resource.exists()) {
            throw new IllegalStateException("Sample file not found: " + fileName);
        }
        return resource;
    }

}
