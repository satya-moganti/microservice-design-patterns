package com.ds.mdp.saga;

/**
 * Represents a single step in a Saga.
 * Each step has an execute action and a compensate (rollback) action.
 *
 * @param <T> the type of context passed between saga steps
 */
public interface SagaStep<T> {

    /**
     * The name of this saga step.
     */
    String getName();

    /**
     * Executes the forward action of this step.
     *
     * @param context the saga context
     * @return true if successful, false otherwise
     */
    boolean execute(T context);

    /**
     * Compensates (rolls back) this step if a subsequent step fails.
     *
     * @param context the saga context
     */
    void compensate(T context);
}
