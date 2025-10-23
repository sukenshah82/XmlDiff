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
 * Options for XML diff generation.
 */
@Serdeable
public class DiffOptions {
    private boolean ignoreWhitespace = true;
    private boolean ignoreComments = true;
    private boolean ignoreAttributeOrder = true;
    private List<String> ignoreXpaths;

    // Constructors
    public DiffOptions() {}

    public DiffOptions(boolean ignoreWhitespace, boolean ignoreComments, boolean ignoreAttributeOrder) {
        this.ignoreWhitespace = ignoreWhitespace;
        this.ignoreComments = ignoreComments;
        this.ignoreAttributeOrder = ignoreAttributeOrder;
    }

    // Getters and Setters
    public boolean isIgnoreWhitespace() { return ignoreWhitespace; }
    public void setIgnoreWhitespace(boolean ignoreWhitespace) { this.ignoreWhitespace = ignoreWhitespace; }

    public boolean isIgnoreComments() { return ignoreComments; }
    public void setIgnoreComments(boolean ignoreComments) { this.ignoreComments = ignoreComments; }

    public boolean isIgnoreAttributeOrder() { return ignoreAttributeOrder; }
    public void setIgnoreAttributeOrder(boolean ignoreAttributeOrder) { 
        this.ignoreAttributeOrder = ignoreAttributeOrder; 
    }

    public List<String> getIgnoreXpaths() { return ignoreXpaths; }
    public void setIgnoreXpaths(List<String> ignoreXpaths) { this.ignoreXpaths = ignoreXpaths; }
}

