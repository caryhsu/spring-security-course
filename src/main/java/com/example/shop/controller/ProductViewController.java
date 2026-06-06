package com.example.shop.controller;

import com.example.shop.service.ProductService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
@RequestMapping("/products")
@RequiredArgsConstructor
public class ProductViewController {
    private final ProductService productService;

    @GetMapping
    public String list(Model model,
                       @RequestParam(required = false) String keyword) {
        if (keyword != null && !keyword.isBlank()) {
            model.addAttribute("products",
                    productService.getAllProducts().stream()
                            .filter(p -> p.getName().contains(keyword))
                            .toList());
        } else {
            model.addAttribute("products", productService.getAllProducts());
        }
        return "product-list";
    }
}