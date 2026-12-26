package com.example.demo.controller;

import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;

import java.util.NoSuchElementException;

@ControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(NoSuchElementException.class)
    public String notFound(Model model) {
        model.addAttribute("status", 404);
        model.addAttribute("error", "内容不存在");
        model.addAttribute("message", "订单、服务商或服务项目可能已被删除，请返回列表重新进入。");
        return "error";
    }
}
