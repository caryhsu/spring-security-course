---
theme: slide
---

# Chapter 08：Method Security

## @PreAuthorize、@PostAuthorize、@Secured

---

## 🎯 學習目標

- 啟用 Method Security（`@EnableMethodSecurity`）
- 使用 `@PreAuthorize` 在方法執行前檢查權限
- 使用 `@PostAuthorize` 在方法執行後過濾結果
- 使用 `@PreFilter` / `@PostFilter` 過濾集合
- 使用 `@Secured` 角色檢查
- 在 SpEL 中存取方法參數與回傳值

---

## 🔧 啟用 Method Security

```java
@Configuration
@EnableMethodSecurity(
    prePostEnabled = true,   // 啟用 @PreAuthorize / @PostAuthorize
    securedEnabled = true    // 啟用 @Secured
)
public class MethodSecurityConfig {
    // 不需要額外設定
}
```

或直接加在 `SecurityConfig` 上：

```java
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig { ... }
```

---

## 🛠️ @PreAuthorize — 執行前檢查

```java
@Service
@RequiredArgsConstructor
public class ProductService {

    private final ProductRepository productRepository;

    @PreAuthorize("hasRole('ADMIN')")
    public Product createProduct(Product product) {
        return productRepository.save(product);
    }

    @PreAuthorize("hasAnyRole('ADMIN','MANAGER')")
    public Product updateProduct(Long id, Product data) {
        Product existing = getProduct(id);
        existing.setName(data.getName());
        existing.setPrice(data.getPrice());
        existing.setStock(data.getStock());
        return productRepository.save(existing);
    }

    @PreAuthorize("hasRole('ADMIN')")
    public void deleteProduct(Long id) {
        productRepository.deleteById(id);
    }
}
```

---

## 🧠 SpEL 存取方法參數

```java
// 只能刪除自己建立的商品
@PreAuthorize("hasRole('ADMIN') or " +
    "@productRepository.findById(#id)" +
    ".orElse(null)?.createdBy == authentication.name")
public void deleteProduct(Long id) {
    productRepository.deleteById(id);
}

// 限制價格不能超過 100000
@PreAuthorize("#product.price <= 100000")
public Product createProduct(Product product) { ... }
```

---

## 🛠️ @PostAuthorize — 執行後檢查

```java
// 確保回傳的商品是公開的
@PostAuthorize("returnObject.public == true")
public Product getProduct(Long id) {
    return productRepository.findById(id)
        .orElseThrow();
}

// 只能看自己的訂單
@PostAuthorize("returnObject.username == authentication.name")
public Order getOrder(Long orderId) { ... }
```

---

## 🛠️ @PreFilter — 過濾輸入集合

```java
// 過濾傳入的商品列表，只保留價格 <= 50000 的
@PreFilter("filterObject.price <= 50000")
public List<Product> batchCreate(List<Product> products) {
    return productRepository.saveAll(products);
}
```

---

## 🛠️ @PostFilter — 過濾輸出集合

```java
// 回傳前過濾，只保留庫存 > 0 的
@PostFilter("filterObject.stock > 0")
public List<Product> getAvailableProducts() {
    return productRepository.findAll();
}

// 只回傳自己建立的商品
@PostFilter("filterObject.createdBy == authentication.name")
public List<Product> getMyProducts() {
    return productRepository.findAll();
}
```

---

## 🛠️ @Secured — 角色檢查

```java
// 只能指定角色（不能用 SpEL）
@Secured("ROLE_ADMIN")
public void deleteProduct(Long id) { ... }

// 多角色
@Secured({"ROLE_ADMIN", "ROLE_MANAGER"})
public void updateProduct(Long id, Product data) { ... }
```

⚠️ `@Secured` 只支援角色檢查，不能寫 SpEL 表達式。

---

## 📊 註解比較

| 註解 | 時機 | SpEL | 過濾集合 |
|------|------|------|----------|
| `@PreAuthorize` | 方法執行前 | ✅ | ❌ |
| `@PostAuthorize` | 方法執行後 | ✅ | ❌ |
| `@PreFilter` | 方法執行前 | ✅ | ✅ 輸入 |
| `@PostFilter` | 方法執行後 | ✅ | ✅ 輸出 |
| `@Secured` | 方法執行前 | ❌ | ❌ |

---

## 🛠️ Controller 層也可以加

```java
@RestController
@RequestMapping("/api/products")
@RequiredArgsConstructor
public class ProductApiController {

    private final ProductService productService;

    @GetMapping
    public List<Product> getAll() {
        return productService.getAllProducts();
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public Product create(@RequestBody Product product) {
        return productService.createProduct(product);
    }
}
```

---

## 🛠️ 自訂 PermissionEvaluator

```java
@Component
public class CustomPermissionEvaluator
        implements PermissionEvaluator {

    @Override
    public boolean hasPermission(
            Authentication auth,
            Object targetDomainObject,
            Object permission) {
        // 自訂權限邏輯
        if (targetDomainObject instanceof Product product) {
            if ("own".equals(permission)) {
                return product.getCreatedBy()
                    .equals(auth.getName());
            }
        }
        return false;
    }

    @Override
    public boolean hasPermission(
            Authentication auth,
            Serializable targetId,
            String targetType,
            Object permission) {
        return false;
    }
}
```

使用方式：

```java
@PreAuthorize("hasPermission(#id, 'Product', 'own')")
public Product getProduct(Long id) { ... }
```

---

## 🧪 驗證

```bash
# alice (ROLE_USER) 嘗試新增商品
curl -X POST http://localhost:8080/api/products \
  -H "Authorization: Bearer $ALICE_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"name":"test","price":100}'
# → 403 Forbidden（被 @PreAuthorize 擋下）

# admin (ROLE_ADMIN) 新增商品
curl -X POST http://localhost:8080/api/products \
  -H "Authorization: Bearer $ADMIN_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"name":"test","price":100}'
# → 200 OK
```

---

## 🏋️ 練習題

1. 用 `@PostFilter` 過濾商品列表，只顯示庫存 > 0 的商品
2. 寫一個 `@PreAuthorize`，只允許使用者修改自己建立的商品
3. 實作自訂 `PermissionEvaluator` 做更複雜的權限判斷
4. 在 Service 層和 Controller 層都加上安全註解，觀察哪層先被攔截

---

## 📦 本章完整程式碼

專案 GitHub：`spring-security-course/chapter-08`

本章重點回顧：
- ✅ `@EnableMethodSecurity` 啟用方法層級安全
- ✅ `@PreAuthorize` 可存取方法參數（`#param`）和回傳值（`returnObject`）
- ✅ `@PostFilter` / `@PreFilter` 過濾集合
- ✅ `@Secured` 只支援角色，不支援 SpEL
- ✅ Method Security 與 URL Security 是互補的兩層防護

下一章：RBAC 角色權限設計 — 多角色、階層角色！
