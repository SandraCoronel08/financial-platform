package com.financialplatform.audit;

import java.util.Map;
import java.util.UUID;

import com.financialplatform.security.PlatformUser;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.HandlerMapping;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Audita cada consulta de un token de solo lectura antes de atenderla: si no se puede registrar, no se responde.
 * También quedan registrados los intentos sobre recursos inexistentes o de otro tenant.
 */
@Component
class AgentReadInterceptor implements HandlerInterceptor {

    private final AuditService audit;
    private final TransactionTemplate transaction;

    AgentReadInterceptor(AuditService audit, TransactionTemplate transaction) {
        this.audit = audit;
        this.transaction = transaction;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (!(authentication != null && authentication.getPrincipal() instanceof PlatformUser user)
                || !user.readOnly()) {
            return true;
        }
        AgentReadable readable = handler instanceof HandlerMethod method
                ? method.getMethodAnnotation(AgentReadable.class) : null;
        if (readable == null) {
            throw new AccessDeniedException("Consulta no disponible para tokens de solo lectura");
        }
        UUID id = pathId(request);
        if (id != null) {
            transaction.executeWithoutResult(_ -> audit.record(readable.action(), readable.entity(), id));
        }
        return true;
    }

    /** Null si el identificador es inválido: el controlador responderá 400 sin leer nada. */
    @SuppressWarnings("unchecked")
    private static UUID pathId(HttpServletRequest request) {
        var variables = (Map<String, String>) request.getAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE);
        String id = variables.values().iterator().next();
        try {
            return UUID.fromString(id);
        } catch (IllegalArgumentException _) {
            return null;
        }
    }

    @Configuration(proxyBeanMethods = false)
    static class Registration implements WebMvcConfigurer {

        private final AgentReadInterceptor interceptor;

        Registration(AgentReadInterceptor interceptor) {
            this.interceptor = interceptor;
        }

        @Override
        public void addInterceptors(InterceptorRegistry registry) {
            registry.addInterceptor(interceptor).addPathPatterns("/api/v1/**");
        }
    }
}
