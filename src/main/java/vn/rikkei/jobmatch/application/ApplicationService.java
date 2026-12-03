package vn.rikkei.jobmatch.application;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.rikkei.jobmatch.common.BusinessException;
import vn.rikkei.jobmatch.common.ResourceNotFoundException;
import vn.rikkei.jobmatch.job.Job;
import vn.rikkei.jobmatch.job.JobRepository;

@Service
@Transactional
public class ApplicationService {

    private final ApplicationRepository applicationRepository;
    private final JobRepository jobRepository;

    public ApplicationService(ApplicationRepository applicationRepository, JobRepository jobRepository) {
        this.applicationRepository = applicationRepository;
        this.jobRepository = jobRepository;
    }

    public ApplicationResponse apply(Long jobId, ApplyRequest req) {
        Job job = jobRepository.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tin tuyển dụng id=" + jobId));
        if (!"OPEN".equals(job.getStatus())) {
            throw new BusinessException(HttpStatus.CONFLICT, "JOB_CLOSED", "Tin tuyển dụng đã đóng");
        }
        String email = req.candidateEmail().trim().toLowerCase();
        if (applicationRepository.existsByJobIdAndCandidateEmailIgnoreCase(jobId, email)) {
            throw new BusinessException(HttpStatus.CONFLICT, "ALREADY_APPLIED", "Ứng viên đã nộp hồ sơ cho tin này");
        }
        JobApplication a = new JobApplication();
        a.setJob(job);
        a.setCandidateEmail(email);
        a.setStatus("SUBMITTED");
        a.setAppliedAt(LocalDateTime.now().withNano(0));
        return ApplicationResponse.from(applicationRepository.save(a));
    }

    public ApplicationResponse updateStatus(Long id, String status) {
        JobApplication a = applicationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy hồ sơ id=" + id));
        String old = a.getStatus();
        boolean allowed = ("SUBMITTED".equals(old) && Set.of("REVIEWING", "REJECTED").contains(status))
                || ("REVIEWING".equals(old) && Set.of("REJECTED", "HIRED").contains(status));
        if (!allowed) throw new BusinessException(HttpStatus.CONFLICT, "INVALID_TRANSITION", "Chuyển trạng thái không hợp lệ");
        a.setStatus(status);
        if ("HIRED".equals(status)) a.getJob().setStatus("CLOSED");
        return ApplicationResponse.from(a);
    }

    @Transactional(readOnly = true)
    public List<ApplicationResponse> listByJob(Long jobId, String status) {
        if (!jobRepository.existsById(jobId))
            throw new ResourceNotFoundException("Không tìm thấy tin tuyển dụng id=" + jobId);
        return applicationRepository.findByJobIdOrderByAppliedAtAscIdAsc(jobId).stream()
                .filter(a -> status == null || status.equals(a.getStatus()))
                .map(ApplicationResponse::from).toList();
    }
}
