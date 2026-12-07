package com.example.finance.common;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 用户身份枚举与中文标签的唯一来源，避免前后端与多处规则各写一套。
 */
public final class IdentityLabels {

    public static final Map<String, String> ALL = new LinkedHashMap<>();

    static {
        ALL.put("MIDDLE_SCHOOL", "中学生");
        ALL.put("COLLEGE", "大学生");
        ALL.put("EMPLOYEE", "上班族");
        ALL.put("BOSS", "老板 / 个体");
        ALL.put("OTHER", "其他");
    }

    private IdentityLabels() {
    }

    public static String label(String identity) {
        if (identity == null) {
            return "未设置";
        }
        return ALL.getOrDefault(identity, "其他");
    }

    public static boolean valid(String identity) {
        return identity != null && ALL.containsKey(identity);
    }
}
