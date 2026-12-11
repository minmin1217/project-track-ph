package com.projecttrackph.documentation_compliance.controller;

import com.projecttrackph.documentation_compliance.entity.AppUser;
import com.projecttrackph.documentation_compliance.service.NotificationService;
import com.projecttrackph.documentation_compliance.service.UserService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

@Controller
@RequestMapping("/notifications")
public class NotificationController {
    private final NotificationService notifications;
    private final UserService users;
    public NotificationController(NotificationService notifications, UserService users) { this.notifications = notifications; this.users = users; }

    @GetMapping
    public String list(Authentication auth, Model model) {
        AppUser user = users.currentUser(auth);
        var list = notifications.forUser(user);
        model.addAttribute("notifications", list);
        model.addAttribute("currentUser", user);
        long unreadCount = list.stream().filter(n -> !n.isRead()).count();
        long overdueCount = list.stream().filter(n -> "OVERDUE".equalsIgnoreCase(n.getSeverity())).count();
        long upcomingCount = list.stream().filter(n -> "UPCOMING".equalsIgnoreCase(n.getSeverity()) || "WARNING".equalsIgnoreCase(n.getSeverity())).count();
        long readCount = list.stream().filter(n -> n.isRead()).count();
        model.addAttribute("unreadCount", unreadCount);
        model.addAttribute("overdueCount", overdueCount);
        model.addAttribute("upcomingCount", upcomingCount);
        model.addAttribute("readCount", readCount);
        return "notifications/list";
    }

    @PostMapping("/{id}/read")
    @PreAuthorize("isAuthenticated()")
    public String read(@PathVariable("id") Long id, Authentication auth) {
        notifications.markRead(id, users.currentUser(auth)); return "redirect:/notifications";
    }

    @PostMapping("/mark-all-read")
    @PreAuthorize("isAuthenticated()")
    public String markAllRead(Authentication auth) {
        notifications.markAllRead(users.currentUser(auth));
        return "redirect:/notifications";
    }
}
