package com.example.clienttracker.controller;

import com.example.clienttracker.service.CveReportService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class CveReportController {
    private final CveReportService reports;

    public CveReportController(CveReportService reports) {
        this.reports = reports;
    }

    @GetMapping("/reports/cve")
    public String report(Model model) {
        model.addAttribute("cveTasks", reports.openTasks());
        return "cve-report";
    }

    @GetMapping("/reports/cve/export")
    public ResponseEntity<byte[]> export() {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"cve-report.csv\"")
                .header(HttpHeaders.CONTENT_TYPE, "text/csv;charset=UTF-8")
                .body(reports.exportCsv());
    }
}
