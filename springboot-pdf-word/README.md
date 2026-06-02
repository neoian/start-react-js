# PDF OpenDataLoader - Spring Boot 예제

Spring AI, Apache PDFBox, Apache Tika를 활용하여 PDF에서 텍스트/메타데이터를 추출하고, Apache POI로 Word(.docx) 파일로 변환하는 Spring Boot 예제입니다.

## 킬 기술 스택

| 기술 | 설명 |
|---|---|
| Spring Boot 3.3.5 | 웹 프레임워크 |
| Spring AI 1.0.0 `spring-ai-pdf-document-reader` | PDF OpenDataLoader |
| Apache PDFBox 3.0.2 | PDF 직접 추출 |
| Apache Tika 2.9.1 | 메타데이터 + 콘텐츠 추출 |
| Apache POI 5.3.0 | Word(.docx) 생성 |
| Java 17 | |

## 5가지 PDF 추출 방법

### 1. Spring AI - `PagePdfDocumentReader`
- PDF를 **페이지 단위**로 추출
- 각 페이지가 `Document` 객체로 반환됨
- `PdfDocumentReaderConfig.builder().withPagesPerDocument(1).build()` 설정 가능

### 2. Spring AI - `ParagraphPdfDocumentReader`
- PDF의 **TOC/북마크**를 기준으로 섹션별 분리
- PDF에 TOC가 없는 경우 전체 텍스트로 반환됨

### 3. Apache PDFBox - 전체 텍스트 추출
- `PDFTextStripper.getText(document)`로 모든 페이지 텍스트 한번에 추출
- `sortByPosition=true`로 레이아웃 순서 보존
- 별도 메타데이터 포함 (제목, 작성자, 생성일 등)

### 4. Apache PDFBox - 페이지별 순차 추출
- `setStartPage(i) / setEndPage(i)`로 페이지 하나씩 추출
- 페이지별 문자 수 / 줄 수 통계 제공

### 5. Apache Tika - AutoDetectParser
- PDF 포맷 자동 감지 후 콘텐츠 + 메타데이터 추출
- Content-Type, 작성 도구, 날짜 등 풍부한 메타데이터 제공

## API 엔드포인트

| Method | URL | 설명 |
|--------|-----|------|
| POST | `/api/pdf/extract/page` | Spring AI 페이지별 추출 |
| POST | `/api/pdf/extract/paragraph` | Spring AI 문단별 추출 |
| POST | `/api/pdf/extract/pdfbox/fulltext` | PDFBox 전체 텍스트 |
| POST | `/api/pdf/extract/pdfbox/perpage` | PDFBox 페이지별 |
| POST | `/api/pdf/extract/tika` | Tika AutoDetect |
| POST | `/api/pdf/extract/all` | 5가지 모두 실행 |
| POST | `/api/pdf/convert/word` | 단일 방법 Word 변환 |
| POST | `/api/pdf/convert/word/all` | 5가지 통합 Word 변환 |

단일 추출 시 `method` 쿼리파라미터로 방법 선택:
- `pdfbox_fulltext` (default)
- `spring_ai_page`
- `spring_ai_paragraph`  
- `pdfbox_perpage`
- `tika`

## 실행 방법

```bash
cd springboot-pdf-word
mvn spring-boot:run
```

브라우저에서 `http://localhost:8080` 접속하면 HTML 테스트 화면이 열립니다.

## 프로젝트 구조

```
springboot-pdf-word/
├── pom.xml
└── src/main/
    ├── java/com/example/pdfword/
    │   ├── PdfWordApplication.java
    │   ├── controller/
    │   │   └── PdfController.java          (REST API)
    │   ├── model/
    │   │   ├── ExtractionResult.java       (추출 결과 DTO)
    │   │   └── PageContent.java            (페이지별 콘텐츠 DTO)
    │   └── service/
    │       ├── PdfExtractionService.java   (5가지 추출 로직)
    │       └── WordGenerationService.java  (Apache POI Word 생성)
    └── resources/
        ├── application.properties
        └── static/
            └── index.html                  (HTML 테스트 화면)
```
