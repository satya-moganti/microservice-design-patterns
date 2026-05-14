package com.ds.mdp.saga;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;

/**
 * PATTERN: Saga (Orchestration-based)
 *
 * The Saga pattern manages distributed transactions across multiple microservices
 * without using traditional two-phase commit (2PC). Instead, it breaks the
 * transaction into a sequence of local transactions, each with a compensating
 * action (rollback).
 *
 * Two approaches:
 * 1. Orchestration (implemented here): A central orchestrator coordinates the saga steps
 * 2. Choreography: Each service publishes events that trigger the next step
 *
 * How it works:
 * - Execute steps sequentially
 * - If any step fails, compensate all previously completed steps in reverse order
 * - Each step must be idempotent and have a compensating transaction
 *
 * Usage: Use for operations spanning multiple services (e.g., Order → Payment → Inventory → Shipping)
 *
 * @param <T> the type of context shared across saga steps
 */
public class SagaOrchestrator<T> {

    private static final Logger log = LoggerFactory.getLogger(SagaOrchestrator.class);

    private final String sagaName;
    private final List<SagaStep<T>> steps = new ArrayList<>();
    private final List<SagaStep<T>> completedSteps = new ArrayList<>();

    public SagaOrchestrator(String sagaName) {
        this.sagaName = sagaName;
    }

    /**
     * Adds a step to the saga.
     */
    public SagaOrchestrator<T> addStep(SagaStep<T> step) {
        steps.add(step);
        return this;
    }

    /**
     * Executes the saga. If any step fails, compensates all completed steps.
     *
     * @param context the shared context for all steps
     * @return the result of the saga execution
     */
    public SagaResult execute(T context) {
        log.info("Saga [{}]: Starting execution with {} steps", sagaName, steps.size());

        for (SagaStep<T> step : steps) {
            log.info("Saga [{}]: Executing step - {}", sagaName, step.getName());

            try {
                boolean success = step.execute(context);
                if (!success) {
                    log.error("Saga [{}]: Step '{}' failed. Initiating compensation.",
                            sagaName, step.getName());
                    compensate(context);
                    return SagaResult.failure(sagaName, step.getName(),
                            "Step execution returned false");
                }
                completedSteps.add(step);
                log.info("Saga [{}]: Step '{}' completed successfully", sagaName, step.getName());

            } catch (Exception e) {
                log.error("Saga [{}]: Step '{}' threw exception: {}. Initiating compensation.",
                        sagaName, step.getName(), e.getMessage());
                compensate(context);
                return SagaResult.failure(sagaName, step.getName(), e.getMessage());
            }
        }

        log.info("Saga [{}]: All steps completed successfully", sagaName);
        return SagaResult.success(sagaName);
    }

    /**
     * Compensates all completed steps in reverse order.
     */
    private void compensate(T context) {
        log.warn("Saga [{}]: Compensating {} completed steps", sagaName, completedSteps.size());

        for (int i = completedSteps.size() - 1; i >= 0; i--) {
            SagaStep<T> step = completedSteps.get(i);
            try {
                log.info("Saga [{}]: Compensating step - {}", sagaName, step.getName());
                step.compensate(context);
            } catch (Exception e) {
                log.error("Saga [{}]: Compensation failed for step '{}': {}",
                        sagaName, step.getName(), e.getMessage());
                // In production, this would trigger an alert for manual intervention
            }
        }
    }
}
