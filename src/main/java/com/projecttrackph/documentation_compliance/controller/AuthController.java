package com.projecttrackph.documentation_compliance.controller;

import com.projecttrackph.documentation_compliance.repository.AgencyRepository;
import com.projecttrackph.documentation_compliance.service.RegistrationService;
import jakarta.validation.constraints.*;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

@Controller
public class AuthController {
    private final AgencyRepository agencies;
    private final RegistrationService registration;
    public AuthController(AgencyRepository agencies, RegistrationService registration) { this.agencies = agencies; this.registration = registration; }

    @GetMapping("/") public String home() { return "redirect:/dashboard"; }
    @GetMapping("/login") public String login() { return "login"; }

    @GetMapping("/register")
    public String registerForm(Model model) { model.addAttribute("agencies", agencies.findAll()); return "register"; }

    @PostMapping("/register")
    public String register(@RequestParam(name="fullName") @NotBlank String fullName,
                           @RequestParam(name="email") @Email String email,
                           @RequestParam(name="password") String password,
                           @RequestParam(name="department", required=false) String department,
                           @RequestParam(name="agencyId", required=false) Long agencyId,
                           Model model) {
        try {
            registration.register(fullName, email, password, department, agencyId);
            return "redirect:/login?registered=true";
        } catch (IllegalArgumentException ex) {
            model.addAttribute("agencies", agencies.findAll());
            model.addAttribute("error", ex.getMessage());
            model.addAttribute("fullName", fullName); model.addAttribute("email", email); model.addAttribute("department", department);
            return "register";
        }
    }
}
