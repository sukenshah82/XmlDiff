package com.example;

import org.springframework.web.bind.annotation.*;
import java.util.*;

@RestController
@RequestMapping("/financial-indexes")
public class FinancialIndexService {
    private final Map<String, String> indexes = new HashMap<>();

    @PostMapping
    public void addIndex(@RequestBody Map<String, String> index) {
        indexes.put(index.get("key"), index.get("value"));
    }

    @GetMapping
    public Map<String, String> getAllIndexes() {
        return indexes;
    }

    @DeleteMapping("/{key}")
    public void deleteIndex(@PathVariable String key) {
        indexes.remove(key);
    }
}
