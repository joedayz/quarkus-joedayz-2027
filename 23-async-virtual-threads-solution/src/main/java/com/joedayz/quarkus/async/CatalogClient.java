package com.joedayz.quarkus.async;

import java.time.Duration;
import java.util.concurrent.Semaphore;
import java.util.concurrent.atomic.AtomicInteger;

import jakarta.enterprise.context.ApplicationScoped;

/**
 * Simula dos servicios remotos lentos. Cada llamada bloquea el hilo durante 500 ms.
 */
@ApplicationScoped
public class CatalogClient {

    private static final Duration LATENCY = Duration.ofMillis(500);

    private final Semaphore priceProviderLimit = new Semaphore(20);
    private final AtomicInteger activePriceCalls = new AtomicInteger();
    private final AtomicInteger peakPriceCalls = new AtomicInteger();

    public double price(long id) {
        priceProviderLimit.acquireUninterruptibly();
        try {
            return callPriceProvider(id);
        } finally {
            priceProviderLimit.release();
        }
    }

    public double rating(long id) {
        block();
        return 3.0 + id % 3;
    }

    public int peakPriceCalls() {
        return peakPriceCalls.get();
    }

    private double callPriceProvider(long id) {
        int active = activePriceCalls.incrementAndGet();
        peakPriceCalls.accumulateAndGet(active, Math::max);
        try {
            block();
            return 100.0 + id;
        } finally {
            activePriceCalls.decrementAndGet();
        }
    }

    private static void block() {
        try {
            Thread.sleep(LATENCY);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Llamada interrumpida", e);
        }
    }
}
