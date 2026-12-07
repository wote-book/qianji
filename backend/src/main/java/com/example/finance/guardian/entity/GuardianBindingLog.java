package com.example.finance.guardian.entity;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class GuardianBindingLog {
    private Long id;
    private Long bindingId;
    private String action;
    private Long operatorId;
    private String operatorRole;
    private String reason;
    private LocalDateTime createTime;
}
