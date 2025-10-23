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

import com.fasterxml.jackson.annotation.JsonProperty;
import io.micronaut.serde.annotation.Serdeable;
import jakarta.validation.constraints.NotBlank;

/**
 * Represents a single XML pair for diff generation.
 * Used for batch processing multiple trades.
 */
@Serdeable
public class XmlPair {
    
    @NotBlank
    private String tradeId;
    
    @NotBlank
    private String originalXml;
    
    @NotBlank
    private String modifiedXml;
    
    private String existingDiffXml;  // Optional for three-way diff

    // Constructors
    public XmlPair() {}

    public XmlPair(String tradeId, String originalXml, String modifiedXml) {
        this.tradeId = tradeId;
        this.originalXml = originalXml;
        this.modifiedXml = modifiedXml;
    }

    // Getters and Setters
    public String getTradeId() { return tradeId; }
    public void setTradeId(String tradeId) { this.tradeId = tradeId; }

    public String getOriginalXml() { return originalXml; }
    public void setOriginalXml(String originalXml) { this.originalXml = originalXml; }

    public String getModifiedXml() { return modifiedXml; }
    public void setModifiedXml(String modifiedXml) { this.modifiedXml = modifiedXml; }

    public String getExistingDiffXml() { return existingDiffXml; }
    public void setExistingDiffXml(String existingDiffXml) { 
        this.existingDiffXml = existingDiffXml; 
    }
}

