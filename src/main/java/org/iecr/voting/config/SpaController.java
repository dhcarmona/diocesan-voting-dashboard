package org.iecr.voting.config;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;

@Controller
public class SpaController {

    @RequestMapping(value = {
        "/admin", "/admin/**",
        "/vote", "/vote/**",
        "/projector", "/projector/**"
    })
    public String spa() {
        return "forward:/index.html";
    }
}
