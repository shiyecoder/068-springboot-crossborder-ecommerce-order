package com.grad.cross.controller;

import com.grad.cross.common.R;
import com.grad.cross.dto.Reqs;
import com.grad.cross.service.AuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/** 登录与个人中心（需求 7.2 / 交付约束 14：改资料、改密码、上传头像） */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/auth/login")
    public R<Map<String, Object>> login(@Valid @RequestBody Reqs.Login req) {
        return R.ok(authService.login(req));
    }

    @GetMapping("/me")
    public R<Map<String, Object>> me() {
        return R.ok(authService.me());
    }

    @PutMapping("/me/profile")
    public R<Void> profile(@RequestBody Reqs.Profile req) {
        authService.updateProfile(req);
        return R.ok();
    }

    @PutMapping("/me/password")
    public R<Void> password(@Valid @RequestBody Reqs.Password req) {
        authService.changePassword(req);
        return R.ok();
    }
}
