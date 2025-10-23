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
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.List;

/**
 * Request for batch apply/reject diffs.
 */
@Serdeable
public class BatchApplyRequest {
    
    @NotEmpty
    private List<TradeApplyRequest> trades;
    
    @NotNull
    private DiffAction action;

    public enum DiffAction {
        APPLY,
        REJECT
    }

    // Nested class for individual trade apply request
    @Serdeable
    public static class TradeApplyRequest {
        private String tradeId;
        private String xmlWithDiffs;
        private List<String> selectedDiffIds;  // Optional: specific diffs only

        // Constructors
        public TradeApplyRequest() {}

        public TradeApplyRequest(String tradeId, String xmlWithDiffs) {
            this.tradeId = tradeId;
            this.xmlWithDiffs = xmlWithDiffs;
        }

        // Getters and Setters
        public String getTradeId() { return tradeId; }
        public void setTradeId(String tradeId) { this.tradeId = tradeId; }

        public String getXmlWithDiffs() { return xmlWithDiffs; }
        public void setXmlWithDiffs(String xmlWithDiffs) { 
            this.xmlWithDiffs = xmlWithDiffs; 
        }

        public List<String> getSelectedDiffIds() { return selectedDiffIds; }
        public void setSelectedDiffIds(List<String> selectedDiffIds) { 
            this.selectedDiffIds = selectedDiffIds; 
        }
    }

    // Constructors
    public BatchApplyRequest() {}

    // Getters and Setters
    public List<TradeApplyRequest> getTrades() { return trades; }
    public void setTrades(List<TradeApplyRequest> trades) { this.trades = trades; }

    public DiffAction getAction() { return action; }
    public void setAction(DiffAction action) { this.action = action; }
}

