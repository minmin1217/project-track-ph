package com.projecttrackph.documentation_compliance.controller;

import com.projecttrackph.documentation_compliance.service.UserService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

@Controller
@RequestMapping("/profile")
public class ProfileController {
    private final UserService users;
    public ProfileController(UserService users) { this.users = users; }

    @GetMapping
    public String profile(Authentication auth, Model model) {
        model.addAttribute("profile", users.currentUser(auth));
        return "profile";
    }

    @PostMapping
    @PreAuthorize("isAuthenticated()")
    public String update(Authentication auth, @RequestParam(name="fullName") String fullName, @RequestParam(name="department", required=false) String department, Model model) {
        var u = users.currentUser(auth);
        try { users.updateProfile(u, fullName, department); return "redirect:/profile?saved=true"; }
        catch (IllegalArgumentException ex) { model.addAttribute("profile", u); model.addAttribute("error", ex.getMessage()); return "profile"; }
    }

    @PostMapping("/password")
    @PreAuthorize("isAuthenticated()")
    public String password(Authentication auth, @RequestParam(name="currentPassword") String currentPassword, @RequestParam(name="newPassword") String newPassword, Model model) {
        var u = users.currentUser(auth);
        try { users.changePassword(u, currentPassword, newPassword); return "redirect:/profile?passwordChanged=true"; }
        catch (IllegalArgumentException ex) { model.addAttribute("profile", u); model.addAttribute("error", ex.getMessage()); return "profile"; }
    }
}
