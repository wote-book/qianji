package com.example.finance.interceptor;

import com.example.finance.common.BizException;
import com.example.finance.common.SessionContext;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * 监护人端接口只允许 GUARDIAN 角色访问，管理员也不能越界查看。
 */
public class GuardianInterceptor implements HandlerInterceptor {

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!SessionContext.isGuardian()) {
            throw BizException.forbidden("仅监护人账号可访问");
        }
        return true;
    }
}
