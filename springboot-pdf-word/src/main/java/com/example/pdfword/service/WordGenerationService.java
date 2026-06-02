package com.example.pdfword.service;

import com.example.pdfword.model.ExtractionResult;
import com.example.pdfword.model.PageContent;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.xwpf.usermodel.*;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.util.List;
import java.util.Map;

/**
 * Apache POI XWPF를 사용하여 추출된 PDF 내용을 Word(.docx) 파일로 변환합니다.
 */
@Slf4j
@Service
public class WordGenerationService {

    /**
     * 단일 추출 결과를 Word 파일로 변환합니다.
     */
    public byte[] generateWord(ExtractionResult result) throws Exception {
        try (XWPFDocument doc = new XWPFDocument();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {

            addTitle(doc, "PDF 추출 결과 보고서");
            addSubTitle(doc, "추출 방법: " + result.getMethod());
            addSpacer(doc);

            if (result.getDescription() != null) {
                addHeading(doc, "방법 설명", 1);
                addBody(doc, result.getDescription());
                addSpacer(doc);
            }

            addHeading(doc, "추출 통계", 1);
            addKeyValue(doc, "총 페이지 수", String.valueOf(result.getTotalPages()));
            addKeyValue(doc, "추출 소요 시간", result.getExtractionTimeMs() + "ms");
            addKeyValue(doc, "추출 성공", result.isSuccess() ? "성공" : "실패");
            if (!result.isSuccess()) {
                addKeyValue(doc, "오류 메시지", result.getErrorMessage());
            }
            addSpacer(doc);

            if (result.getMetadata() != null && !result.getMetadata().isEmpty()) {
                addHeading(doc, "메타데이터", 1);
                for (Map.Entry<String, String> e : result.getMetadata().entrySet()) {
                    addKeyValue(doc, e.getKey(), e.getValue());
                }
                addSpacer(doc);
            }

            if (result.getPages() != null && !result.getPages().isEmpty()) {
                addHeading(doc, "페이지별 내용", 1);
                for (PageContent page : result.getPages()) {
                    addHeading(doc, "[ 페이지 " + page.getPageNumber() + " ]", 2);
                    if (page.getMetadata() != null) {
                        addNote(doc, page.getMetadata());
                    }
                    if (page.getContent() != null && !page.getContent().isBlank()) {
                        addMultilineBody(doc, page.getContent());
                    }
                    addSpacer(doc);
                }
            } else if (result.getFullText() != null) {
                addHeading(doc, "추출된 전체 텍스트", 1);
                addMultilineBody(doc, result.getFullText());
            }

            doc.write(out);
            return out.toByteArray();
        }
    }

    /**
     * 모든 추출 방법 결과를 하나의 Word 파일로 통합합니다.
     */
    public byte[] generateWordFromAllResults(List<ExtractionResult> results, String filename) throws Exception {
        try (XWPFDocument doc = new XWPFDocument();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {

            addTitle(doc, "PDF 통합 추출 결과 보고서");
            addSubTitle(doc, "원본 파일: " + filename);
            addSubTitle(doc, "적용 추출 방법: " + results.size() + "가지");
            addSpacer(doc);

            // 요약 테이블
            addHeading(doc, "추출 방법 요약", 1);
            XWPFTable table = doc.createTable(results.size() + 1, 5);
            setCell(table, 0, 0, "추출 방법", true);
            setCell(table, 0, 1, "성공 여부", true);
            setCell(table, 0, 2, "총 페이지", true);
            setCell(table, 0, 3, "소요 시간", true);
            setCell(table, 0, 4, "추출 문자 수", true);

            for (int i = 0; i < results.size(); i++) {
                ExtractionResult r = results.get(i);
                int charCount = r.getFullText() != null ? r.getFullText().length() : 0;
                setCell(table, i + 1, 0, r.getMethod(), false);
                setCell(table, i + 1, 1, r.isSuccess() ? "성공" : "실패", false);
                setCell(table, i + 1, 2, String.valueOf(r.getTotalPages()), false);
                setCell(table, i + 1, 3, r.getExtractionTimeMs() + "ms", false);
                setCell(table, i + 1, 4, String.format("%,d", charCount), false);
            }
            addSpacer(doc);

            // 각 방법별 상세 내용
            for (ExtractionResult result : results) {
                addHeading(doc, result.getMethod(), 1);

                if (result.getDescription() != null) {
                    addNote(doc, result.getDescription());
                }

                if (!result.isSuccess()) {
                    addBody(doc, "오류: " + result.getErrorMessage());
                    addSpacer(doc);
                    continue;
                }

                addKeyValue(doc, "총 페이지", String.valueOf(result.getTotalPages()));
                addKeyValue(doc, "소요 시간", result.getExtractionTimeMs() + "ms");
                addKeyValue(doc, "추출 문자 수",
                        result.getFullText() != null
                                ? String.format("%,d자", result.getFullText().length())
                                : "0자");

                if (result.getMetadata() != null && !result.getMetadata().isEmpty()) {
                    addHeading(doc, "메타데이터", 2);
                    for (Map.Entry<String, String> e : result.getMetadata().entrySet()) {
                        addKeyValue(doc, e.getKey(), e.getValue());
                    }
                }

                // 최대 3페이지 미리보기
                if (result.getPages() != null && !result.getPages().isEmpty()) {
                    addHeading(doc, "내용 미리보기 (최대 3 섹션)", 2);
                    int previewCount = Math.min(3, result.getPages().size());
                    for (int i = 0; i < previewCount; i++) {
                        PageContent page = result.getPages().get(i);
                        addHeading(doc, "섹션 " + page.getPageNumber(), 3);
                        String preview = page.getContent() != null && page.getContent().length() > 600
                                ? page.getContent().substring(0, 600) + "..."
                                : page.getContent();
                        if (preview != null) addMultilineBody(doc, preview);
                    }
                } else if (result.getFullText() != null) {
                    addHeading(doc, "텍스트 미리보기", 2);
                    String preview = result.getFullText().length() > 1200
                            ? result.getFullText().substring(0, 1200) + "\n... (이하 생략)"
                            : result.getFullText();
                    addMultilineBody(doc, preview);
                }
                addSpacer(doc);
            }

            doc.write(out);
            return out.toByteArray();
        }
    }

    // ── 헬퍼 메서드 ──────────────────────────────────────────────────────

    private void addTitle(XWPFDocument doc, String text) {
        XWPFParagraph p = doc.createParagraph();
        p.setAlignment(ParagraphAlignment.CENTER);
        p.setSpacingAfter(200);
        XWPFRun r = p.createRun();
        r.setText(text);
        r.setBold(true);
        r.setFontSize(22);
        r.setFontFamily("맑은 고딕");
        r.setColor("1F497D");
    }

    private void addSubTitle(XWPFDocument doc, String text) {
        XWPFParagraph p = doc.createParagraph();
        p.setAlignment(ParagraphAlignment.CENTER);
        XWPFRun r = p.createRun();
        r.setText(text);
        r.setFontSize(11);
        r.setFontFamily("맑은 고딕");
        r.setColor("666666");
    }

    private void addHeading(XWPFDocument doc, String text, int level) {
        XWPFParagraph p = doc.createParagraph();
        p.setSpacingBefore(level == 1 ? 300 : 150);
        p.setSpacingAfter(80);
        XWPFRun r = p.createRun();
        r.setText(text);
        r.setBold(level <= 2);
        r.setFontFamily("맑은 고딕");
        switch (level) {
            case 1 -> { r.setFontSize(16); r.setColor("1F497D"); }
            case 2 -> { r.setFontSize(13); r.setColor("2E74B5"); }
            default -> { r.setFontSize(11); r.setColor("4472C4"); }
        }
    }

    private void addBody(XWPFDocument doc, String text) {
        XWPFParagraph p = doc.createParagraph();
        XWPFRun r = p.createRun();
        r.setText(text);
        r.setFontSize(10);
        r.setFontFamily("맑은 고딕");
    }

    private void addMultilineBody(XWPFDocument doc, String text) {
        for (String line : text.split("\n")) {
            if (!line.isBlank()) addBody(doc, line);
        }
    }

    private void addNote(XWPFDocument doc, String text) {
        XWPFParagraph p = doc.createParagraph();
        p.setIndentationLeft(400);
        XWPFRun r = p.createRun();
        r.setText(text);
        r.setItalic(true);
        r.setFontSize(9);
        r.setColor("888888");
        r.setFontFamily("맑은 고딕");
    }

    private void addKeyValue(XWPFDocument doc, String key, String value) {
        XWPFParagraph p = doc.createParagraph();
        p.setIndentationLeft(400);
        XWPFRun kr = p.createRun();
        kr.setText(key + ": ");
        kr.setBold(true);
        kr.setFontSize(10);
        kr.setFontFamily("맑은 고딕");
        XWPFRun vr = p.createRun();
        vr.setText(value != null ? value : "N/A");
        vr.setFontSize(10);
        vr.setFontFamily("맑은 고딕");
    }

    private void addSpacer(XWPFDocument doc) {
        doc.createParagraph();
    }

    private void setCell(XWPFTable table, int row, int col, String text, boolean header) {
        XWPFTableCell cell = table.getRow(row).getCell(col);
        if (cell == null) cell = table.getRow(row).addNewTableCell();
        cell.removeParagraph(0);
        XWPFParagraph p = cell.addParagraph();
        XWPFRun r = p.createRun();
        r.setText(text);
        r.setBold(header);
        r.setFontSize(9);
        r.setFontFamily("맑은 고딕");
        if (header) {
            r.setColor("FFFFFF");
            cell.setColor("2E74B5");
        }
    }
}
