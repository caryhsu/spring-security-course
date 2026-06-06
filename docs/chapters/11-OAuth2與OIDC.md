---
theme: slide
---

# Chapter 11：OAuth2 / OIDC 第三方登入

## Google、GitHub 社交登入整合

---

## 🎯 學習目標

- 理解 OAuth2 授權流程（Authorization Code Grant）
- 理解 OpenID Connect (OIDC) 與 OAuth2 的關係
- 整合 Google 登入
- 整合 GitHub 登入
- 將第三方登入與本地使用者資料庫整合

---

## 🧠 OAuth2 核心角色

```
┌─────────┐          ┌──────────┐
│ 使用者   │          │ 我的應用  │
│ (Alice)  │          │ (shop)   │
└────┬─────┘          └────┬─────┘
     │                     │
     │  1.「用 Google 登入」│
     ├────────────────────→│
     │                     │ 2. 導向 Google
     │ 3. 輸入帳密          │
     ├──→ Google           │
     │ 4. 授權確認          │
     │←── Google           │
     │                     │ 5. 回傳授權碼
     │←────────────────────┤
     │                     │ 6. 用授權碼換 Token
     │                     ├──→ Google
     │                     │ 7. 取得使用者資訊
     │                     │←── Google
     │ 8. 登入成功          │
     │←────────────────────┤
```

---

## 🧠 OAuth2 四種授權模式

| 模式 | 用途 |
|------|------|
| Authorization Code | 伺服器端應用（最安全）✅ |
| Implicit | 純前端應用（已淘汰，改用 PKCE） |
| Resource Owner Password | 信任的自家應用 |
| Client Credentials | 服務對服務 |

---

## 📦 加入依賴

```xml
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-oauth2-client</artifactId>
</dependency>
```

---

## 🔧 application.yml：Google

```yaml
spring:
  security:
    oauth2:
      client:
        registration:
          google:
            client-id: ${GOOGLE_CLIENT_ID}
            client-secret: ${GOOGLE_CLIENT_SECRET}
            scope:
              - profile
              - email
```

---

## 🔧 Google Cloud Console 設定

```
1. 前往 https://console.cloud.google.com
2. APIs & Services → Credentials
3. Create Credentials → OAuth client ID
4. Authorized redirect URIs:
   http://localhost:8080/login/oauth2/code/google
5. 取得 Client ID 和 Client Secret
```

---

## 🔧 application.yml：GitHub

```yaml
spring:
  security:
    oauth2:
      client:
        registration:
          github:
            client-id: ${GITHUB_CLIENT_ID}
            client-secret: ${GITHUB_CLIENT_SECRET}
            scope:
              - read:user
              - user:email
```

---

## 🔧 GitHub OAuth App 設定

```
1. GitHub → Settings → Developer settings
2. OAuth Apps → New OAuth App
3. Authorization callback URL:
   http://localhost:8080/login/oauth2/code/github
4. 取得 Client ID 和 Client Secret
```

---

## 🔧 SecurityConfig

```java
@Bean
public SecurityFilterChain securityFilterChain(
        HttpSecurity http) throws Exception {
    http
        .authorizeHttpRequests(auth -> auth
            .requestMatchers("/", "/login", "/error").permitAll()
            .anyRequest().authenticated()
        )
        .oauth2Login(oauth2 -> oauth2
            .loginPage("/login")
            .defaultSuccessUrl("/products", true)
        )
        .logout(logout -> logout
            .logoutSuccessUrl("/")
        );
    return http.build();
}
```

---

## 🎨 login.html（加入第三方登入按鈕）

```html
<div class="login-box">
    <h2>🔐 登入</h2>

    <!-- 表單登入 ... -->

    <hr style="margin: 20px 0;">

    <p style="text-align:center;color:#888;margin-bottom:15px">
        或使用第三方登入
    </p>

    <a href="/oauth2/authorization/google"
       style="display:block;text-align:center;padding:12px;
              background:#fff;border:1px solid #ddd;
              border-radius:5px;text-decoration:none;
              color:#333;margin-bottom:10px;">
        🅶 使用 Google 登入
    </a>

    <a href="/oauth2/authorization/github"
       style="display:block;text-align:center;padding:12px;
              background:#24292e;color:white;border-radius:5px;
              text-decoration:none;">
        🐙 使用 GitHub 登入
    </a>
</div>
```

