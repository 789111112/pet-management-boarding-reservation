package com.example.demo.service;

import com.example.demo.model.AppUser;
import com.example.demo.model.Provider;
import com.example.demo.repo.ProviderRepository;
import com.example.demo.repo.UserRepository;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

@Service
public class ContextService {

    private final UserRepository users;
    private final ProviderRepository providers;

    public ContextService(UserRepository users, ProviderRepository providers) {
        this.users = users;
        this.providers = providers;
    }

    public AppUser user(Authentication auth) {
        if (auth == null) {
            throw new IllegalStateException("未登录");
        }
        return users.findByUsername(auth.getName()).orElseThrow();
    }

    public Provider provider(Authentication auth) {
        AppUser u = user(auth);
        return providers.findByShopUserId(u.getId()).orElse(null);
    }
}
