package com.infraresolve.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class SpaForwardController {

    @GetMapping({
        "/",
        "/login",
        "/register",
        "/profile",
        "/student/dashboard",
        "/student/report-issue",
        "/student/my-complaints",
        "/student/discover",
        "/student/voted-issues",
        "/student/complaints/{id:[0-9]+}",
        "/department/dashboard",
        "/department/complaints",
        "/department/complaints/{id:[0-9]+}",
        "/admin/dashboard",
        "/admin/complaints",
        "/admin/complaints/{id:[0-9]+}",
        "/admin/escalated-complaints",
        "/admin/users"
    })
    public String forwardSpaRoutes() {
        return "forward:/index.html";
    }
}
