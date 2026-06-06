---
theme: slide
---

# Chapter 10：CSRF、CORS 與前後端分離安全

## 保護跨域與跨站請求

---

## 🎯 學習目標

- 理解 CSRF 攻擊原理與防護策略
- 認識 CORS 機制與 Spring Security 設定
- 設定前後端分離的安全策略
- Cookie SameSite 屬性
- Content Security Policy (CSP) 標頭

---

## 🧠 CSRF 攻擊原理

```
【攻擊場景】
1. 使用者登入 bank.com（Cookie 已存）
2. 使用者在另一個分頁打開 evil.com
3. evil.com 偷偷發送：
   <form action="bank.com/transfer" method="POST">
     <input name="to" value="hacker">
     <input name="amount" value="100000">
   </form>
   <script>document.forms[0].submit()</script>
4. 瀏覽器自動帶上 bank.com 的 Cookie
5. bank.com 以為是使用者操作 → 轉帳成功

【防禦：CSRF Token】
伺服器產生隨機 Token → 放在表單隱藏欄位
POST 時帶上 Token → 伺服器驗證
evil.com 無法取得這個 Token
```

---

## 🧠 Spring Security CSRF 防護

```java
// 預設已啟用（Session-based 應用）
// Thymeleaf 表單自動帶入 CSRF Token

// 自訂 CSRF 設定
@Bean
public SecurityFilterChain securityFilterChain(
        HttpSecurity http) throws Exception {
    http
        .csrf(csrf -> csrf
            .csrfTokenRepository(
                CookieCsrfTokenRepository
                    .withHttpOnlyFalse())
            .csrfTokenRequestHandler(
                new CsrfTokenRequestAttributeHandler())
            .ignoringRequestMatchers(
                "/api/auth/**",     // 登入不需要 CSRF
                "/h2-console/**"    // H2 Console 不需要 CSRF
            )
        );
    return http.build();
}
```

---

## 🧠 何時需要 CSRF？

| 場景 | CSRF | 原因 |
|------|------|------|
| Thymeleaf/Session 應用 | ✅ 需要 | Cookie 自動帶入，攻擊可行 |
| REST API + JWT | ❌ 可關閉 | Token 在 Header，不會自動帶入 |
| 前後端分離 + Cookie | ✅ 需要 | 仍需防護 |
| 無狀態 API | ❌ 可關閉 | 沒有 Session 可被利用 |

---

## 🧠 CORS 機制

```
【同源政策 (Same-Origin Policy)】
瀏覽器預設禁止跨域請求
http://localhost:3000 → http://localhost:8080/api
              ↑ 不同 port = 不同源

【CORS = Cross-Origin Resource Sharing】
伺服器透過 HTTP Header 告訴瀏覽器：
「這些來源可以存取我」
```

---

## 🔧 CORS 設定

```java
@Configuration
public class CorsConfig {

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(List.of(
            "http://localhost:3000",   // React
            "http://localhost:5173"    // Vue
        ));
        config.setAllowedMethods(List.of(
            "GET", "POST", "PUT", "DELETE", "OPTIONS"
        ));
        config.setAllowedHeaders(List.of("*"));
        config.setAllowCredentials(true);  // 允許 Cookie
        config.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source =
            new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration(
            "/api/**", config);
        return source;
    }
}
```

---

## 🔧 SecurityConfig 整合 CORS

```java
@Bean
public SecurityFilterChain securityFilterChain(
        HttpSecurity http) throws Exception {
    http
        .cors(cors -> cors
            .configurationSource(corsConfigurationSource())
        )
        .csrf(csrf -> csrf.disable())  // JWT 模式可關
        .sessionManagement(session ->
            session.sessionCreationPolicy(
                SessionCreationPolicy.STATELESS)
        )
        .authorizeHttpRequests(auth -> auth
            .requestMatchers("/api/auth/**").permitAll()
            .requestMatchers(HttpMethod.GET,
                "/api/products/**").permitAll()
            .anyRequest().authenticated()
        );
    return http.build();
}
```

---

## 🧠 Cookie SameSite 屬性

```
SameSite=Strict  → 完全不傳第三方 Cookie
SameSite=Lax     → 只允許 top-level navigation 時傳送（預設）
SameSite=None    → 總是傳送（需搭配 Secure）

Spring Session:
server.servlet.session.cookie.same-site=lax
```

```java
// 程式設定
@Bean
public CookieSerializer cookieSerializer() {
    DefaultCookieSerializer serializer =
        new DefaultCookieSerializer();
    serializer.setSameSite("Lax");
    return serializer;
}
```

---

## 🔒 Content Security Policy (CSP)

```java
@Bean
public SecurityFilterChain securityFilterChain(
        HttpSecurity http) throws Exception {
    http
        .headers(headers -> headers
            .contentSecurityPolicy(csp -> csp
                .policyDirectives(
                    "default-src 'self'; " +
                    "script-src 'self'; " +
                    "style-src 'self' 'unsafe-inline'; " +
                    "img-src 'self' data:;"
                )
            )
        );
    return http.build();
}
```

---

## 🔒 安全標頭總覽

```java
http.headers(headers -> headers
    .contentSecurityPolicy(csp -> csp
        .policyDirectives("default-src 'self'")
    )
    .frameOptions(frame -> frame.deny())   // 禁止 iframe
    .xssProtection(xss -> xss
        .headerValue(XXssProtectionHeaderWriter
            .HeaderValue.ENABLED_MODE_BLOCK)
    )
    .httpStrictTransportSecurity(hsts -> hsts
        .includeSubDomains(true)
        .maxAgeInSeconds(31536000)
    )
);
```

---

## 🧪 驗證 CORS

```bash
# Preflight 請求（OPTIONS）
curl -X OPTIONS http://localhost:8080/api/products \
  -H "Origin: http://localhost:3000" \
  -H "Access-Control-Request-Method: GET" \
  -v

# 檢查回應標頭
# Access-Control-Allow-Origin: http://localhost:3000
# Access-Control-Allow-Methods: GET,POST,PUT,DELETE
```

---

## 🧪 驗證 CSRF

```bash
# Session 模式：沒有 CSRF Token → 403
curl -X POST http://localhost:8080/api/products \
  -H "Content-Type: application/json" \
  -b cookie.txt \
  -d '{"name":"test","price":100}'
# → 403 Forbidden

# 取得 CSRF Token（如果有 expose endpoint）
curl http://localhost:8080/csrf -b cookie.txt
# → {"token":"abc123..."}

# 帶上 Token
curl -X POST http://localhost:8080/api/products \
  -H "Content-Type: application/json" \
  -H "X-CSRF-TOKEN: abc123..." \
  -b cookie.txt \
  -d '{"name":"test","price":100}'
# → 200 OK
```

---

## 🏋️ 練習題

1. 建立一個簡單的 React/Vue 前端，測試 CORS 是否正常
2. 改用 `CookieCsrfTokenRepository`，比較與 Session 的差異
3. 設定 CSP 標頭，並故意違反看看瀏覽器報錯
4. 研究 `SameSite=Strict` 對登入流程的影響

---

## 📦 本章完整程式碼

專案 GitHub：`spring-security-course/chapter-10`

本章重點回顧：
- ✅ CSRF 利用 Cookie 自動帶入的特性攻擊
- ✅ JWT 無狀態 API 可安全關閉 CSRF
- ✅ CORS 透過 HTTP Header 控制跨域
- ✅ SameSite Cookie 是額外的 CSRF 防線
- ✅ CSP 防止 XSS 攻擊

下一章：OAuth2 / OIDC 第三方登入！
