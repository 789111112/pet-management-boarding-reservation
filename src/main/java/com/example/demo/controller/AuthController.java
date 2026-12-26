package com.example.demo.controller;

import com.example.demo.model.AppUser;
import com.example.demo.model.CertStatus;
import com.example.demo.model.Provider;
import com.example.demo.model.Role;
import com.example.demo.model.Sku;
import com.example.demo.repo.ProviderRepository;
import com.example.demo.repo.SkuRepository;
import com.example.demo.repo.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.math.BigDecimal;

@Controller
public class AuthController {

    private final UserRepository users;
    private final ProviderRepository providers;
    private final SkuRepository skus;
    private final PasswordEncoder encoder;

    public AuthController(UserRepository users, ProviderRepository providers,
                         SkuRepository skus, PasswordEncoder encoder) {
        this.users = users;
        this.providers = providers;
        this.skus = skus;
        this.encoder = encoder;
    }

    @GetMapping("/login")
    public String login() {
        return "login";
    }

    @GetMapping("/register")
    public String registerPage(@RequestParam(defaultValue = "owner") String role, Model model) {
        model.addAttribute("role", role);
        return "register";
    }

    @PostMapping("/register")
    public String register(@RequestParam String username,
                           @RequestParam String password,
                           @RequestParam String nickname,
                           @RequestParam(required = false) String phone,
                           @RequestParam(defaultValue = "owner") String role) {
        if (users.findByUsername(username).isPresent()) {
            return "redirect:/register?role=" + role + "&exists";
        }
        boolean isShop = "shop".equals(role);
        AppUser u = users.save(new AppUser(username, encoder.encode(password), nickname,
                isShop ? Role.SHOP : Role.OWNER, phone));

        if (isShop) {
            Provider p = new Provider();
            p.setShopUserId(u.getId());
            p.setName(nickname);
            p.setFosterType("家庭寄养");
            p.setCertStatus(CertStatus.MISSING);
            p.setRating(5.0);
            p.setReviewCount(0);
            p.setDailyLimit(2);
            p.setResponseMin(30);
            p.setDistanceKm(2.0);
            p.setCoverText("待完善店铺资料");
            providers.save(p);

            Sku s = new Sku();
            s.setProviderId(p.getId());
            s.setName("标准寄养位");
            s.setPrice(new BigDecimal("60"));
            s.setPetType("猫");
            s.setDailyCapacity(2);
            s.setEnabled(true);
            s.setFeature("默认服务，可自行调整");
            skus.save(s);
        }
        return "redirect:/login?registered";
    }
}
