package com.example.finance.guardian.controller;

import com.example.finance.common.Result;
import com.example.finance.common.SessionContext;
import com.example.finance.guardian.service.GuardianInsightService;
import com.example.finance.guardian.service.GuardianService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/guardian")
@RequiredArgsConstructor
public class GuardianController {

    private final GuardianService guardianService;
    private final GuardianInsightService insightService;

    @PostMapping("/bind")
    public Result<Map<String, Object>> bind(@RequestBody Map<String, String> body) {
        return Result.ok(guardianService.bind(SessionContext.userId(), body.get("code")));
    }

    @GetMapping("/wards")
    public Result<Map<String, Object>> wards() {
        return Result.ok(guardianService.guardianView(SessionContext.userId()));
    }

    @GetMapping("/wards/{id}/insights")
    public Result<Map<String, Object>> insights(@PathVariable Long id, @RequestParam String month) {
        return Result.ok(insightService.insight(SessionContext.userId(), id, month));
    }

    @DeleteMapping("/bindings/{id}")
    public Result<Void> unbind(@PathVariable Long id) {
        guardianService.unbindByGuardian(SessionContext.userId(), id);
        return Result.ok();
    }
}
