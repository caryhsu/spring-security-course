package com.example.shop;

import com.example.shop.entity.Product;
import com.example.shop.service.ProductService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.test.context.support.WithMockUser;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
class ProductServiceSecurityTest {

    @Autowired
    private ProductService productService;

    @Test
    @WithMockUser(roles = "USER")
    void userCannotCreateProduct() {
        assertThatThrownBy(() ->
                productService.createProduct(
                        Product.builder().name("test").price(100).build()))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void adminCanCreateProduct() {
        Product product = productService.createProduct(
                Product.builder().name("test").price(100).build());
        assertThat(product.getId()).isNotNull();
        assertThat(product.getName()).isEqualTo("test");
    }
}