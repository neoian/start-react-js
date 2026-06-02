package com.example.pdfword.service;

import com.example.pdfword.model.ExtractionResult;
import com.example.pdfword.model.PageContent;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDDocumentInformation;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.tika.metadata.Metadata;
import org.apache.tika.parser.AutoDetectParser;
import org.apache.tika.parser.ParseContext;
import org.apache.tika.sax.BodyContentHandler;
import org.springframework.ai.document.Document;
import org.springframework.ai.reader.pdf.PagePdfDocumentReader;
import org.springframework.ai.reader.pdf.ParagraphPdfDocumentReader;
import org.springframework.ai.reader.pdf.config.PdfDocumentReaderConfig;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.stereotype.Service;

import java.io.ByteArrayInputStream;
import java.util.*;

/**
 * PDF 추출 서비스 - 5가지 방법으로 PDF 텍스트/메타데이터 추출
 *
 * 1. Spring AI PagePdfDocumentReader    - 페이지 단위 추출
 * 2. Spring AI ParagraphPdfDocumentReader - 문단/섹션 단위 추출 (TOC 필요)
 * 3. Apache PDFBox PDFTextStripper       - 전체 텍스트 한 번에 추출
 * 4. Apache PDFBox 페이지별               - 페이지별 순차 추출 + 메타데이터
 * 5. Apache Tika AutoDetectParser        - 콘텐츠 + 풍부한 메타데이터
 */
@Slf4j
@Service
public class PdfExtractionService {

    // ===================================================================
    // 방법 1: Spring AI PagePdfDocumentReader (페이지 단위)
    // ===================================================================
    public ExtractionResult extractWithSpringAiPage(byte[] pdfBytes) {
        long start = System.currentTimeMillis();
        try {
            ByteArrayResource resource = new ByteArrayResource(pdfBytes);
            PdfDocumentReaderConfig config = PdfDocumentReaderConfig.builder()
                    .withPagesPerDocument(1)
                    .build();
            PagePdfDocumentReader reader = new PagePdfDocumentReader(resource, config);
            List<Document> documents = reader.get();

            List<PageContent> pages = new ArrayList<>();
            StringBuilder fullText = new StringBuilder();

            for (int i = 0; i < documents.size(); i++) {
                Document doc = documents.get(i);
                String content = doc.getText();
                fullText.append(content).append("\n\n");
                pages.add(PageContent.builder()
                        .pageNumber(i + 1)
                        .content(content)
                        .metadata(doc.getMetadata().toString())
                        .build());
            }

            return ExtractionResult.builder()
                    .method("Spring AI - PagePdfDocumentReader")
                    .description("Spring AI의 PagePdfDocumentReader로 페이지별 추출. 각 페이지가 독립 Document 객체로 반환됩니다.")
                    .fullText(fullText.toString())
                    .pages(pages)
                    .totalPages(documents.size())
                    .extractionTimeMs(System.currentTimeMillis() - start)
                    .success(true)
                    .build();

        } catch (Exception e) {
            log.error("Spring AI Page 추출 오류", e);
            return buildError("Spring AI - PagePdfDocumentReader", e, System.currentTimeMillis() - start);
        }
    }

