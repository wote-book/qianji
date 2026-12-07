package com.example.finance.guardian.entity;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class GuardianBinding {
    private Long id;
    private Long guardianUserId;
    private Long wardUserId;
    private String status;
    private String scopeJson;
    private LocalDateTime requestedAt;
    private LocalDateTime activatedAt;
    private LocalDateTime unboundAt;
    private String unbindReason;
    private String unboundByRole;
    private Long unboundById;
}
