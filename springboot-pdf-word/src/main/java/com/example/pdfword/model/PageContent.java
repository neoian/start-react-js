package com.example.pdfword.model;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class PageContent {
    private int pageNumber;
    private String content;
    private String metadata;
}
