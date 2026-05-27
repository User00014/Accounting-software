package com.accounting.app.controller;

import com.accounting.app.domain.enums.EntryType;
import com.accounting.app.service.ImportExportService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Map;

@RestController
@RequestMapping("/api/import-export")
public class ImportExportController {

    private final ImportExportService importExportService;

    public ImportExportController(ImportExportService importExportService) {
        this.importExportService = importExportService;
    }

    @PostMapping(value = "/preview", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Map<String, Object> preview(@RequestParam("file") MultipartFile file) {
        return importExportService.previewFields(file);
    }

    @PostMapping(value = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Map<String, Object> importCsv(HttpServletRequest request,
                                         @RequestParam("files") MultipartFile[] files,
                                         @RequestParam(required = false) String mapping) {
        Long userId = (Long) request.getAttribute("currentUserId");
        return importExportService.importFiles(userId, files, mapping);
    }

    @GetMapping(value = "/export", produces = "text/csv;charset=UTF-8")
    public ResponseEntity<String> exportCsv(HttpServletRequest request,
                                            @RequestParam(required = false) String period,
                                            @RequestParam(required = false) String month,
                                            @RequestParam(required = false) LocalDate startDate,
                                            @RequestParam(required = false) LocalDate endDate,
                                            @RequestParam(required = false) EntryType type,
                                            @RequestParam(required = false) String categoryKeyword,
                                            @RequestParam(required = false) String accountKeyword,
                                            @RequestParam(required = false) String noteKeyword,
                                            @RequestParam(required = false) String keyword) {
        Long userId = (Long) request.getAttribute("currentUserId");
        String csv = importExportService.exportEntries(userId, period, month, startDate, endDate, type,
                categoryKeyword, accountKeyword, noteKeyword, keyword);
        String fileName = "bookkeeper-export-" + LocalDate.now() + ".csv";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(fileName, StandardCharsets.UTF_8)
                        .build()
                        .toString())
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(csv);
    }
}
