package com.ds.mdp.saga;

import java.time.LocalDateTime;

/**
 * Represents the result of a Saga execution.
 */
public class SagaResult {

    private final String sagaName;
    private final boolean successful;
    private final String failedStep;
    private final String failureReason;
    private final LocalDateTime completedAt;

    private SagaResult(String sagaName, boolean successful, String failedStep, String failureReason) {
        this.sagaName = sagaName;
        this.successful = successful;
        this.failedStep = failedStep;
        this.failureReason = failureReason;
        this.completedAt = LocalDateTime.now();
    }

    public static SagaResult success(String sagaName) {
        return new SagaResult(sagaName, true, null, null);
    }

    public static SagaResult failure(String sagaName, String failedStep, String reason) {
        return new SagaResult(sagaName, false, failedStep, reason);
    }

    public String getSagaName() { return sagaName; }
    public boolean isSuccessful() { return successful; }
    public String getFailedStep() { return failedStep; }
    public String getFailureReason() { return failureReason; }
    public LocalDateTime getCompletedAt() { return completedAt; }

    @Override
    public String toString() {
        if (successful) {
            return "SagaResult{saga='" + sagaName + "', status=SUCCESS, completedAt=" + completedAt + "}";
        }
        return "SagaResult{saga='" + sagaName + "', status=FAILED, failedStep='" + failedStep +
                "', reason='" + failureReason + "', completedAt=" + completedAt + "}";
    }
}
