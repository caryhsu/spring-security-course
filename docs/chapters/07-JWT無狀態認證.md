---
theme: slide
---

# Chapter 07：REST API + JWT 無狀態認證

## Token-Based Authentication 實戰

---

## 🎯 學習目標

- 理解 Session vs Token 的差異
- 認識 JWT 結構（Header + Payload + Signature）
- 使用 jjwt 函式庫產出/驗證 Token
- 自訂 `OncePerRequestFilter` 攔截 JWT
- 將 SecurityFilterChain 改為 Stateless 模式

---

## 🧠 Session vs Token

```
【Session（傳統網頁）】
登入 → 伺服器建立 Session → 回傳 Cookie(JSESSIONID)
每次請求帶 Cookie → 伺服器查 Session → 取得使用者
問題：前後端分離、水平擴展困難

【Token（REST API）】
登入 → 伺服器發 JWT → 回傳 Token
每次請求帶 Authorization: Bearer <token>
伺服器驗證 Token 簽章 → 取得使用者
優勢：無狀態、任何服務都能驗證
```

---

## 🧠 JWT 結構

```
eyJhbGciOiJIUzI1NiJ9          ← Header  (Base64)
.
eyJzdWIiOiJhbGljZSIsInJvbGUiOiJVU0VSIn0  ← Payload (Base64)
.
Hk1...簽章...                   ← Signature (HMAC/RSA)
```

```json
// Header
{"alg": "HS256", "typ": "JWT"}

// Payload（不要放敏感資料！）
{
  "sub": "alice",
  "role": "USER",
  "iat": 1718000000,
  "exp": 1718600000
}
```

---

## 📦 加入 JWT 依賴

```xml
<dependency>
    <groupId>io.jsonwebtoken</groupId>
    <artifactId>jjwt-api</artifactId>
    <version>0.12.6</version>
</dependency>
<dependency>
    <groupId>io.jsonwebtoken</groupId>
    <artifactId>jjwt-impl</artifactId>
    <version>0.12.6</version>
    <scope>runtime</scope>
</dependency>
<dependency>
    <groupId>io.jsonwebtoken</groupId>
    <artifactId>jjwt-jackson</artifactId>
    <version>0.12.6</version>
    <scope>runtime</scope>
</dependency>
```

---

## 🔧 application.yml 新增

```yaml
app:
  jwt:
    secret: "dGhpcy1pcy1hLXZlcnktbG9uZy1zZWNyZXQta2V5LWZvci1qd3Qtc2lnbmluZw=="
    expiration-ms: 3600000  # 1 小時
```

---

## 🛠️ JwtTokenProvider

```java
package com.example.shop.security;

import io.jsonwebtoken.*;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import javax.crypto.SecretKey;
import java.util.Base64;
import java.util.Date;

@Component
public class JwtTokenProvider {

    private final SecretKey key;
    private final long expirationMs;

    public JwtTokenProvider(
            @Value("${app.jwt.secret}") String secret,
            @Value("${app.jwt.expiration-ms}") long expirationMs) {
        this.key = Keys.hmacShaKeyFor(
            Base64.getDecoder().decode(secret));
        this.expirationMs = expirationMs;
    }

    public String generateToken(String username, String role) {
        Date now = new Date();
        Date expiry = new Date(now.getTime() + expirationMs);

        return Jwts.builder()
            .subject(username)
            .claim("role", role)
            .issuedAt(now)
            .expiration(expiry)
            .signWith(key)
            .compact();
    }

    public String getUsername(String token) {
        return parseClaims(token).getSubject();
    }

    public String getRole(String token) {
        return parseClaims(token).get("role", String.class);
    }

    public boolean validateToken(String token) {
        try {
            parseClaims(token);
            return true;
        } catch (JwtException | IllegalArgumentException e) {
            return false;
        }
    }

    private Claims parseClaims(String token) {
        return Jwts.parser()
            .verifyWith(key)
            .build()
            .parseSignedClaims(token)
            .getPayload();
    }
}
```

---

## 🛠️ JwtAuthenticationFilter

```java
package com.example.shop.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication
    .UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority
    .SimpleGrantedAuthority;
import org.springframework.security.core.context
    .SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import java.io.IOException;
import java.util.List;

@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter
        extends OncePerRequestFilter {

    private final JwtTokenProvider jwtTokenProvider;

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain)
            throws ServletException, IOException {

        String token = extractToken(request);

        if (token != null && jwtTokenProvider.validateToken(token)) {
            String username = jwtTokenProvider.getUsername(token);
            String role = jwtTokenProvider.getRole(token);

            var authentication =
                new UsernamePasswordAuthenticationToken(
                    username, null,
                    List.of(new SimpleGrantedAuthority(
                        "ROLE_" + role))
                );
            SecurityContextHolder.getContext()
                .setAuthentication(authentication);
        }

        filterChain.doFilter(request, response);
    }

    private String extractToken(HttpServletRequest request) {
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith("Bearer ")) {
            return header.substring(7);
        }
        return null;
    }
}
```

---

## 🛠️ AuthController（登入端點）