---

## 🛠️ 整合本地資料庫：OAuth2UserService

```java
@Service
@RequiredArgsConstructor
public class CustomOAuth2UserService
        extends DefaultOAuth2UserService {

    private final UserRepository userRepository;

    @Override
    public OAuth2User loadUser(
            OAuth2UserRequest userRequest) {
        OAuth2User oauth2User =
            super.loadUser(userRequest);

        String registrationId = userRequest
            .getClientRegistration()
            .getRegistrationId();
        String email = oauth2User
            .getAttribute("email");
        String name = oauth2User
            .getAttribute("name");

        // 首次登入 → 自動建立本地帳號
        UserEntity user = userRepository
            .findByEmail(email)
            .orElseGet(() -> {
                UserEntity newUser = UserEntity.builder()
                    .username(registrationId + "_" + name)
                    .email(email)
                    .password("")  // OAuth2 不需要密碼
                    .role("USER")
                    .enabled(true)
                    .build();
                return userRepository.save(newUser);
            });

        return new DefaultOAuth2User(
            List.of(new SimpleGrantedAuthority(
                "ROLE_" + user.getRole())),
            oauth2User.getAttributes(),
            "email"
        );
    }
}
```

---

## 🔧 SecurityConfig 加入 CustomOAuth2UserService

```java
@Bean
public SecurityFilterChain securityFilterChain(
        HttpSecurity http,
        CustomOAuth2UserService oAuth2UserService)
        throws Exception {
    http
        .oauth2Login(oauth2 -> oauth2
            .loginPage("/login")
            .userInfoEndpoint(userInfo ->
                userInfo.userService(oAuth2UserService)
            )
            .defaultSuccessUrl("/products", true)
        );
    return http.build();
}
```

---

## 🧠 OIDC vs OAuth2

```
OAuth2  → 授權框架（Authorization）
          「讓應用能代表使用者存取資源」

OIDC    → 建立在 OAuth2 上的身份驗證層（Authentication）
          「確認使用者是誰」

OIDC 多了 id_token（JWT 格式），包含使用者身份資訊
Google 同時支援 OAuth2 + OIDC
GitHub 只支援 OAuth2
```

---

## 🛠️ 取得 OIDC id_token 中的資訊

```java
@GetMapping("/user/oidc")
public Map<String, Object> getOidcInfo(
        @AuthenticationPrincipal OAuth2User user) {
    return user.getAttributes();
    // 包含: sub, name, email, picture, email_verified ...
}
```

---

## 🧪 驗證

1. 綁定 `localhost:8080` 的 Google/GitHub App
2. 點擊第三方登入按鈕
3. 授權後導回應用
4. 檢查資料庫 → 自動建立使用者記錄
5. 再次登入 → 使用同一帳號

---

## 🏋️ 練習題

1. 整合 LINE 或 Facebook 登入
2. 讓使用者在設定頁面「綁定」多個第三方帳號
3. 實作 OAuth2 登入後產出 JWT（供 SPA 使用）
4. 處理 OAuth2 登入失敗時的錯誤頁面

```java
// 練習 3 提示
@Bean
public SecurityFilterChain ... {
    http.oauth2Login(oauth2 -> oauth2
        .successHandler((request, response, auth) -> {
            String token = jwtTokenProvider.generateToken(...);
            response.sendRedirect(
                "http://localhost:3000/callback?token=" + token);
        })
    );
}
```

---

## 📦 本章完整程式碼

專案 GitHub：`spring-security-course/chapter-11`

本章重點回顧：
- ✅ OAuth2 Authorization Code 是四步驟授權流程
- ✅ OIDC 在 OAuth2 上增加身份驗證層
- ✅ `spring-boot-starter-oauth2-client` 一行依賴搞定
- ✅ `/oauth2/authorization/{provider}` 自動產生登入 URL
- ✅ 自訂 OAuth2UserService 可整合本地資料庫

下一章：綜合實戰 + 安全測試！
