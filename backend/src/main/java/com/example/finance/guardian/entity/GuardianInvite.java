package com.example.finance.guardian.entity;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class GuardianInvite {
    private Long id;
    private Long wardUserId;
    private String code;
    private LocalDateTime expiresAt;
    private LocalDateTime usedAt;
    private LocalDateTime createTime;
}
