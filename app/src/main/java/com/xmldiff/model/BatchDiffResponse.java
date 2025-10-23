/*
 * Copyright 2017-2025 original authors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.xmldiff.model;

import io.micronaut.serde.annotation.Serdeable;
import java.util.List;

/**
 * Response for batch XML diff generation.
 */
@Serdeable
public class BatchDiffResponse {
    private String status;
    private List<TradeXmlResult> results;
    private int totalTrades;
    private int successfulTrades;
    private int failedTrades;
    private int totalDiffs;

    // Constructors
    public BatchDiffResponse() {}

    public BatchDiffResponse(String status, List<TradeXmlResult> results) {
        this.status = status;
        this.results = results;
        this.totalTrades = results.size();
        
        this.successfulTrades = (int) results.stream()
                .filter(r -> "success".equals(r.getStatus()))
                .count();
        this.failedTrades = totalTrades - successfulTrades;
        
        this.totalDiffs = results.stream()
                .filter(r -> "success".equals(r.getStatus()))
                .mapToInt(TradeXmlResult::getDiffCount)
                .sum();
    }

    // Getters and Setters
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public List<TradeXmlResult> getResults() { return results; }
    public void setResults(List<TradeXmlResult> results) { this.results = results; }

    public int getTotalTrades() { return totalTrades; }
    public void setTotalTrades(int totalTrades) { this.totalTrades = totalTrades; }

    public int getSuccessfulTrades() { return successfulTrades; }
    public void setSuccessfulTrades(int successfulTrades) { 
        this.successfulTrades = successfulTrades; 
    }

    public int getFailedTrades() { return failedTrades; }
    public void setFailedTrades(int failedTrades) { this.failedTrades = failedTrades; }

    public int getTotalDiffs() { return totalDiffs; }
    public void setTotalDiffs(int totalDiffs) { this.totalDiffs = totalDiffs; }
}

