package com.example.finance.guardian.controller;

import com.example.finance.common.Result;
import com.example.finance.common.SessionContext;
import com.example.finance.guardian.service.GuardianService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/user")
@RequiredArgsConstructor
public class UserGuardianController {

    private final GuardianService guardianService;

    @GetMapping("/guardians")
    public Result<Map<String, Object>> guardians() {
        return Result.ok(guardianService.wardView(SessionContext.userId()));
    }

    @PostMapping("/guardian-invite")
    public Result<Map<String, Object>> createInvite() {
        return Result.ok(guardianService.createInvite(SessionContext.userId()));
    }

    @PostMapping("/guardians/{id}/approve")
    public Result<Void> approve(@PathVariable Long id) {
        guardianService.approve(SessionContext.userId(), id);
        return Result.ok();
    }

    @PostMapping("/guardians/{id}/reject")
    public Result<Void> reject(@PathVariable Long id) {
        guardianService.reject(SessionContext.userId(), id);
        return Result.ok();
    }

    @PutMapping("/guardians/{id}/scope")
    public Result<Void> updateScope(@PathVariable Long id, @RequestBody Map<String, Object> scope) {
        guardianService.updateScope(SessionContext.userId(), id, scope);
        return Result.ok();
    }

    @DeleteMapping("/guardians/{id}")
    public Result<Void> unbind(@PathVariable Long id) {
        guardianService.unbindByWard(SessionContext.userId(), id);
        return Result.ok();
    }

    @GetMapping("/privacy-access")
    public Result<List<Map<String, Object>>> accessLogs() {
        return Result.ok(guardianService.accessLogs(SessionContext.userId()));
    }
}
