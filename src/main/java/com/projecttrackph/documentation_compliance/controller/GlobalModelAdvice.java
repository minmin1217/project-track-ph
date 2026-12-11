package com.projecttrackph.documentation_compliance.controller;

import com.projecttrackph.documentation_compliance.entity.AppUser;
import com.projecttrackph.documentation_compliance.service.UserService;
import com.projecttrackph.documentation_compliance.service.NotificationService;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

@ControllerAdvice
public class GlobalModelAdvice {
    private final UserService users;
    private final NotificationService notifications;
    public GlobalModelAdvice(UserService users, NotificationService notifications) { this.users = users; this.notifications = notifications; }

    @ModelAttribute("currentUser")
    public AppUser currentUser() {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || auth instanceof AnonymousAuthenticationToken) return null;
        try { return users.currentUser(auth); } catch (Exception ignored) { return null; }
    }
    @ModelAttribute("unreadCount")
    public long unreadCount() {
        AppUser u = currentUser();
        return u == null ? 0 : notifications.unread(u);
    }
}
