package com.example.finance.guardian.service;

import com.example.finance.common.BizException;
import com.example.finance.common.IdentityLabels;
import com.example.finance.guardian.entity.GuardianAccessLog;
import com.example.finance.guardian.entity.GuardianBinding;
import com.example.finance.guardian.entity.GuardianBindingLog;
import com.example.finance.guardian.entity.GuardianInvite;
import com.example.finance.guardian.mapper.GuardianMapper;
import com.example.finance.user.entity.User;
import com.example.finance.user.mapper.UserMapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 监护关系：邀请码 -> 监护人申请 -> 被监护人确认 -> 授权范围 -> 解绑。
 * 所有读写都校验操作者自己的身份，不信任前端传的 user_id。
 */
@Service
@RequiredArgsConstructor
public class GuardianService {

    public static final String SCOPE_DEFAULT =
            "{\"categoryRatio\":true,\"budget\":true,\"incomeRange\":true,\"exactAmount\":false,\"trend\":true}";

    private static final int MAX_GUARDIANS_PER_WARD = 2;
    private static final int MAX_WARDS_PER_GUARDIAN = 3;
    private static final String CODE_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";

    private final GuardianMapper guardianMapper;
    private final UserMapper userMapper;
    private final SecureRandom random = new SecureRandom();
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> createInvite(Long wardUserId) {
        User me = requireUser(wardUserId);
        if (!"USER".equals(me.getRole())) {
            throw BizException.forbidden("只有普通用户可以邀请监护人");
        }
        GuardianInvite existing = guardianMapper.selectValidInvite(wardUserId);
        if (existing != null) {
            return inviteView(existing);
        }
        String code = null;
        for (int i = 0; i < 10; i++) {
            String candidate = randomCode();
            if (guardianMapper.selectByCode(candidate) == null) {
                code = candidate;
                break;
            }
        }
        if (code == null) {
            throw new BizException("邀请码生成失败，请重试");
        }
        GuardianInvite invite = new GuardianInvite();
        invite.setWardUserId(wardUserId);
        invite.setCode(code);
        invite.setExpiresAt(LocalDateTime.now().plusMinutes(10));
        guardianMapper.insertInvite(invite);
        return inviteView(invite);
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> bind(Long guardianUserId, String code) {
        if (!StringUtils.hasText(code)) {
            throw new BizException("请输入邀请码");
        }
        GuardianInvite invite = guardianMapper.selectByCode(code.trim().toUpperCase());
        if (invite == null || invite.getUsedAt() != null || invite.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new BizException("邀请码无效或已过期");
        }
        if (invite.getWardUserId().equals(guardianUserId)) {
            throw BizException.forbidden("不能绑定自己");
        }
        User ward = requireUser(invite.getWardUserId());
        if (!"USER".equals(ward.getRole())) {
            throw new BizException("该账号不是普通用户账号");
        }
        GuardianBinding existing = guardianMapper.selectPair(guardianUserId, ward.getId());
        if (existing != null) {
            throw BizException.conflict("已存在待确认或生效中的监护关系");
        }
        if (guardianMapper.countActiveByGuardian(guardianUserId) >= MAX_WARDS_PER_GUARDIAN) {
            throw BizException.conflict("每位监护人最多绑定 " + MAX_WARDS_PER_GUARDIAN + " 位用户");
        }
        if (guardianMapper.countActiveByWard(ward.getId()) >= MAX_GUARDIANS_PER_WARD) {
            throw BizException.conflict("该用户已绑定 " + MAX_GUARDIANS_PER_WARD + " 位监护人");
        }
        if (guardianMapper.markInviteUsed(invite.getId(), LocalDateTime.now()) == 0) {
            throw new BizException("邀请码已被使用");
        }

        GuardianBinding binding = new GuardianBinding();
        binding.setGuardianUserId(guardianUserId);
        binding.setWardUserId(ward.getId());
        binding.setStatus("PENDING");
        binding.setScopeJson(SCOPE_DEFAULT);
        guardianMapper.insertBinding(binding);
        writeLog(binding.getId(), "REQUEST", guardianUserId, "GUARDIAN", null);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("bindingId", binding.getId());
        result.put("wardNickname", ward.getNickname());
        result.put("status", "PENDING");
        result.put("message", "申请已发送，等待对方确认");
        return result;
    }

    @Transactional(rollbackFor = Exception.class)
    public void approve(Long wardUserId, Long bindingId) {
        GuardianBinding binding = requirePendingOfWard(wardUserId, bindingId);
        if (guardianMapper.countActiveByWard(wardUserId) >= MAX_GUARDIANS_PER_WARD) {
            throw BizException.conflict("最多只能绑定 " + MAX_GUARDIANS_PER_WARD + " 位监护人");
        }
        if (guardianMapper.countActiveByGuardian(binding.getGuardianUserId()) >= MAX_WARDS_PER_GUARDIAN) {
            throw BizException.conflict("对方监护人数已达上限");
        }
        if (guardianMapper.activate(bindingId, LocalDateTime.now()) == 0) {
            throw BizException.conflict("该申请状态已变化，请刷新");
        }
        writeLog(bindingId, "APPROVE", wardUserId, "USER", null);
    }

    @Transactional(rollbackFor = Exception.class)
    public void reject(Long wardUserId, Long bindingId) {
        requirePendingOfWard(wardUserId, bindingId);
        guardianMapper.updateStatus(bindingId, "REJECTED");
        writeLog(bindingId, "REJECT", wardUserId, "USER", null);
    }

    @Transactional(rollbackFor = Exception.class)
    public void updateScope(Long wardUserId, Long bindingId, Map<String, Object> scope) {
        GuardianBinding binding = guardianMapper.selectById(bindingId);
        if (binding == null || !wardUserId.equals(binding.getWardUserId()) || !"ACTIVE".equals(binding.getStatus())) {
            throw BizException.notFound();
        }
        Map<String, Object> current = parseScope(binding.getScopeJson());
        for (String key : new String[]{"categoryRatio", "budget", "incomeRange", "exactAmount", "trend"}) {
            if (scope.containsKey(key)) {
                current.put(key, Boolean.TRUE.equals(scope.get(key)));
            }
        }
        // 精确金额依赖区间授权；关闭区间时不允许单独开启精确金额
        if (Boolean.TRUE.equals(current.get("exactAmount")) && Boolean.FALSE.equals(current.get("incomeRange"))) {
            current.put("exactAmount", false);
        }
        String json;
        try {
            json = objectMapper.writeValueAsString(current);
        } catch (Exception e) {
            throw new BizException("授权范围保存失败");
        }
        guardianMapper.updateScope(bindingId, json);
        writeLog(bindingId, "SCOPE_UPDATE", wardUserId, "USER", null);
    }

    @Transactional(rollbackFor = Exception.class)
    public void unbindByWard(Long wardUserId, Long bindingId) {
        GuardianBinding binding = guardianMapper.selectById(bindingId);
        if (binding == null || !wardUserId.equals(binding.getWardUserId())
                || !List.of("PENDING", "ACTIVE").contains(binding.getStatus())) {
            throw BizException.notFound();
        }
        doUnbind(binding, "用户主动解绑", "USER", wardUserId);
    }

    @Transactional(rollbackFor = Exception.class)
    public void unbindByGuardian(Long guardianUserId, Long bindingId) {
        GuardianBinding binding = guardianMapper.selectById(bindingId);
        if (binding == null || !guardianUserId.equals(binding.getGuardianUserId())
                || !List.of("PENDING", "ACTIVE").contains(binding.getStatus())) {
            throw BizException.notFound();
        }
        doUnbind(binding, "监护人主动解绑", "GUARDIAN", guardianUserId);
    }

    public Map<String, Object> wardView(Long wardUserId) {
        Map<String, Object> result = new LinkedHashMap<>();
        GuardianInvite valid = guardianMapper.selectValidInvite(wardUserId);
        result.put("invite", valid == null ? null : inviteView(valid));
        result.put("bindings", guardianMapper.selectWardBindings(wardUserId));
        return result;
    }

    public Map<String, Object> guardianView(Long guardianUserId) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("wards", guardianMapper.selectWards(guardianUserId));
        result.put("maxWards", MAX_WARDS_PER_GUARDIAN);
        return result;
    }

