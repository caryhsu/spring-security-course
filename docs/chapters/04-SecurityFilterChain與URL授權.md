---
theme: slide
---

# Chapter 04：SecurityFilterChain 與 URL 授權規則

## 精細控制誰能存取什麼

---

## 🎯 學習目標

- 深入理解 `HttpSecurity` 的 DSL 設定
- 使用 `requestMatchers` 設定 URL 規則
- 區分 `permitAll`、`authenticated`、`hasRole`、`hasAuthority`
- 理解規則順序的重要性
- 設定靜態資源放行

---

## 🧠 規則匹配順序

```
請求進入
  ↓
按宣告順序逐一比對 requestMatchers
  ↓
第一個匹配的規則生效
  ↓
若無匹配 → 預設為 authenticated（需登入）
```

⚠️ **順序很重要！** 從具體到一般。

---

## 🛠️ 實作：分層授權規則

```java
@Bean
public SecurityFilterChain securityFilterChain(
        HttpSecurity http) throws Exception {
    http
        .authorizeHttpRequests(auth -> auth
            // 1. 靜態資源：所有人都能看
            .requestMatchers("/css/**", "/js/**", "/images/**")
                .permitAll()

            // 2. 公開頁面：商品列表誰都能看
            .requestMatchers("/", "/products")
                .permitAll()
            .requestMatchers(HttpMethod.GET, "/api/products")
                .permitAll()
            .requestMatchers(HttpMethod.GET, "/api/products/**")
                .permitAll()

            // 3. 管理功能：只有 ADMIN
            .requestMatchers("/admin/**")
                .hasRole("ADMIN")
            .requestMatchers(HttpMethod.POST, "/api/products")
                .hasRole("ADMIN")
            .requestMatchers(HttpMethod.PUT, "/api/products/**")
                .hasRole("ADMIN")
            .requestMatchers(HttpMethod.DELETE, "/api/products/**")
                .hasRole("ADMIN")

            // 4. H2 Console
            .requestMatchers("/h2-console/**")
                .permitAll()

            // 5. 其他所有請求需要登入
            .anyRequest().authenticated()
        )
        .formLogin(form -> form.permitAll())
        .httpBasic(basic -> {});

    return http.build();
}
```

---

## 🔧 修復 H2 Console 與 CSRF

```java
@Bean
public SecurityFilterChain securityFilterChain(
        HttpSecurity http) throws Exception {
    http
        // H2 Console 使用 frame，需要允許
        .headers(headers -> headers
            .frameOptions(frame -> frame.sameOrigin())
        )
        // H2 Console POST 不需要 CSRF
        .csrf(csrf -> csrf
            .ignoringRequestMatchers("/h2-console/**")
        )
        .authorizeHttpRequests(auth -> auth
            // ... 規則
        )
        .formLogin(form -> form.permitAll())
        .httpBasic(basic -> {});
    return http.build();
}
```

---

## 📊 授權方法速查表

| 方法 | 說明 |
|------|------|
| `permitAll()` | 所有人可存取（含未登入） |
| `denyAll()` | 所有人拒絕 |
| `authenticated()` | 只要登入即可 |
| `fullyAuthenticated()` | 必須完整登入（非 Remember-Me） |
| `hasRole("ADMIN")` | 需要 `ROLE_ADMIN` |
| `hasAnyRole("ADMIN","USER")` | 任一角色 |
| `hasAuthority("ROLE_ADMIN")` | 需要指定 authority |
| `hasAnyAuthority(...)` | 任一 authority |
| `anonymous()` | 只允許未登入者 |
| `rememberMe()` | Remember-Me 或完整登入 |

---

## 🧠 hasRole vs hasAuthority

```java
// hasRole 自動加前綴 "ROLE_"
.hasRole("ADMIN")       // → 檢查是否有 ROLE_ADMIN

// hasAuthority 不自動加前綴
.hasAuthority("ROLE_ADMIN")  // → 明確指定完整名稱

// 兩者等價：
.hasRole("ADMIN")           ≡ .hasAuthority("ROLE_ADMIN")
.hasRole("USER")            ≡ .hasAuthority("ROLE_USER")
```

---

## 🛠️ 使用 SpEL 表達式

```java
.authorizeHttpRequests(auth -> auth
    // 只允許 alice 存取
    .requestMatchers("/api/private/**")
        .access((authz, context) ->
            new AuthorizationDecision(
                "alice".equals(authz.get().getName())
            )
        )
)
```

---

## 🛠️ 使用 Lambda DSL（推薦寫法）

```java
// ❌ 舊式寫法（Spring Security 5.x）
http.authorizeHttpRequests()
    .antMatchers("/public").permitAll()
    .anyRequest().authenticated();

// ✅ 新式 Lambda DSL（Spring Security 6.x）
http.authorizeHttpRequests(auth -> auth
    .requestMatchers("/public").permitAll()
    .anyRequest().authenticated()
);
```

---

## 🧪 驗證

```bash
# 未登入 → 可存取
curl http://localhost:8080/api/products
# → 200 OK

# 未登入 → 無法新增
curl -X POST http://localhost:8080/api/products \
  -H "Content-Type: application/json" \
  -d '{"name":"test","price":100,"stock":1}'
# → 302 導向 /login

# alice (ROLE_USER) → 無法新增
curl -X POST http://localhost:8080/api/products \
  -H "Content-Type: application/json" \
  -u alice:alice123 \
  -d '{"name":"test","price":100,"stock":1}'
# → 403 Forbidden

# bob (ROLE_ADMIN) → 可以新增
curl -X POST http://localhost:8080/api/products \
  -H "Content-Type: application/json" \
  -u bob:bob123 \
  -d '{"name":"test","price":100,"stock":1}'
# → 200 OK
```

---

## 🏋️ 練習題

1. 新增一個 `/api/products/search` 端點，任何人都可查詢
2. 新增 `/admin/dashboard` 頁面，只有 ADMIN 可存取
3. 新增一個 `MANAGER` 角色，允許 PUT 但不允許 DELETE
4. 把商品列表頁的 POST/PUT/DELETE 按鈕，根據登入角色顯示/隱藏

```html
<!-- 練習 4 提示：Thymeleaf + Spring Security -->
<button sec:authorize="hasRole('ADMIN')">新增商品</button>
```

---

## 📦 本章完整程式碼

專案 GitHub：`spring-security-course/chapter-04`

本章重點回顧：
- ✅ `requestMatchers` 決定誰能存取什麼 URL
- ✅ 規則順序從具體到一般，`anyRequest()` 放最後
- ✅ `hasRole` vs `hasAuthority` 的差別
- ✅ H2 Console 需要額外設定 frame 和 CSRF
- ✅ Lambda DSL 是 Spring Security 6+ 推薦寫法

下一章：自訂 Thymeleaf 登入頁面！