package com.chubb.claims.claims_service.event;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

@Component
public class SpringClaimEventPublisher implements ClaimEventPublisher {

    private final ApplicationEventPublisher delegate;

    public SpringClaimEventPublisher(ApplicationEventPublisher delegate) { this.delegate = delegate; }

    @Override
    public void publish(ClaimEvent event) { delegate.publishEvent(event); }
}