    public List<Map<String, Object>> accessLogs(Long wardUserId) {
        return guardianMapper.selectAccessLogs(wardUserId, 50);
    }

    /** 校验监护人对某位用户存在生效关系，返回关系；否则 403。 */
    public GuardianBinding requireActiveBinding(Long guardianUserId, Long wardUserId) {
        GuardianBinding binding = guardianMapper.selectPair(guardianUserId, wardUserId);
        if (binding == null || !"ACTIVE".equals(binding.getStatus())) {
            throw BizException.forbidden("未与该用户建立有效的监护关系");
        }
        return binding;
    }

    public void recordAccess(GuardianBinding binding) {
        GuardianAccessLog log = new GuardianAccessLog();
        log.setBindingId(binding.getId());
        log.setGuardianUserId(binding.getGuardianUserId());
        log.setWardUserId(binding.getWardUserId());
        log.setScene("INSIGHT");
        guardianMapper.insertAccessLog(log);
    }

    public Map<String, Object> parseScope(String json) {
        if (!StringUtils.hasText(json)) {
            return defaultScope();
        }
        try {
            Map<String, Object> parsed = objectMapper.readValue(json, new TypeReference<>() {
            });
            Map<String, Object> merged = defaultScope();
            merged.putAll(parsed);
            return merged;
        } catch (Exception e) {
            return defaultScope();
        }
    }

