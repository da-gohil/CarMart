package com.carmart.stats;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "Stats (admin)")
public class StatsController {
    private final StatsService service;

    public StatsController(StatsService service) { this.service = service; }

    @GetMapping("/api/admin/stats")
    @Operation(summary = "Listing counts by status, top makes, body types, sales and commission per agent, average days to sell")
    public StatsService.Stats stats() {
        return service.stats();
    }
}
