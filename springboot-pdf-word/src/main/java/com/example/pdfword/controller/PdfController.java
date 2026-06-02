package com.example.pdfword.controller;

import com.example.pdfword.model.ExtractionResult;
import com.example.pdfword.service.PdfExtractionService;
import com.example.pdfword.service.WordGenerationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/pdf")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class PdfController {

    private final PdfExtractionService extractionService;
    private final WordGenerationService wordService;

    /** Spring AI PagePdfDocumentReader - 페이지 단위 추출 */
    @PostMapping("/extract/page")
    public ResponseEntity<ExtractionResult> extractByPage(
            @RequestParam("file") MultipartFile file) throws Exception {
        return ResponseEntity.ok(extractionService.extractWithSpringAiPage(file.getBytes()));
    }

    /** Spring AI ParagraphPdfDocumentReader - 문단/섹션 단위 추출 */
    @PostMapping("/extract/paragraph")
    public ResponseEntity<ExtractionResult> extractByParagraph(
            @RequestParam("file") MultipartFile file) throws Exception {
        return ResponseEntity.ok(extractionService.extractWithSpringAiParagraph(file.getBytes()));
    }

    /** Apache PDFBox - 전체 텍스트 한번에 추출 */
    @PostMapping("/extract/pdfbox/fulltext")
    public ResponseEntity<ExtractionResult> extractPdfBoxFullText(
            @RequestParam("file") MultipartFile file) throws Exception {
        return ResponseEntity.ok(extractionService.extractWithPdfBoxFullText(file.getBytes()));
    }

    /** Apache PDFBox - 페이지별 순차 추출 */
    @PostMapping("/extract/pdfbox/perpage")
    public ResponseEntity<ExtractionResult> extractPdfBoxPerPage(
            @RequestParam("file") MultipartFile file) throws Exception {
        return ResponseEntity.ok(extractionService.extractWithPdfBoxPerPage(file.getBytes()));
    }

    /** Apache Tika AutoDetectParser - 콘텐츠 + 풍부한 메타데이터 */
    @PostMapping("/extract/tika")
    public ResponseEntity<ExtractionResult> extractWithTika(
            @RequestParam("file") MultipartFile file) throws Exception {
        return ResponseEntity.ok(extractionService.extractWithTika(file.getBytes()));
    }

    /** 5가지 방법 모두 실행 후 결과 목록 반환 */
    @PostMapping("/extract/all")
    public ResponseEntity<List<ExtractionResult>> extractAll(
            @RequestParam("file") MultipartFile file) throws Exception {
        return ResponseEntity.ok(extractionService.extractAll(file.getBytes()));
    }

    /** PDF → Word 변환 (단일 추출 방법 선택) */
    @PostMapping("/convert/word")
    public ResponseEntity<byte[]> convertToWord(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "method", defaultValue = "pdfbox_fulltext") String method) throws Exception {

        byte[] pdfBytes = file.getBytes();
        ExtractionResult result = switch (method) {
            case "spring_ai_page"      -> extractionService.extractWithSpringAiPage(pdfBytes);
            case "spring_ai_paragraph" -> extractionService.extractWithSpringAiParagraph(pdfBytes);
            case "pdfbox_perpage"      -> extractionService.extractWithPdfBoxPerPage(pdfBytes);
            case "tika"                -> extractionService.extractWithTika(pdfBytes);
            default                    -> extractionService.extractWithPdfBoxFullText(pdfBytes);
        };

        byte[] wordBytes = wordService.generateWord(result);
        String baseName = file.getOriginalFilename() != null
                ? file.getOriginalFilename().replaceAll("\\.pdf$", "") : "output";
        String encoded = URLEncoder.encode(baseName + "_" + method + ".docx", StandardCharsets.UTF_8);

        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(
                        "application/vnd.openxmlformats-officedocument.wordprocessingml.document"))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename*=UTF-8''" + encoded)
                .body(wordBytes);
    }

    /** PDF → Word 변환 (5가지 방법 모두 통합 문서) */
    @PostMapping("/convert/word/all")
    public ResponseEntity<byte[]> convertAllToWord(
            @RequestParam("file") MultipartFile file) throws Exception {

        List<ExtractionResult> results = extractionService.extractAll(file.getBytes());
        byte[] wordBytes = wordService.generateWordFromAllResults(
                results,
                file.getOriginalFilename() != null ? file.getOriginalFilename() : "unknown.pdf");

        String baseName = file.getOriginalFilename() != null
                ? file.getOriginalFilename().replaceAll("\\.pdf$", "") : "output";
        String encoded = URLEncoder.encode(baseName + "_all_methods.docx", StandardCharsets.UTF_8);

        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(
                        "application/vnd.openxmlformats-officedocument.wordprocessingml.document"))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename*=UTF-8''" + encoded)
                .body(wordBytes);
    }
}
