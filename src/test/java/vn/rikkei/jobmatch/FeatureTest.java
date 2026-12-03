package vn.rikkei.jobmatch;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class FeatureTest {
    @Autowired MockMvc mvc;

    @Test void skillAndOpenOnly() throws Exception {
        mvc.perform(get("/api/jobs").param("skill", "java"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].status").value("OPEN"));
    }

    @Test void invalidStatusIsValidationError() throws Exception {
        mvc.perform(patch("/api/applications/1/status")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"UNKNOWN\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"));
    }

    @Test void missingJobApplications() throws Exception {
        mvc.perform(get("/api/jobs/999999/applications"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("NOT_FOUND"));
    }

    @Test void closedJobRejectsApplication() throws Exception {
        mvc.perform(post("/api/jobs/4/applications").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"candidateEmail\":\"new@example.com\"}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.error").value("JOB_CLOSED"));
    }

    @Test void reviewingCanBecomeHiredAndClosesJob() throws Exception {
        mvc.perform(patch("/api/applications/2/status").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"HIRED\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("HIRED"));
        mvc.perform(get("/api/jobs/2")).andExpect(jsonPath("$.status").value("CLOSED"));
    }

    @Test void statsAlwaysHaveFourLevels() throws Exception {
        mvc.perform(get("/api/jobs/stats"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.byLevel.length()").value(4))
                .andExpect(jsonPath("$.byLevel[0].level").value("INTERN"))
                .andExpect(jsonPath("$.byLevel[0].openJobs").value(1))
                .andExpect(jsonPath("$.byLevel[0].applications").value(1))
                .andExpect(jsonPath("$.byLevel[1].level").value("FRESHER"))
                .andExpect(jsonPath("$.byLevel[1].openJobs").value(2))
                .andExpect(jsonPath("$.byLevel[1].applications").value(2))
                .andExpect(jsonPath("$.byLevel[3].openJobs").value(0));
    }

    @Test void applicationsAreSortedAndFiltered() throws Exception {
        mvc.perform(get("/api/jobs/2/applications"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("REVIEWING"))
                .andExpect(jsonPath("$[1].status").value("SUBMITTED"));
        mvc.perform(get("/api/jobs/2/applications").param("status", "SUBMITTED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].status").value("SUBMITTED"));
    }

    @Test void invalidTransitionIsConflict() throws Exception {
        mvc.perform(patch("/api/applications/1/status").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"HIRED\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("INVALID_TRANSITION"));
    }
}
