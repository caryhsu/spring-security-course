package com.example.shop;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
class FormLoginTest {

    @Autowired
    private WebApplicationContext wac;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .webAppContextSetup(wac)
                .apply(springSecurity())
                .build();
    }

    @Test
    void loginSuccessRedirectsToProducts() throws Exception {
        mockMvc.perform(formLogin("/login")
                        .user("admin")
                        .password("admin123"))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl("/products"));
    }

    @Test
    void loginFailureRedirectsToLoginWithError() throws Exception {
        mockMvc.perform(formLogin("/login")
                        .user("admin")
                        .password("wrong"))
                .andExpect(redirectedUrl("/login?error"));
    }
}