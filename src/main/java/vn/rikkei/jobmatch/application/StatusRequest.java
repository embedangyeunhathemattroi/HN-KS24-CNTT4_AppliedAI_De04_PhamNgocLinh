package vn.rikkei.jobmatch.application;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record StatusRequest(@NotNull @Pattern(regexp = "SUBMITTED|REVIEWING|REJECTED|HIRED") String status) {}
