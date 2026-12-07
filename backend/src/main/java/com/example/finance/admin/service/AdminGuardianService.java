package com.example.finance.admin.service;

import com.example.finance.common.BizException;
import com.example.finance.common.IdentityLabels;
import com.example.finance.common.PageResult;
import com.example.finance.guardian.entity.GuardianBinding;
import com.example.finance.guardian.entity.GuardianBindingLog;
import com.example.finance.guardian.mapper.GuardianMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 管理员只管理"关系"，不查看任何被监护人的账目内容。
 */
@Service
@RequiredArgsConstructor
public class AdminGuardianService {

    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final Map<String, String> STATUS_LABELS = Map.of(
            "PENDING", "待确认",
            "ACTIVE", "生效中",
            "REJECTED", "已拒绝",
            "UNBOUND", "已解绑"
    );

    private final GuardianMapper guardianMapper;

    public PageResult<Map<String, Object>> page(String status, String keyword, int pageNum, int pageSize) {
        int page = Math.max(pageNum, 1);
        int size = Math.min(Math.max(pageSize, 1), 100);
        List<Map<String, Object>> raw = guardianMapper.selectAdminPage(
                blankToNull(status), blankToNull(keyword), (page - 1) * size, size);
        long total = guardianMapper.countAdminPage(blankToNull(status), blankToNull(keyword));
        List<Map<String, Object>> list = new ArrayList<>();
        for (Map<String, Object> row : raw) {
            Map<String, Object> item = new LinkedHashMap<>(row);
            item.put("statusLabel", STATUS_LABELS.getOrDefault(String.valueOf(row.get("status")), "未知"));
            item.put("identityLabel", IdentityLabels.label((String) row.get("identity")));
            item.remove("identity");
            list.add(item);
        }
        return new PageResult<>(list, total, page, size);
    }

    @Transactional(rollbackFor = Exception.class)
    public void forceUnbind(Long id, String reason, Long adminId) {
        if (!StringUtils.hasText(reason)) {
            throw new BizException("请填写解绑原因");
        }
        GuardianBinding binding = guardianMapper.selectById(id);
        if (binding == null) {
            throw BizException.notFound();
        }
        if (!"PENDING".equals(binding.getStatus()) && !"ACTIVE".equals(binding.getStatus())) {
            throw BizException.conflict("该关系已结束，无需解绑");
        }
        guardianMapper.unbind(id, reason.trim(), "ADMIN", adminId, LocalDateTime.now());
        GuardianBindingLog log = new GuardianBindingLog();
        log.setBindingId(id);
        log.setAction("ADMIN_UNBIND");
        log.setOperatorId(adminId);
        log.setOperatorRole("ADMIN");
        log.setReason(reason.trim());
        guardianMapper.insertBindingLog(log);
    }

    public byte[] exportCsv(String status, String keyword) {
        List<Map<String, Object>> rows = guardianMapper.selectAdminExport(blankToNull(status), blankToNull(keyword));
        StringBuilder sb = new StringBuilder();
        sb.append('\uFEFF');
        sb.append("ID,监护人,被监护人,被监护人身份,状态,申请时间,生效时间,解绑时间,解绑原因\n");
        for (Map<String, Object> row : rows) {
            sb.append(row.get("id")).append(',')
                    .append(csv(row.get("guardianNickname"))).append(',')
                    .append(csv(row.get("wardNickname"))).append(',')
                    .append(csv(IdentityLabels.label((String) row.get("identity")))).append(',')
                    .append(csv(STATUS_LABELS.getOrDefault(String.valueOf(row.get("status")), "未知"))).append(',')
                    .append(csv(format(row.get("requestedAt")))).append(',')
                    .append(csv(format(row.get("activatedAt")))).append(',')
                    .append(csv(format(row.get("unboundAt")))).append(',')
                    .append(csv(row.get("unbindReason")))
                    .append('\n');
        }
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    private String blankToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    private String format(Object value) {
        if (value == null) {
            return "";
        }
        if (value instanceof LocalDateTime time) {
            return time.format(TIME_FORMAT);
        }
        return value.toString();
    }

    private String csv(Object value) {
        if (value == null) {
            return "";
        }
        String text = value.toString();
        if (text.contains(",") || text.contains("\"") || text.contains("\n")) {
            return "\"" + text.replace("\"", "\"\"") + "\"";
        }
        return text;
    }
}
