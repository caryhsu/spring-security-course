---
theme: slide
---

# Chapter 09：RBAC 角色權限設計

## 多角色、權限顆粒度、階層角色

---

## 🎯 學習目標

- 設計多角色系統（USER / MANAGER / ADMIN）
- 區分 Role 與 Authority 的顆粒度
- 使用 `RoleHierarchy` 實作角色繼承
- 從資料庫動態載入權限
- 設計權限矩陣

---

## 🧠 RBAC 模型

```
RBAC = Role-Based Access Control

使用者 ──擁有──→ 角色 ──擁有──→ 權限

alice ──→ USER    ──→ READ_PRODUCTS
                   ──→ CREATE_ORDER

bob   ──→ MANAGER ──→ READ_PRODUCTS
                   ──→ CREATE_ORDER
                   ──→ UPDATE_PRODUCTS

carol ──→ ADMIN   ──→ 所有權限
```

---

## 📊 權限矩陣設計

| 操作 | USER | MANAGER | ADMIN |
|------|------|---------|-------|
| 瀏覽商品 | ✅ | ✅ | ✅ |
| 建立訂單 | ✅ | ✅ | ✅ |
| 查看自己訂單 | ✅ | ✅ | ✅ |
| 新增商品 | ❌ | ✅ | ✅ |
| 修改商品 | ❌ | ✅ | ✅ |
| 刪除商品 | ❌ | ❌ | ✅ |
| 管理使用者 | ❌ | ❌ | ✅ |

---

## 🏗️ 改造 UserEntity：多權限

```java
@Entity
@Table(name = "users")
public class UserEntity implements UserDetails {

    // ... id, username, password, email

    // 改為用 @ElementCollection 儲存多個角色
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "user_roles",
        joinColumns = @JoinColumn(name = "user_id"))
    @Column(name = "role")
    private Set<String> roles = new HashSet<>();

    @Override
    public Collection<? extends GrantedAuthority>
            getAuthorities() {
        return roles.stream()
            .map(role -> new SimpleGrantedAuthority(
                "ROLE_" + role))
            .collect(Collectors.toSet());
    }
}
```

---

## 🏗️ 更細顆粒度：用 Permission 取代 Role

```java
@Entity
@Table(name = "users")
public class UserEntity implements UserDetails {

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "user_permissions",
        joinColumns = @JoinColumn(name = "user_id"))
    @Column(name = "permission")
    private Set<String> permissions = new HashSet<>();

    @Override
    public Collection<? extends GrantedAuthority>
            getAuthorities() {
        return permissions.stream()
            .map(SimpleGrantedAuthority::new)
            .collect(Collectors.toSet());
    }
}
```

```java
// 使用權限而非角色
@PreAuthorize("hasAuthority('PRODUCT_CREATE')")
public Product createProduct(Product p) { ... }

@PreAuthorize("hasAuthority('PRODUCT_DELETE')")
public void deleteProduct(Long id) { ... }
```

---

## 🧠 RoleHierarchy — 角色繼承

```java
@Bean
public RoleHierarchy roleHierarchy() {
    return RoleHierarchyImpl.fromHierarchy(
        "ROLE_ADMIN > ROLE_MANAGER\n" +
        "ROLE_MANAGER > ROLE_USER"
    );
}

@Bean
public SecurityFilterChain securityFilterChain(
        HttpSecurity http, RoleHierarchy rh) throws Exception {
    http
        .authorizeHttpRequests(auth -> auth
            .requestMatchers("/admin/**")
                .hasRole("ADMIN")
            .requestMatchers("/manage/**")
                .hasRole("MANAGER")
            .requestMatchers("/user/**")
                .hasRole("USER")
            .anyRequest().authenticated()
        );
    return http.build();
}
```

---

## 🧠 RoleHierarchy 效果

```
ROLE_ADMIN 繼承自 ROLE_MANAGER
ROLE_MANAGER 繼承自 ROLE_USER

→ ADMIN 自動擁有 USER 和 MANAGER 的所有權限
→ MANAGER 自動擁有 USER 的所有權限

hasRole('ADMIN') → ADMIN ✅, MANAGER ❌, USER ❌
hasRole('USER')  → ADMIN ✅, MANAGER ✅, USER ✅
```

---

## 🧠 RoleHierarchy + Method Security

```java
@Bean
public AuthorizationManagerBeforeMethodInterceptor
        methodSecurityInterceptor(RoleHierarchy rh) {
    return AuthorizationManagerBeforeMethodInterceptor
        .preAuthorize(
            new AuthenticatedAuthorizationManager<>());
}
```

Spring Security 6+ 會自動整合 `RoleHierarchy` 到 Method Security。

---

## 🛠️ 動態權限：從資料庫讀取 URL 規則

```java
@Component
@RequiredArgsConstructor
public class DynamicAuthorizationManager
        implements AuthorizationManager<RequestAuthorizationContext> {

    private final RolePermissionRepository repo;

    @Override
    public AuthorizationDecision check(
            Supplier<Authentication> auth,
            RequestAuthorizationContext context) {

        String url = context.getRequest()
            .getRequestURI();
        String method = context.getRequest().getMethod();

        Set<String> requiredRoles = repo
            .findRolesByUrlAndMethod(url, method);

        if (requiredRoles.isEmpty()) {
            return new AuthorizationDecision(true);
        }

        boolean granted = auth.get()
            .getAuthorities().stream()
            .anyMatch(a -> requiredRoles.contains(
                a.getAuthority()));

        return new AuthorizationDecision(granted);
    }
}
```

---

## 🧪 驗證

```bash
# 註冊一個 MANAGER 使用者，給他 MANAGER 角色
# 用 MANAGER 登入後嘗試刪除商品

curl -X DELETE http://localhost:8080/api/products/1 \
  -H "Authorization: Bearer $MANAGER_TOKEN"
# → 403 Forbidden（MANAGER 沒有刪除權限）

# ADMIN 刪除
curl -X DELETE http://localhost:8080/api/products/1 \
  -H "Authorization: Bearer $ADMIN_TOKEN"
# → 204 No Content
```

---

## 🏋️ 練習題

1. 加入 `EDITOR` 角色，只能修改商品但不能新增/刪除
2. 把權限從硬編碼改為從資料庫 `role_permissions` 表載入
3. 實作 RoleHierarchy，讓 ADMIN 繼承所有角色
4. 設計一個權限查詢 API：`GET /api/auth/me/permissions`

---

## 📦 本章完整程式碼

專案 GitHub：`spring-security-course/chapter-09`

本章重點回顧：
- ✅ RBAC：User → Role → Permission 三層模型
- ✅ `RoleHierarchy` 支援角色繼承（ADMIN > MANAGER > USER）
- ✅ 可選用細顆粒度 Permission 取代粗顆粒度 Role
- ✅ `@ElementCollection` 儲存多個角色/權限

下一章：CSRF、CORS 與前後端分離安全設定！
