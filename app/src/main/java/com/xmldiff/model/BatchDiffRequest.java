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
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import java.util.List;

/**
 * Request for batch XML diff generation.
 * Supports multiple trade XMLs in a single request.
 */
@Serdeable
public class BatchDiffRequest {
    
    @NotEmpty
    @Valid
    private List<XmlPair> xmlPairs;
    
    private DiffOptions options;

    // Constructors
    public BatchDiffRequest() {
        this.options = new DiffOptions();
    }

    public BatchDiffRequest(List<XmlPair> xmlPairs, DiffOptions options) {
        this.xmlPairs = xmlPairs;
        this.options = options != null ? options : new DiffOptions();
    }

    // Getters and Setters
    public List<XmlPair> getXmlPairs() { return xmlPairs; }
    public void setXmlPairs(List<XmlPair> xmlPairs) { this.xmlPairs = xmlPairs; }

    public DiffOptions getOptions() { return options; }
    public void setOptions(DiffOptions options) { this.options = options; }
}

