package com.example.shop.dto;

import jakarta.validation.constraints.*;
import lombok.Data;

@Data
public class RegisterRequest {
    @NotBlank(message = "帳號不可為空")
    @Size(min = 3, max = 50, message = "帳號長度需在 3-50 之間")
    private String username;

    @NotBlank(message = "密碼不可為空")
    @Size(min = 6, message = "密碼至少 6 個字元")
    private String password;

    @NotBlank(message = "Email 不可為空")
    @Email(message = "Email 格式不正確")
    private String email;
}