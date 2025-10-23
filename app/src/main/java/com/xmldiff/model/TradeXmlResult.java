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
 * Result for a single trade's XML diff generation.
 */
@Serdeable
public class TradeXmlResult {
    private String tradeId;
    private String status;
    private String xmlWithDiffs;
    private int diffCount;
    private DiffSummary diffSummary;
    private List<XmlDiff> diffs;
    private String errorMessage;  // In case of error for this specific trade

    // Constructors
    public TradeXmlResult() {}

    public TradeXmlResult(String tradeId, String xmlWithDiffs, List<XmlDiff> diffs, 
                          DiffSummary summary) {
        this.tradeId = tradeId;
        this.status = "success";
        this.xmlWithDiffs = xmlWithDiffs;
        this.diffs = diffs;
        this.diffCount = diffs.size();
        this.diffSummary = summary;
    }

    public TradeXmlResult(String tradeId, String errorMessage) {
        this.tradeId = tradeId;
        this.status = "error";
        this.errorMessage = errorMessage;
    }

    // Getters and Setters
    public String getTradeId() { return tradeId; }
    public void setTradeId(String tradeId) { this.tradeId = tradeId; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getXmlWithDiffs() { return xmlWithDiffs; }
    public void setXmlWithDiffs(String xmlWithDiffs) { this.xmlWithDiffs = xmlWithDiffs; }

    public int getDiffCount() { return diffCount; }
    public void setDiffCount(int diffCount) { this.diffCount = diffCount; }

    public DiffSummary getDiffSummary() { return diffSummary; }
    public void setDiffSummary(DiffSummary diffSummary) { this.diffSummary = diffSummary; }

    public List<XmlDiff> getDiffs() { return diffs; }
    public void setDiffs(List<XmlDiff> diffs) { this.diffs = diffs; }

    public String getErrorMessage() { return errorMessage; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
}