    // ===================================================================
    // 방법 2: Spring AI ParagraphPdfDocumentReader (문단/섹션 단위)
    // PDF 내 TOC(목차/북마크)를 기준으로 섹션별 분리
    // ===================================================================
    public ExtractionResult extractWithSpringAiParagraph(byte[] pdfBytes) {
        long start = System.currentTimeMillis();
        try {
            ByteArrayResource resource = new ByteArrayResource(pdfBytes);
            ParagraphPdfDocumentReader reader = new ParagraphPdfDocumentReader(resource);
            List<Document> documents = reader.get();

            List<PageContent> pages = new ArrayList<>();
            StringBuilder fullText = new StringBuilder();

            for (int i = 0; i < documents.size(); i++) {
                Document doc = documents.get(i);
                String content = doc.getText();
                fullText.append(content).append("\n\n");
                pages.add(PageContent.builder()
                        .pageNumber(i + 1)
                        .content(content)
                        .metadata(doc.getMetadata().toString())
                        .build());
            }

            return ExtractionResult.builder()
                    .method("Spring AI - ParagraphPdfDocumentReader")
                    .description("Spring AI의 ParagraphPdfDocumentReader로 문단/섹션별 추출. PDF의 북마크(TOC)를 기준으로 분리합니다. TOC가 없으면 전체 텍스트로 반환됩니다.")
                    .fullText(fullText.toString())
                    .pages(pages)
                    .totalPages(documents.size())
                    .extractionTimeMs(System.currentTimeMillis() - start)
                    .success(true)
                    .build();

        } catch (Exception e) {
            log.error("Spring AI Paragraph 추출 오류", e);
            return buildError("Spring AI - ParagraphPdfDocumentReader", e, System.currentTimeMillis() - start);
        }
    }

    // ===================================================================
    // 방법 3: Apache PDFBox PDFTextStripper - 전체 텍스트 한번에
    // ===================================================================
    public ExtractionResult extractWithPdfBoxFullText(byte[] pdfBytes) {
        long start = System.currentTimeMillis();
        try (PDDocument document = Loader.loadPDF(pdfBytes)) {
            PDFTextStripper stripper = new PDFTextStripper();
            stripper.setSortByPosition(true);
            String fullText = stripper.getText(document);

            PDDocumentInformation info = document.getDocumentInformation();
            Map<String, String> metadata = buildPdfBoxMetadata(info, document.getNumberOfPages());

            return ExtractionResult.builder()
                    .method("Apache PDFBox - 전체 텍스트 추출")
                    .description("PDFBox PDFTextStripper로 모든 페이지의 텍스트를 한 번에 추출합니다. sortByPosition=true로 레이아웃 순서대로 추출됩니다.")
                    .fullText(fullText)
                    .metadata(metadata)
                    .totalPages(document.getNumberOfPages())
                    .extractionTimeMs(System.currentTimeMillis() - start)
                    .success(true)
                    .build();

        } catch (Exception e) {
            log.error("PDFBox 전체 텍스트 추출 오류", e);
            return buildError("Apache PDFBox - 전체 텍스트 추출", e, System.currentTimeMillis() - start);
        }
    }

    // ===================================================================
    // 방법 4: Apache PDFBox 페이지별 추출 + 상세 메타데이터
    // ===================================================================
    public ExtractionResult extractWithPdfBoxPerPage(byte[] pdfBytes) {
        long start = System.currentTimeMillis();
        try (PDDocument document = Loader.loadPDF(pdfBytes)) {
            PDFTextStripper stripper = new PDFTextStripper();
            stripper.setSortByPosition(true);

            int totalPages = document.getNumberOfPages();
            List<PageContent> pages = new ArrayList<>();
            StringBuilder fullText = new StringBuilder();

            for (int i = 1; i <= totalPages; i++) {
                stripper.setStartPage(i);
                stripper.setEndPage(i);
                String pageText = stripper.getText(document);
                fullText.append(pageText);

                pages.add(PageContent.builder()
                        .pageNumber(i)
                        .content(pageText)
                        .metadata("Page " + i + " / " + totalPages
                                + " | 문자수: " + pageText.length()
                                + " | 줄수: " + pageText.split("\n").length)
                        .build());
            }

            Map<String, String> metadata = buildPdfBoxMetadata(
                    document.getDocumentInformation(), totalPages);

            return ExtractionResult.builder()
                    .method("Apache PDFBox - 페이지별 순차 추출")
                    .description("PDFBox로 각 페이지를 순차적으로 추출합니다. 페이지별 문자 수, 줄 수 통계도 함께 제공됩니다.")
                    .fullText(fullText.toString())
                    .pages(pages)
                    .metadata(metadata)
                    .totalPages(totalPages)
                    .extractionTimeMs(System.currentTimeMillis() - start)
                    .success(true)
                    .build();

        } catch (Exception e) {
            log.error("PDFBox 페이지별 추출 오류", e);
            return buildError("Apache PDFBox - 페이지별 순차 추출", e, System.currentTimeMillis() - start);
        }
    }

