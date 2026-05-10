package com.pragathi.billing.event;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.stereotype.Component;

import java.util.concurrent.CompletableFuture;

@Slf4j
@Component
@RequiredArgsConstructor
public class BillingEventProducer {

    private final KafkaTemplate<String, Object> kafkaTemplate;

    @Value("${app.kafka.topics.billing-events:billing.events}")
    private String billingEventsTopic;

    public void publish(BillingEvent event) {
        String key = event.customerId().toString();

        CompletableFuture<SendResult<String, Object>> future =
                kafkaTemplate.send(billingEventsTopic, key, event);

        future.whenComplete((result, ex) -> {
            if (ex != null) {
                log.error("Failed to publish billing event={}, customerId={}",
                        event.getClass().getSimpleName(), event.customerId(), ex);
            } else {
                log.info("Published billing event={}, invoiceId={}, partition={}, offset={}",
                        event.getClass().getSimpleName(),
                        event.invoiceId(),
                        result.getRecordMetadata().partition(),
                        result.getRecordMetadata().offset());
            }
        });
    }
}
