---
theme: slide
---

# Chapter 03：In-Memory 認證與 PasswordEncoder

## 自訂多個使用者、密碼加密

---

## 🎯 學習目標

- 理解 `UserDetailsService` 介面
- 使用 `InMemoryUserDetailsManager` 建立多個使用者
- 理解 `PasswordEncoder` 的角色
- 使用 `BCryptPasswordEncoder` 加密密碼
- 自訂 `AuthenticationManager`

---

## 🧠 核心概念：認證鏈

```
使用者提交帳密
       ↓
AuthenticationFilter 攔截請求
       ↓
封裝成 UsernamePasswordAuthenticationToken
       ↓
AuthenticationManager 接手
       ↓  遍歷所有
AuthenticationProvider
       ↓
ProviderManager 找到可以處理的 Provider
       ↓
DaoAuthenticationProvider
       ↓  調用
UserDetailsService.loadUserByUsername()
       ↓  回傳
UserDetails（含密碼、權限）
       ↓
PasswordEncoder 比對密碼
       ↓
認證成功 → SecurityContext 中存入 Authentication
```

---

## 🧠 關鍵介面

```java
// UserDetailsService：根據 username 載入使用者
public interface UserDetailsService {
    UserDetails loadUserByUsername(String username)
        throws UsernameNotFoundException;
}

// PasswordEncoder：密碼加密與比對
public interface PasswordEncoder {
    String encode(CharSequence rawPassword);      // 加密
    boolean matches(CharSequence rawPassword,      // 比對
                    String encodedPassword);
}
```

---

## 🛠️ 實作：InMemoryUserDetailsManager

```java
package com.example.shop.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public UserDetailsService userDetailsService() {
        UserDetails alice = User.builder()
            .username("alice")
            .password(passwordEncoder().encode("alice123"))
            .roles("USER")
            .build();

        UserDetails bob = User.builder()
            .username("bob")
            .password(passwordEncoder().encode("bob123"))
            .roles("ADMIN")
            .build();

        return new InMemoryUserDetailsManager(alice, bob);
    }

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http) throws Exception {
        http
            .authorizeHttpRequests(auth -> auth
                .anyRequest().authenticated()
            )
            .formLogin(form -> form.permitAll())
            .httpBasic(basic -> {});
        return http.build();
    }
}
```

---

## 🔍 PasswordEncoder 運作原理

```java
// BCryptPasswordEncoder 的工作方式
BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

// 加密：相同密碼每次產生不同結果（因為隨機 salt）
String hash1 = encoder.encode("alice123");
// → $2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy
String hash2 = encoder.encode("alice123");
// → $2a$10$8KzQ.XYZ... (完全不一樣！)

// 比對：內部解出 salt，重新計算比對
encoder.matches("alice123", hash1); // → true
encoder.matches("wrong", hash1);    // → false
```

---

## 🧠 自訂 AuthenticationManager（進階）

```java
@Bean
public AuthenticationManager authenticationManager(
        HttpSecurity http) throws Exception {
    return http.getSharedObject(
        AuthenticationManagerBuilder.class)
        .userDetailsService(userDetailsService())
        .passwordEncoder(passwordEncoder())
        .and()
        .build();
}
```

通常不需要自訂 — Spring Security 會自動配置。

---

## 🧪 驗證：用不同帳號登入

```bash
# alice 登入
curl -u alice:alice123 http://localhost:8080/api/products
# → 200 OK

# bob 登入
curl -u bob:bob123 http://localhost:8080/api/products
# → 200 OK

# 錯誤密碼
curl -u alice:wrongpass http://localhost:8080/api/products
# → 401 Unauthorized

# 不存在使用者
curl -u eve:eve123 http://localhost:8080/api/products
# → 401 Unauthorized
```

---

## 🧪 測試：取得當前登入使用者

```java
// ProductApiController 新增端點
@GetMapping("/me")
public String whoAmI(Authentication auth) {
    return "Logged in as: " + auth.getName()
        + ", roles: " + auth.getAuthorities();
}
```

```bash
curl -u alice:alice123 http://localhost:8080/api/products/me
# → "Logged in as: alice, roles: [ROLE_USER]"
```

---

## 📊 PasswordEncoder 家族

| Encoder | 說明 | 安全性 |
|---------|------|--------|
| `BCryptPasswordEncoder` | 最常用，BCrypt 演算法 | ⭐⭐⭐⭐ |
| `SCryptPasswordEncoder` | 記憶體密集型 | ⭐⭐⭐⭐ |
| `Argon2PasswordEncoder` | 最新標準 | ⭐⭐⭐⭐⭐ |
| `Pbkdf2PasswordEncoder` | FIPS 認證 | ⭐⭐⭐ |
| `NoOpPasswordEncoder` | 明文（⚠️ 僅測試用） | ⭐ |
| `DelegatingPasswordEncoder` | 支援多種格式共存 | ⭐⭐⭐⭐ |

---

## 🏋️ 練習題

1. 新增第三個使用者 `charlie`，角色 `MANAGER`
2. 改用 `SCryptPasswordEncoder` 試試看
3. 實作一個 `/api/products/me` 端點回傳當前使用者資訊
4. 在 Controller 中用 `@AuthenticationPrincipal` 取得 UserDetails

```java
// 練習 4 提示
@GetMapping("/me2")
public String whoAmI2(
        @AuthenticationPrincipal UserDetails user) {
    return "Username: " + user.getUsername()
        + ", Authorities: " + user.getAuthorities();
}
```

---

## 📦 本章完整程式碼

專案 GitHub：`spring-security-course/chapter-03`

本章重點回顧：
- ✅ `UserDetailsService` 是載入使用者的核心介面
- ✅ `InMemoryUserDetailsManager` 適合開發/測試
- ✅ `PasswordEncoder` 負責加密與比對，絕不存明文
- ✅ `User.builder()` 快速建立 UserDetails
- ✅ `Authentication` 物件可在 Controller 中注入

下一章：SecurityFilterChain + URL 授權規則！
