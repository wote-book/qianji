package com.example.finance.record.entity;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

@Data
public class Record {
    private Long id;
    private Long userId;
    private Long accountId;
    private Long categoryId;
    private BigDecimal amount;
    private String type;
    private LocalDate recordDate;

    @JsonFormat(pattern = "HH:mm")
    private LocalTime recordTime;

    private String remark;
    private String source;
    private String dedupKey;
    private LocalDateTime createTime;

    /** 展示字段（联表查询） */
    private String accountName;
    private String categoryName;
}