```java
package com.example.shop.controller;

import com.example.shop.security.JwtTokenProvider;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication
    .AuthenticationManager;
import org.springframework.security.authentication
    .UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthenticationManager authManager;
    private final JwtTokenProvider jwtTokenProvider;

    @PostMapping("/login")
    public ResponseEntity<?> login(
            @RequestBody LoginRequest request) {
        Authentication auth = authManager.authenticate(
            new UsernamePasswordAuthenticationToken(
                request.username(), request.password())
        );

        String role = auth.getAuthorities()
            .iterator().next().getAuthority()
            .replace("ROLE_", "");

        String token = jwtTokenProvider.generateToken(
            auth.getName(), role);

        return ResponseEntity.ok(Map.of(
            "token", token,
            "username", auth.getName(),
            "role", role
        ));
    }
}

// LoginRequest 用 record 即可
record LoginRequest(String username, String password) {}
```

---

## 🔧 SecurityConfig — Stateless 模式

```java
@Bean
public SecurityFilterChain securityFilterChain(
        HttpSecurity http,
        JwtAuthenticationFilter jwtFilter) throws Exception {
    http
        .csrf(csrf -> csrf.disable())
        .sessionManagement(session ->
            session.sessionCreationPolicy(
                SessionCreationPolicy.STATELESS)
        )
        .authorizeHttpRequests(auth -> auth
            .requestMatchers("/api/auth/**").permitAll()
            .requestMatchers(HttpMethod.GET,
                "/api/products/**").permitAll()
            .requestMatchers(HttpMethod.POST,
                "/api/products/**").hasRole("ADMIN")
            .requestMatchers(HttpMethod.PUT,
                "/api/products/**").hasRole("ADMIN")
            .requestMatchers(HttpMethod.DELETE,
                "/api/products/**").hasRole("ADMIN")
            .anyRequest().authenticated()
        )
        .addFilterBefore(jwtFilter,
            UsernamePasswordAuthenticationFilter.class);

    return http.build();
}
```

---

## 🧪 測試 JWT 流程

```bash
# 1. 登入取得 Token
curl -X POST http://localhost:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"admin","password":"admin123"}'

# 回應：
# {"token":"eyJhbGciOi...","username":"admin","role":"ADMIN"}

# 2. 用 Token 存取 API
TOKEN="eyJhbGciOi..."

curl http://localhost:8080/api/products \
  -H "Authorization: Bearer $TOKEN"

# 3. 用 Token 新增商品
curl -X POST http://localhost:8080/api/products \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"name":"JWT商品","price":999,"stock":5}'

# 4. 錯誤 Token
curl http://localhost:8080/api/products \
  -H "Authorization: Bearer invalidtoken"
# → 403 Forbidden
```

---

## 🧠 Token 過期與 Refresh Token

```java
// 在 AuthController 新增
@PostMapping("/refresh")
public ResponseEntity<?> refresh(
        @RequestHeader("Authorization") String bearer) {

    String token = bearer.substring(7);
    if (jwtTokenProvider.validateToken(token)) {
        String username = jwtTokenProvider.getUsername(token);
        String role = jwtTokenProvider.getRole(token);
        String newToken = jwtTokenProvider.generateToken(
            username, role);
        return ResponseEntity.ok(Map.of("token", newToken));
    }
    return ResponseEntity.status(401).body(
        Map.of("error", "Invalid or expired token"));
}
```

---

## 📊 完整請求流程圖

```mermaid
sequenceDiagram
    participant C as Client (React/Vue)
    participant F as JwtAuthFilter
    participant A as AuthController
    participant S as SecurityFilterChain
    participant API as ProductApiController

    C->>A: POST /api/auth/login {user,pass}
    A->>A: 驗證帳密
    A-->>C: {token: "eyJ..."}

    C->>F: GET /api/products<br>Authorization: Bearer eyJ...
    F->>F: 解析 Token ✓
    F->>F: 設定 SecurityContext
    F->>S: 放行
    S->>API: 授權檢查 ✓
    API-->>C: 200 + [商品列表]
```

---

## 🏋️ 練習題

1. 在 JWT Payload 中加入 `userId` 欄位
2. 實作 Token 過期時回傳 401 而不是 403
3. 加入「登出」機制（黑名單或 Redis）
4. 使用 RSA 非對稱金鑰取代 HMAC 對稱金鑰

```java
// 練習 2 提示：在 JwtAuthenticationFilter 中
try {
    // parse token
} catch (ExpiredJwtException e) {
    response.setStatus(401);
    response.getWriter().write("Token expired");
    return;  // 不繼續 filter chain
}
```

---

## 📦 本章完整程式碼

專案 GitHub：`spring-security-course/chapter-07`

本章重點回顧：
- ✅ Session vs Token：無狀態 vs 有狀態
- ✅ JWT 結構：Header.Payload.Signature
- ✅ `JwtTokenProvider`：產生、驗證、解析
- ✅ `OncePerRequestFilter`：每個請求攔截 JWT
- ✅ `SessionCreationPolicy.STATELESS`：禁用 Session
- ✅ CSRF 可安全禁用（因為用 Token 而非 Cookie）

下一章：Method Security — @PreAuthorize 方法層級安全！
