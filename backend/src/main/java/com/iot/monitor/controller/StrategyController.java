package com.iot.monitor.controller;

import com.iot.monitor.dto.CreateStrategyRequestDTO;
import com.iot.monitor.service.StrategyEngine;
import com.iot.monitor.service.StrategyService;
import com.iot.monitor.strategy.TriggerStrategy;
import com.iot.monitor.strategy.StrategyTriggerLog;
import javax.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/strategies")
public class StrategyController {

    private final StrategyService strategyService;
    private final StrategyEngine strategyEngine;

    public StrategyController(StrategyService strategyService, StrategyEngine strategyEngine) {
        this.strategyService = strategyService;
        this.strategyEngine = strategyEngine;
    }

    @GetMapping
    public ResponseEntity<List<TriggerStrategy>> getAllStrategies() {
        return ResponseEntity.ok(strategyService.getAllStrategies());
    }

    @GetMapping("/{id}")
    public ResponseEntity<TriggerStrategy> getStrategy(@PathVariable String id) {
        TriggerStrategy strategy = strategyService.getStrategy(id);
        if (strategy == null) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(strategy);
    }

    @PostMapping
    public ResponseEntity<TriggerStrategy> createStrategy(
            @Valid @RequestBody CreateStrategyRequestDTO request) {
        TriggerStrategy strategy = strategyService.createStrategy(request);
        return ResponseEntity.ok(strategy);
    }

    @PutMapping("/{id}")
    public ResponseEntity<TriggerStrategy> updateStrategy(
            @PathVariable String id,
            @Valid @RequestBody CreateStrategyRequestDTO request) {
        TriggerStrategy strategy = strategyService.updateStrategy(id, request);
        if (strategy == null) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(strategy);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteStrategy(@PathVariable String id) {
        boolean deleted = strategyService.deleteStrategy(id);
        if (!deleted) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok().build();
    }

    @PostMapping("/{id}/toggle")
    public ResponseEntity<TriggerStrategy> toggleStrategy(
            @PathVariable String id,
            @RequestParam boolean enabled) {
        TriggerStrategy strategy = strategyService.toggleStrategy(id, enabled);
        if (strategy == null) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(strategy);
    }

    @GetMapping("/{id}/runtime")
    public ResponseEntity<Map<String, Object>> getStrategyRuntime(@PathVariable String id) {
        TriggerStrategy strategy = strategyService.getStrategy(id);
        if (strategy == null) {
            return ResponseEntity.notFound().build();
        }
        Map<String, Object> runtime = strategyEngine.getStrategyRuntimeStatus(id);
        runtime.put("strategy", strategy);
        return ResponseEntity.ok(runtime);
    }

    @GetMapping("/logs")
    public ResponseEntity<List<StrategyTriggerLog>> getTriggerLogs(
            @RequestParam(required = false) String strategyId,
            @RequestParam(defaultValue = "50") int limit) {
        return ResponseEntity.ok(strategyService.getTriggerLogs(strategyId, limit));
    }
}
