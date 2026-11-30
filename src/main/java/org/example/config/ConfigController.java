package org.example.config;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;
@RestController
@RequestMapping("/api")
public class ConfigController {
    private final ConfigApi.Config config;
    public ConfigController( @Value("${app.supabase-url}") String url,
                           @Value("${app.supabase-publishable-key}") String key) {
        this.config = new ConfigApi.Config(url, key);
    }
    @GetMapping("/config")
    public ConfigApi.Config config() { return config; }
}
