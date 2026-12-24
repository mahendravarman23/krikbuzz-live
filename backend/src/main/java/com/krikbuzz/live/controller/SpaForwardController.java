package com.krikbuzz.live.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Forwards known React SPA client-side routes to index.html without intercepting
 * /api, /ws, or static asset requests.
 */
@Controller
public class SpaForwardController {

    @GetMapping({"/login", "/signup"})
    public String forwardSpaRoutes() {
        return "forward:/index.html";
    }
}