    // ===================================================================
    // 방법 5: Apache Tika AutoDetectParser - 콘텐츠 + 풍부한 메타데이터
    // ===================================================================
    public ExtractionResult extractWithTika(byte[] pdfBytes) {
        long start = System.currentTimeMillis();
        try {
            BodyContentHandler handler = new BodyContentHandler(-1);
            Metadata tikaMetadata = new Metadata();
            ParseContext parseContext = new ParseContext();
            AutoDetectParser parser = new AutoDetectParser();

            parser.parse(new ByteArrayInputStream(pdfBytes), handler, tikaMetadata, parseContext);

            String content = handler.toString();

            Map<String, String> metadata = new LinkedHashMap<>();
            for (String name : tikaMetadata.names()) {
                String value = tikaMetadata.get(name);
                if (value != null && !value.isBlank()) {
                    metadata.put(name, value);
                }
            }

            return ExtractionResult.builder()
                    .method("Apache Tika - AutoDetectParser")
                    .description("Tika AutoDetectParser로 PDF 포맷을 자동 감지하여 콘텐츠와 " + metadata.size() + "개의 메타데이터 항목을 추출합니다. Content-Type, 작성 도구, 날짜 등 풍부한 메타데이터를 제공합니다.")
                    .fullText(content)
                    .metadata(metadata)
                    .extractionTimeMs(System.currentTimeMillis() - start)
                    .success(true)
                    .build();

        } catch (Exception e) {
            log.error("Tika 추출 오류", e);
            return buildError("Apache Tika - AutoDetectParser", e, System.currentTimeMillis() - start);
        }
    }

    // ===================================================================
    // 모든 방법으로 추출
    // ===================================================================
    public List<ExtractionResult> extractAll(byte[] pdfBytes) {
        List<ExtractionResult> results = new ArrayList<>();
        results.add(extractWithSpringAiPage(pdfBytes));
        results.add(extractWithSpringAiParagraph(pdfBytes));
        results.add(extractWithPdfBoxFullText(pdfBytes));
        results.add(extractWithPdfBoxPerPage(pdfBytes));
        results.add(extractWithTika(pdfBytes));
        return results;
    }

    private Map<String, String> buildPdfBoxMetadata(PDDocumentInformation info, int totalPages) {
        Map<String, String> metadata = new LinkedHashMap<>();
        metadata.put("총 페이지", String.valueOf(totalPages));
        metadata.put("제목", nvl(info.getTitle()));
        metadata.put("작성자", nvl(info.getAuthor()));
        metadata.put("주제", nvl(info.getSubject()));
        metadata.put("키워드", nvl(info.getKeywords()));
        metadata.put("작성 도구", nvl(info.getCreator()));
        metadata.put("PDF 생성기", nvl(info.getProducer()));
        metadata.put("생성일",   info.getCreationDate() != null ? info.getCreationDate().getTime().toString() : "N/A");
        metadata.put("수정일",   info.getModificationDate() != null ? info.getModificationDate().getTime().toString() : "N/A");
        return metadata;
    }

    private ExtractionResult buildError(String method, Exception e, long elapsed) {
        return ExtractionResult.builder()
                .method(method)
                .success(false)
                .errorMessage(e.getClass().getSimpleName() + ": " + e.getMessage())
                .extractionTimeMs(elapsed)
                .build();
    }

    private String nvl(String val) {
        return val != null ? val : "N/A";
    }
}
