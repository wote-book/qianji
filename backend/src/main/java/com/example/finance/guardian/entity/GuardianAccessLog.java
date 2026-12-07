package com.example.finance.guardian.entity;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class GuardianAccessLog {
    private Long id;
    private Long bindingId;
    private Long guardianUserId;
    private Long wardUserId;
    private String scene;
    private LocalDateTime createTime;
}