    public String wardLabel(Long wardUserId) {
        User ward = userMapper.selectById(wardUserId);
        if (ward == null) {
            return "用户";
        }
        return StringUtils.hasText(ward.getNickname()) ? ward.getNickname() : ward.getUsername();
    }

    private Map<String, Object> defaultScope() {
        Map<String, Object> scope = new LinkedHashMap<>();
        scope.put("categoryRatio", true);
        scope.put("budget", true);
        scope.put("incomeRange", true);
        scope.put("exactAmount", false);
        scope.put("trend", true);
        return scope;
    }

    private Map<String, Object> inviteView(GuardianInvite invite) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("code", invite.getCode());
        result.put("expiresAt", invite.getExpiresAt());
        return result;
    }

    private void doUnbind(GuardianBinding binding, String reason, String role, Long operatorId) {
        guardianMapper.unbind(binding.getId(), reason, role, operatorId, LocalDateTime.now());
        writeLog(binding.getId(), "UNBIND", operatorId, role, reason);
    }

    private GuardianBinding requirePendingOfWard(Long wardUserId, Long bindingId) {
        GuardianBinding binding = guardianMapper.selectById(bindingId);
        if (binding == null || !wardUserId.equals(binding.getWardUserId()) || !"PENDING".equals(binding.getStatus())) {
            throw BizException.notFound();
        }
        return binding;
    }

    private User requireUser(Long id) {
        User user = userMapper.selectById(id);
        if (user == null) {
            throw BizException.notFound();
        }
        return user;
    }

    private void writeLog(Long bindingId, String action, Long operatorId, String role, String reason) {
        GuardianBindingLog log = new GuardianBindingLog();
        log.setBindingId(bindingId);
        log.setAction(action);
        log.setOperatorId(operatorId);
        log.setOperatorRole(role);
        log.setReason(reason);
        guardianMapper.insertBindingLog(log);
    }

    private String randomCode() {
        StringBuilder sb = new StringBuilder(6);
        for (int i = 0; i < 6; i++) {
            sb.append(CODE_CHARS.charAt(random.nextInt(CODE_CHARS.length())));
        }
        return sb.toString();
    }

    public String identityLabel(String identity) {
        return IdentityLabels.label(identity);
    }
}
