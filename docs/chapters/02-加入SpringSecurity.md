---
theme: slide
---

# Chapter 02：加入 Spring Security

## 認識 Spring Security 的預設行為

---

## 🎯 學習目標

- 加入 `spring-boot-starter-security` 依賴
- 觀察 Spring Security 的自動配置行為
- 理解預設密碼、Form Login、Basic Auth
- 透過 `application.yml` 自訂預設使用者
- 初步認識 SecurityFilterChain 概念

---

## 📦 加入依賴

```xml
<!-- pom.xml 新增這一段 -->
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-security</artifactId>
</dependency>
```

就這一行！什麼都不用寫，重啟應用。

---

## 🔍 重啟後的變化

```log
// 控制台輸出會多出這行：
Using generated security password: 8a3f2b1c-4d5e-6f7a-8b9c-0d1e2f3a4b5c
```

---

## 🔒 發生了什麼事？

| 行為 | 說明 |
|------|------|
| 所有端點都受保護 | 任何 HTTP 請求都需要認證 |
| 預設使用者 | `user` + 隨機密碼 |
| Form Login | `http://localhost:8080/login` |
| Logout | `http://localhost:8080/logout`（POST） |
| CSRF 啟用 | POST/PUT/DELETE 需要 CSRF token |
| Session 管理 | 登入後用 JSESSIONID cookie |

---

## 🧪 測試：未登入存取 API

```bash
# 嘗試存取 API → 被導向登入頁面！
curl -v http://localhost:8080/api/products

# 回應：
# HTTP/1.1 302
# Location: http://localhost:8080/login
```

---

## 🧪 測試：使用 Form Login

1. 打開瀏覽器訪問 `http://localhost:8080/api/products`
2. 自動被重導向到 `/login` 頁面
3. 輸入帳號 `user`，密碼從 console 複製
4. 登入成功後，回到原本要訪問的頁面

---

## 🧪 測試：使用 Basic Auth

```bash
# 用 curl 加上 Basic Auth
curl -u user:8a3f2b1c-4d5e-6f7a-8b9c-0d1e2f3a4b5c \
  http://localhost:8080/api/products

# 成功！回傳商品 JSON
```

---

## 🧪 測試：POST 需要 CSRF Token

```bash
# 沒有 CSRF token → 403 Forbidden
curl -X POST http://localhost:8080/api/products \
  -H "Content-Type: application/json" \
  -u user:xxxx \
  -d '{"name":"平板","price":10000,"stock":5}'

# HTTP/1.1 403
```

---

## 🔧 自訂預設使用者

```yaml
# application.yml
spring:
  security:
    user:
      name: admin
      password: admin123
      roles: ADMIN
```

重啟後，隨機密碼消失，改用自訂的帳密。

---

## 🧠 背後原理：SecurityFilterChain

```
請求 → [Filter1] → [Filter2] → ... → [FilterN] → Controller
                                     ↑
                            Spring Security 在這裡插入了一組 Filter
```

---

## 🧠 Security Filter Chain 結構

```
請求
  ↓
SecurityContextPersistenceFilter   ← 從 Session 讀取 SecurityContext
  ↓
UsernamePasswordAuthenticationFilter ← 處理 Form Login
  ↓
BasicAuthenticationFilter          ← 處理 Basic Auth
  ↓
ExceptionTranslationFilter         ← 攔截認證/授權例外
  ↓
FilterSecurityInterceptor          ← 最後一道：決定是否放行
  ↓
Controller
```

---

## 🧠 自動配置做了什麼？

Spring Boot Auto-Configuration 自動建立了一個 `SecurityFilterChain` Bean：

```java
// Spring Boot 自動配置等價於：
@Bean
public SecurityFilterChain defaultSecurityFilterChain(
        HttpSecurity http) throws Exception {
    http
        .authorizeHttpRequests(auth -> auth
            .anyRequest().authenticated()  // 所有請求都要認證
        )
        .formLogin(Customizer.withDefaults())   // 啟用 Form Login
        .httpBasic(Customizer.withDefaults());  // 啟用 Basic Auth
    return http.build();
}
```

---

## 📊 認證流程圖

```mermaid
sequenceDiagram
    participant U as 使用者
    participant F as SecurityFilterChain
    participant P as AuthenticationProvider
    participant C as Controller

    U->>F: GET /api/products
    F->>F: 檢查是否已認證？(否)
    F-->>U: 302 → /login
    U->>F: POST /login (user/password)
    F->>P: 驗證帳密
    P-->>F: Authentication ✓
    F->>F: 存入 SecurityContext
    F-->>U: 302 → /api/products
    U->>F: GET /api/products (帶 Cookie)
    F->>F: 檢查是否已認證？(是)
    F->>C: 放行
    C-->>U: 200 + JSON
```

---

## 🛠️ 動手做：建立第一個 SecurityConfig

```java
package com.example.shop.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http) throws Exception {
        http
            .authorizeHttpRequests(auth -> auth
                .anyRequest().authenticated()
            )
            .formLogin(form -> form
                .permitAll()
            )
            .httpBasic(basic -> {});
        return http.build();
    }
}
```

⚠️ 建立這個 Config 後，`application.yml` 中的 `spring.security.user` 仍有效。

---

## ✅ 驗證清單

- [ ] 加入 `spring-boot-starter-security` 後，API 無法直接存取
- [ ] Console 顯示隨機密碼
- [ ] 用 `user` + 隨機密碼可透過 Form Login 登入
- [ ] 用 Basic Auth 可存取 API
- [ ] POST/PUT/DELETE 需要 CSRF token
- [ ] 自訂 `application.yml` 使用者後，隨機密碼消失

---

## 🏋️ 練習題

1. 用 curl 測試 Form Login（提示：`-c cookie.txt -b cookie.txt`）
2. 在 `SecurityConfig` 中改用 `anyRequest().permitAll()`，觀察結果
3. 研究 Logout 行為：訪問 `/logout` 會發生什麼事？
4. 打開瀏覽器 DevTools Network 面板，觀察認證過程中的 HTTP 請求

```bash
# 練習1 提示
# 第一步：用 Form Login 取得 Cookie
curl -X POST http://localhost:8080/login \
  -H "Content-Type: application/x-www-form-urlencoded" \
  -d "username=admin&password=admin123" \
  -c cookie.txt -v

# 第二步：帶 Cookie 存取 API
curl http://localhost:8080/api/products -b cookie.txt
```

---

## 📦 本章完整程式碼

專案 GitHub：`spring-security-course/chapter-02`

本章重點回顧：
- ✅ 一個依賴就啟動完整安全防護
- ✅ 預設 Form Login + Basic Auth
- ✅ CSRF 預設啟用
- ✅ 可透過 yml 自訂預設使用者
- ✅ SecurityFilterChain 是整個安全機制的核心

下一章：自訂多個 In-Memory 使用者 + PasswordEncoder！
