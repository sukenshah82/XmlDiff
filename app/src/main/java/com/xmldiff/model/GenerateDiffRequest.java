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
import jakarta.validation.constraints.NotBlank;

/**
 * Request for generating XML diffs.
 */
@Serdeable
public class GenerateDiffRequest {
    
    @NotBlank
    private String originalXml;
    
    @NotBlank
    private String modifiedXml;
    
    private String existingDiffXml;  // Optional for three-way diff
    
    private DiffOptions options;

    // Constructors
    public GenerateDiffRequest() {
        this.options = new DiffOptions();
    }

    public GenerateDiffRequest(String originalXml, String modifiedXml, DiffOptions options) {
        this.originalXml = originalXml;
        this.modifiedXml = modifiedXml;
        this.options = options != null ? options : new DiffOptions();
    }

    // Getters and Setters
    public String getOriginalXml() { return originalXml; }
    public void setOriginalXml(String originalXml) { this.originalXml = originalXml; }

    public String getModifiedXml() { return modifiedXml; }
    public void setModifiedXml(String modifiedXml) { this.modifiedXml = modifiedXml; }

    public String getExistingDiffXml() { return existingDiffXml; }
    public void setExistingDiffXml(String existingDiffXml) { this.existingDiffXml = existingDiffXml; }

    public DiffOptions getOptions() { return options; }
    public void setOptions(DiffOptions options) { this.options = options; }
}

