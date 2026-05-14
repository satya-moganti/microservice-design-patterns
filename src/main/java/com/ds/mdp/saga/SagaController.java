package com.ds.mdp.saga;

import com.ds.mdp.common.model.Order;
import com.ds.mdp.saga.steps.InitiateShippingStep;
import com.ds.mdp.saga.steps.ProcessPaymentStep;
import com.ds.mdp.saga.steps.ReserveInventoryStep;
import com.ds.mdp.saga.steps.ValidateOrderStep;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * REST controller demonstrating the Saga pattern.
 */
@RestController
@RequestMapping("/api/saga")
public class SagaController {

    private final ValidateOrderStep validateOrderStep;
    private final ProcessPaymentStep processPaymentStep;
    private final ReserveInventoryStep reserveInventoryStep;
    private final InitiateShippingStep initiateShippingStep;

    public SagaController(ValidateOrderStep validateOrderStep,
                          ProcessPaymentStep processPaymentStep,
                          ReserveInventoryStep reserveInventoryStep,
                          InitiateShippingStep initiateShippingStep) {
        this.validateOrderStep = validateOrderStep;
        this.processPaymentStep = processPaymentStep;
        this.reserveInventoryStep = reserveInventoryStep;
        this.initiateShippingStep = initiateShippingStep;
    }

    /**
     * Executes the complete Order Saga.
     */
    @PostMapping("/orders")
    public ResponseEntity<Map<String, Object>> executeOrderSaga(@RequestBody Order order) {
        SagaContext context = new SagaContext(order);

        SagaOrchestrator<SagaContext> saga = new SagaOrchestrator<>("OrderSaga");
        saga.addStep(validateOrderStep)
            .addStep(processPaymentStep)
            .addStep(reserveInventoryStep)
            .addStep(initiateShippingStep);

        SagaResult result = saga.execute(context);

        return ResponseEntity.ok(Map.of(
                "sagaResult", Map.of(
                        "sagaName", result.getSagaName(),
                        "successful", result.isSuccessful(),
                        "failedStep", result.getFailedStep() != null ? result.getFailedStep() : "none",
                        "failureReason", result.getFailureReason() != null ? result.getFailureReason() : "none",
                        "completedAt", result.getCompletedAt().toString()
                ),
                "order", Map.of(
                        "orderId", context.getOrder().getOrderId(),
                        "status", context.getOrder().getStatus().name(),
                        "paymentId", context.getPaymentId() != null ? context.getPaymentId() : "N/A",
                        "inventoryReservationId", context.getInventoryReservationId() != null ? context.getInventoryReservationId() : "N/A",
                        "shippingId", context.getShippingId() != null ? context.getShippingId() : "N/A"
                )
        ));
    }

    /**
     * Toggle inventory availability to demonstrate saga compensation.
     */
    @PostMapping("/toggle-inventory/{available}")
    public ResponseEntity<Map<String, String>> toggleInventory(@PathVariable boolean available) {
        reserveInventoryStep.setInventoryAvailable(available);
        return ResponseEntity.ok(Map.of(
                "inventoryAvailable", String.valueOf(available),
                "message", available ? "Inventory is now available" : "Inventory is now unavailable (next saga will fail at step 3)"
        ));
    }
}
