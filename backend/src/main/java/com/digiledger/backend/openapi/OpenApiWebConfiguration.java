package com.digiledger.backend.openapi;

import com.digiledger.backend.common.ApiResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import java.util.Set;

@Configuration
public class OpenApiWebConfiguration implements WebMvcConfigurer {
    private final OpenApiAccessService access;
    private final ObjectMapper json;
    public OpenApiWebConfiguration(OpenApiAccessService access, ObjectMapper json) {
        this.access = access; this.json = json;
    }
    @Override public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new HandlerInterceptor() {
            @Override public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
                response.setHeader("Cache-Control", "no-store");
                response.setHeader("X-Content-Type-Options", "nosniff");
                if ("OPTIONS".equals(request.getMethod())) return true;
                boolean mcp = (request.getContextPath() + McpController.PATH).equals(request.getRequestURI());
                boolean write = !mcp && !Set.of("GET", "HEAD").contains(request.getMethod());
                int status = access.authorize(request.getHeader("Authorization"), write);
                if (status == 0) return true;
                response.setStatus(status);
                response.setContentType("application/json;charset=UTF-8");
                if (status == 401) response.setHeader("WWW-Authenticate", "Bearer");
                String message = status == 401 ? "访问 Token 无效或缺失" : "开放 API 未启用或 Token 仅有只读权限";
                if (mcp) {
                    var error = json.createObjectNode().put("jsonrpc", "2.0");
                    error.putNull("id"); error.putObject("error").put("code", -32000).put("message", message);
                    json.writeValue(response.getWriter(), error);
                } else json.writeValue(response.getWriter(), ApiResponse.failure(status, message));
                return false;
            }
        }).addPathPatterns("/api/open/**");
    }
}
