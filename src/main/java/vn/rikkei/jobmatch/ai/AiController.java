package vn.rikkei.jobmatch.ai;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import java.util.Map;

@RestController
public class AiController {
    private final AiService service;
    public AiController(AiService service) { this.service = service; }
    @PostMapping("/api/ai/match")
    public Map<String, Object> match(@Valid @RequestBody MatchRequest request) {
        return service.match(request.cv(), request.limit() == null ? 3 : request.limit());
    }
}
