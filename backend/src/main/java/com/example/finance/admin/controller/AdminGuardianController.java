package com.example.finance.admin.controller;

import com.example.finance.admin.service.AdminGuardianService;
import com.example.finance.common.PageResult;
import com.example.finance.common.Result;
import com.example.finance.common.SessionContext;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/admin/guardian-bindings")
@RequiredArgsConstructor
public class AdminGuardianController {

    private final AdminGuardianService guardianService;

    @GetMapping
    public Result<PageResult<Map<String, Object>>> page(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") int pageNum,
            @RequestParam(defaultValue = "10") int pageSize) {
        return Result.ok(guardianService.page(status, keyword, pageNum, pageSize));
    }

    @PostMapping("/{id}/unbind")
    public Result<Void> forceUnbind(@PathVariable Long id, @RequestBody Map<String, String> body) {
        guardianService.forceUnbind(id, body.get("reason"), SessionContext.userId());
        return Result.ok();
    }

    @GetMapping("/export")
    public ResponseEntity<byte[]> export(@RequestParam(required = false) String status,
                                         @RequestParam(required = false) String keyword) {
        byte[] data = guardianService.exportCsv(status, keyword);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"guardian-bindings.csv\"")
                .contentType(MediaType.parseMediaType("text/csv;charset=UTF-8"))
                .body(data);
    }
}
