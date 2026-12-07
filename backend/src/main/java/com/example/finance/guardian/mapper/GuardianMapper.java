package com.example.finance.guardian.mapper;

import com.example.finance.guardian.entity.GuardianAccessLog;
import com.example.finance.guardian.entity.GuardianBinding;
import com.example.finance.guardian.entity.GuardianBindingLog;
import com.example.finance.guardian.entity.GuardianInvite;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Mapper
public interface GuardianMapper {

    int insertInvite(GuardianInvite invite);

    GuardianInvite selectValidInvite(@Param("wardUserId") Long wardUserId);

    GuardianInvite selectByCode(@Param("code") String code);

    int markInviteUsed(@Param("id") Long id, @Param("usedAt") LocalDateTime usedAt);

    GuardianBinding selectById(@Param("id") Long id);

    GuardianBinding selectPair(@Param("guardianUserId") Long guardianUserId,
                               @Param("wardUserId") Long wardUserId);

    int insertBinding(GuardianBinding binding);

    int activate(@Param("id") Long id, @Param("activatedAt") LocalDateTime activatedAt);

    int updateStatus(@Param("id") Long id, @Param("status") String status);

    int updateScope(@Param("id") Long id, @Param("scopeJson") String scopeJson);

    int unbind(@Param("id") Long id,
               @Param("reason") String reason,
               @Param("byRole") String byRole,
               @Param("byId") Long byId,
               @Param("unboundAt") LocalDateTime unboundAt);

    int countActiveByGuardian(@Param("guardianUserId") Long guardianUserId);

    int countActiveByWard(@Param("wardUserId") Long wardUserId);

    List<Map<String, Object>> selectWardBindings(@Param("wardUserId") Long wardUserId);

    List<Map<String, Object>> selectWards(@Param("guardianUserId") Long guardianUserId);

    List<Map<String, Object>> selectAccessLogs(@Param("wardUserId") Long wardUserId, @Param("limit") int limit);

    int insertBindingLog(GuardianBindingLog log);

    int insertAccessLog(GuardianAccessLog log);

    List<Map<String, Object>> selectAdminPage(@Param("status") String status,
                                              @Param("keyword") String keyword,
                                              @Param("offset") int offset,
                                              @Param("limit") int limit);

    long countAdminPage(@Param("status") String status, @Param("keyword") String keyword);

    List<Map<String, Object>> selectAdminExport(@Param("status") String status,
                                                @Param("keyword") String keyword);

    long countActiveTotal();
}
