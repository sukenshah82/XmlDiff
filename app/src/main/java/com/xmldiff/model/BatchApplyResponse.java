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
 * Response for batch apply/reject diffs.
 */
@Serdeable
public class BatchApplyResponse {
    private String status;
    private String action;
    private List<TradeApplyResult> results;
    private int totalTrades;
    private int successfulTrades;
    private int failedTrades;
    private int totalApplied;

    @Serdeable
    public static class TradeApplyResult {
        private String tradeId;
        private String status;
        private String resultXml;
        private int appliedCount;
        private String errorMessage;

        // Constructors
        public TradeApplyResult() {}

        public TradeApplyResult(String tradeId, String resultXml, int appliedCount) {
            this.tradeId = tradeId;
            this.status = "success";
            this.resultXml = resultXml;
            this.appliedCount = appliedCount;
        }

        public TradeApplyResult(String tradeId, String errorMessage) {
            this.tradeId = tradeId;
            this.status = "error";
            this.errorMessage = errorMessage;
        }

        // Getters and Setters
        public String getTradeId() { return tradeId; }
        public void setTradeId(String tradeId) { this.tradeId = tradeId; }

        public String getStatus() { return status; }
        public void setStatus(String status) { this.status = status; }

        public String getResultXml() { return resultXml; }
        public void setResultXml(String resultXml) { this.resultXml = resultXml; }

        public int getAppliedCount() { return appliedCount; }
        public void setAppliedCount(int appliedCount) { this.appliedCount = appliedCount; }

        public String getErrorMessage() { return errorMessage; }
        public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
    }

    // Constructors
    public BatchApplyResponse() {}

    public BatchApplyResponse(String status, String action, List<TradeApplyResult> results) {
        this.status = status;
        this.action = action;
        this.results = results;
        this.totalTrades = results.size();
        
        this.successfulTrades = (int) results.stream()
                .filter(r -> "success".equals(r.getStatus()))
                .count();
        this.failedTrades = totalTrades - successfulTrades;
        
        this.totalApplied = results.stream()
                .filter(r -> "success".equals(r.getStatus()))
                .mapToInt(TradeApplyResult::getAppliedCount)
                .sum();
    }

    // Getters and Setters
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getAction() { return action; }
    public void setAction(String action) { this.action = action; }

    public List<TradeApplyResult> getResults() { return results; }
    public void setResults(List<TradeApplyResult> results) { this.results = results; }

    public int getTotalTrades() { return totalTrades; }
    public void setTotalTrades(int totalTrades) { this.totalTrades = totalTrades; }

    public int getSuccessfulTrades() { return successfulTrades; }
    public void setSuccessfulTrades(int successfulTrades) { 
        this.successfulTrades = successfulTrades; 
    }

    public int getFailedTrades() { return failedTrades; }
    public void setFailedTrades(int failedTrades) { this.failedTrades = failedTrades; }

    public int getTotalApplied() { return totalApplied; }
    public void setTotalApplied(int totalApplied) { this.totalApplied = totalApplied; }
}

