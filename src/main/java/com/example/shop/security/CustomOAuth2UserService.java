package com.example.shop.security;

import com.example.shop.entity.UserEntity;
import com.example.shop.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.client.userinfo.DefaultOAuth2UserService;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserRequest;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class CustomOAuth2UserService extends DefaultOAuth2UserService {
    private final UserRepository userRepository;

    @Override
    public OAuth2User loadUser(OAuth2UserRequest userRequest) {
        OAuth2User oauth2User = super.loadUser(userRequest);
        String registrationId = userRequest.getClientRegistration().getRegistrationId();
        String name = oauth2User.getAttribute("name");
        String rawEmail = oauth2User.getAttribute("email");

        final String email = (rawEmail != null)
                ? rawEmail
                : registrationId + "_" + name + "@unknown.com";
        final String username = registrationId + "_" + name;

        UserEntity user = userRepository.findByEmail(email)
                .orElseGet(() -> {
                    UserEntity newUser = UserEntity.builder()
                            .username(username)
                            .email(email)
                            .password("")
                            .provider(registrationId)
                            .roles(Set.of("USER"))
                            .enabled(true)
                            .build();
                    return userRepository.save(newUser);
                });

        return new DefaultOAuth2User(
                List.of(new SimpleGrantedAuthority(
                        "ROLE_" + String.join(",", user.getRoles()))),
                oauth2User.getAttributes(),
                "email");
    }
}