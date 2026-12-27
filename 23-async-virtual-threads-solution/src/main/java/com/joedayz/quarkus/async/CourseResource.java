package com.joedayz.quarkus.async;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;

import io.quarkus.virtual.threads.VirtualThreads;
import io.smallrye.common.annotation.RunOnVirtualThread;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;

@Path("/courses")
@Produces(MediaType.APPLICATION_JSON)
public class CourseResource {

    @Inject
    CatalogClient catalog;

    @Inject
    @VirtualThreads
    ExecutorService virtualThreads;

    @GET
    @Path("/{id}")
    @RunOnVirtualThread
    public CourseSummary get(long id) {
        var price = CompletableFuture.supplyAsync(() -> catalog.price(id), virtualThreads);
        var rating = CompletableFuture.supplyAsync(() -> catalog.rating(id), virtualThreads);
        return new CourseSummary(id, price.join(), rating.join(), Thread.currentThread().isVirtual());
    }

    @GET
    @Path("/peak")
    @Produces(MediaType.TEXT_PLAIN)
    public int peak() {
        return catalog.peakPriceCalls();
    }
}
