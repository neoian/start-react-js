package com.example.pdfword.model;

import lombok.Builder;
import lombok.Data;

import java.util.List;
import java.util.Map;

@Data
@Builder
public class ExtractionResult {
    private String method;
    private String description;
    private String fullText;
    private List<PageContent> pages;
    private Map<String, String> metadata;
    private int totalPages;
    private long extractionTimeMs;
    private boolean success;
    private String errorMessage;
}
