package vn.rikkei.jobmatch.application;

import jakarta.validation.Valid;
import java.net.URI;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestParam;
import vn.rikkei.jobmatch.common.BadRequestException;
import java.util.List;
import java.util.Set;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ApplicationController {

    private final ApplicationService applicationService;

    public ApplicationController(ApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    @PostMapping("/api/jobs/{jobId}/applications")
    public ResponseEntity<ApplicationResponse> apply(@PathVariable Long jobId, @Valid @RequestBody ApplyRequest req) {
        ApplicationResponse res = applicationService.apply(jobId, req);
        return ResponseEntity.created(URI.create("/api/applications/" + res.id())).body(res);
    }

    @PatchMapping("/api/applications/{id}/status")
    public ApplicationResponse updateStatus(@PathVariable Long id, @Valid @RequestBody StatusRequest req) {
        return applicationService.updateStatus(id, req.status());
    }

    @GetMapping("/api/jobs/{jobId}/applications")
    public List<ApplicationResponse> list(@PathVariable Long jobId, @RequestParam(required = false) String status) {
        if (status != null && !Set.of("SUBMITTED", "REVIEWING", "REJECTED", "HIRED").contains(status))
            throw new BadRequestException("status không hợp lệ");
        return applicationService.listByJob(jobId, status);
    }
}
