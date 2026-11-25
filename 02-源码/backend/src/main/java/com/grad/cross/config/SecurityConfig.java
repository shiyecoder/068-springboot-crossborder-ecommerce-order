package com.grad.cross.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.grad.cross.common.R;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

/**
 * 安全配置：无状态 JWT。
 *
 * JwtFilter 把 roleCode 直接写成 authority（不加 ROLE_ 前缀），因此这里统一用
 * hasAuthority / hasAnyAuthority，避免 hasRole 自动补前缀导致所有写接口 403。
 *
 * 角色编码与 sys_role.role_code 一致：
 * admin（系统管理员）、operator（运营专员）、warehouse（仓库管理员）、
 * customs（报关专员）、finance（财务人员）、logistics（物流跟单员）、buyer（普通用户）。
 *
 * 需求第 2 节：菜单权限 + 按钮权限 + 数据范围三层控制；前端隐藏按钮不等于授权，
 * 所有写接口必须在这里与 Service 内再复核一次。
 */
@Configuration
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtFilter jwtFilter;
    private final ObjectMapper objectMapper;

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http.csrf(csrf -> csrf.disable())
            .cors(cors -> cors.configurationSource(corsSource()))
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .exceptionHandling(e -> e
                .authenticationEntryPoint((req, res, ex) -> write(res, 401, 4010, "登录已失效，请重新登录"))
                .accessDeniedHandler((req, res, ex) -> write(res, 403, 4030, "没有该操作的权限")))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                .requestMatchers("/api/auth/login", "/uploads/**", "/error").permitAll()
                .requestMatchers("/api/auth/**").authenticated()
                // 公告：读全员可看，写只给管理员
                .requestMatchers(HttpMethod.POST, "/api/system/notice/**").hasAuthority("admin")
                .requestMatchers(HttpMethod.PUT, "/api/system/notice/**").hasAuthority("admin")
                .requestMatchers(HttpMethod.DELETE, "/api/system/notice/**").hasAuthority("admin")
                // 字典、公告、站内消息、个人中心：登录即可
                .requestMatchers("/api/meta/**", "/api/me/**", "/api/system/notice/**",
                        "/api/system/message/**").authenticated()
                // 看板与统计：所有业务角色可读，数据范围在 Service 内收窄
                .requestMatchers(HttpMethod.GET, "/api/dashboard/**", "/api/stat/**").authenticated()
                // 业务只读接口：登录用户均可读
                .requestMatchers(HttpMethod.GET, "/api/cross-sku/**", "/api/oversea-warehouse/**",
                        "/api/warehouse-stock/**", "/api/cross-order/**", "/api/customs-declaration/**",
                        "/api/exchange-rate/**", "/api/logistics-track/**", "/api/return-package/**",
                        "/api/risk/**", "/api/replenish/**").authenticated()

                // ---------- 系统管理：仅 admin ----------
                .requestMatchers("/api/system/user/**", "/api/system/role/**", "/api/system/menu/**",
                        "/api/system/dict/**", "/api/system/log/**").hasAuthority("admin")

                // ---------- 商品 SKU：运营专员维护 ----------
                .requestMatchers(HttpMethod.POST, "/api/cross-sku").hasAnyAuthority("admin", "operator")
                .requestMatchers(HttpMethod.PUT, "/api/cross-sku/**").hasAnyAuthority("admin", "operator")
                .requestMatchers(HttpMethod.DELETE, "/api/cross-sku/**").hasAuthority("admin")

                // ---------- 海外仓与库存：仓库管理员维护 ----------
                .requestMatchers(HttpMethod.POST, "/api/oversea-warehouse", "/api/warehouse-stock",
                        "/api/warehouse-stock/*/replenish", "/api/replenish/**")
                        .hasAnyAuthority("admin", "warehouse")
                .requestMatchers(HttpMethod.PUT, "/api/oversea-warehouse/**", "/api/warehouse-stock/**")
                        .hasAnyAuthority("admin", "warehouse")
                .requestMatchers(HttpMethod.DELETE, "/api/oversea-warehouse/**", "/api/warehouse-stock/**")
                        .hasAuthority("admin")

                // ---------- 订单：运营专员审核 / 选仓 / 确认风险 ----------
                .requestMatchers(HttpMethod.POST, "/api/cross-order", "/api/cross-order/*/audit",
                        "/api/cross-order/*/reject", "/api/cross-order/*/warehouse",
                        "/api/cross-order/*/confirm-risk").hasAnyAuthority("admin", "operator")

                // ---------- 报关：报关专员 ----------
                .requestMatchers(HttpMethod.POST, "/api/customs-declaration",
                        "/api/customs-declaration/*/declare", "/api/customs-declaration/*/release",
                        "/api/customs-declaration/*/void", "/api/customs-declaration/*/inspect")
                        .hasAnyAuthority("admin", "customs")
                .requestMatchers(HttpMethod.PUT, "/api/customs-declaration/**")
                        .hasAnyAuthority("admin", "customs")

                // ---------- 汇率：财务人员 ----------
                .requestMatchers(HttpMethod.POST, "/api/exchange-rate", "/api/exchange-rate/*/publish")
                        .hasAnyAuthority("admin", "finance")
                .requestMatchers(HttpMethod.PUT, "/api/exchange-rate/**")
                        .hasAnyAuthority("admin", "finance")
                .requestMatchers(HttpMethod.DELETE, "/api/exchange-rate/**").hasAuthority("admin")

                // ---------- 物流节点：物流跟单员 ----------
                .requestMatchers(HttpMethod.POST, "/api/logistics-track",
                        "/api/logistics-track/*/mark").hasAnyAuthority("admin", "logistics")
                .requestMatchers(HttpMethod.PUT, "/api/logistics-track/**")
                        .hasAnyAuthority("admin", "logistics")

                // ---------- 退件：报关发起、仓库入仓确认 ----------
                .requestMatchers(HttpMethod.POST, "/api/return-package").hasAnyAuthority("admin", "customs")
                .requestMatchers(HttpMethod.POST, "/api/return-package/*/confirm")
                        .hasAnyAuthority("admin", "warehouse")
                .requestMatchers(HttpMethod.POST, "/api/return-package/*/handle")
                        .hasAnyAuthority("admin", "warehouse", "operator")
                .requestMatchers(HttpMethod.PUT, "/api/return-package/**").hasAnyAuthority("admin", "customs")

                // ---------- 风控：规则配置与人工修正 ----------
                .requestMatchers(HttpMethod.POST, "/api/risk/rule").hasAnyAuthority("admin", "operator")
                .requestMatchers(HttpMethod.POST, "/api/risk/*/correct", "/api/risk/*/recalc")
                        .hasAnyAuthority("admin", "operator")
                .requestMatchers(HttpMethod.PUT, "/api/risk-rule/**").hasAnyAuthority("admin", "operator")
                .requestMatchers(HttpMethod.POST, "/api/risk-rule/**").hasAnyAuthority("admin", "operator")

                .anyRequest().authenticated())
            .addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    private void write(jakarta.servlet.http.HttpServletResponse res, int status, int code, String msg)
            throws java.io.IOException {
        res.setStatus(status);
        res.setContentType("application/json;charset=UTF-8");
        res.getWriter().write(objectMapper.writeValueAsString(R.fail(code, msg)));
    }

    private CorsConfigurationSource corsSource() {
        CorsConfiguration cfg = new CorsConfiguration();
        cfg.setAllowedOriginPatterns(List.of("*"));
        cfg.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        cfg.setAllowedHeaders(List.of("*"));
        cfg.setAllowCredentials(true);
        UrlBasedCorsConfigurationSource src = new UrlBasedCorsConfigurationSource();
        src.registerCorsConfiguration("/**", cfg);
        return src;
    }
}
