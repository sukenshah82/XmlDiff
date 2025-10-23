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
 * Result of XML diff generation.
 */
@Serdeable
public class XmlDiffResult {
    private String status;
    private String xmlWithDiffs;
    private List<XmlDiff> diffs;
    private DiffSummary diffSummary;

    // Constructors
    public XmlDiffResult() {}

    public XmlDiffResult(String status, String xmlWithDiffs, List<XmlDiff> diffs, DiffSummary diffSummary) {
        this.status = status;
        this.xmlWithDiffs = xmlWithDiffs;
        this.diffs = diffs;
        this.diffSummary = diffSummary;
    }

    // Getters and Setters
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getXmlWithDiffs() { return xmlWithDiffs; }
    public void setXmlWithDiffs(String xmlWithDiffs) { this.xmlWithDiffs = xmlWithDiffs; }

    public List<XmlDiff> getDiffs() { return diffs; }
    public void setDiffs(List<XmlDiff> diffs) { this.diffs = diffs; }

    public DiffSummary getDiffSummary() { return diffSummary; }
    public void setDiffSummary(DiffSummary diffSummary) { this.diffSummary = diffSummary; }
}

