package kz.study.appointment.handler;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class PageController {
    @GetMapping({"/appointments", "/admin"})
    public String appointments() {
        // Both routes load the app shell. JavaScript keeps the JWT only in memory.
        return "forward:/index.html";
    }
}
