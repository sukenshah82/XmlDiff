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

/**
 * Represents a single XML difference.
 */
@Serdeable
public class XmlDiff {
    private String id;
    private DiffOperation operation;
    private String xpath;
    private String oldValue;
    private String newValue;
    private String xmlContent;  // Complete XML fragment for ADD/REMOVE operations
    private String insertAfter;  // For ADD operations: name of preceding sibling element (maintains order)
    private String source;  // "existing" or "new" for three-way diff
    private boolean conflict;
    private String conflictsWith;

    // Constructors
    public XmlDiff() {}

    public XmlDiff(String id, DiffOperation operation, String xpath, 
                   String oldValue, String newValue) {
        this(id, operation, xpath, oldValue, newValue, null);
    }

    public XmlDiff(String id, DiffOperation operation, String xpath, 
                   String oldValue, String newValue, String xmlContent) {
        this.id = id;
        this.operation = operation;
        this.xpath = xpath;
        this.oldValue = oldValue;
        this.newValue = newValue;
        this.xmlContent = xmlContent;
        this.source = "new";
        this.conflict = false;
    }

    // Getters and Setters
    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public DiffOperation getOperation() { return operation; }
    public void setOperation(DiffOperation operation) { this.operation = operation; }

    public String getXpath() { return xpath; }
    public void setXpath(String xpath) { this.xpath = xpath; }

    public String getOldValue() { return oldValue; }
    public void setOldValue(String oldValue) { this.oldValue = oldValue; }

    public String getNewValue() { return newValue; }
    public void setNewValue(String newValue) { this.newValue = newValue; }

    public String getXmlContent() { return xmlContent; }
    public void setXmlContent(String xmlContent) { this.xmlContent = xmlContent; }

    public String getInsertAfter() { return insertAfter; }
    public void setInsertAfter(String insertAfter) { this.insertAfter = insertAfter; }

    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }

    public boolean isConflict() { return conflict; }
    public void setConflict(boolean conflict) { this.conflict = conflict; }

    public String getConflictsWith() { return conflictsWith; }
    public void setConflictsWith(String conflictsWith) { this.conflictsWith = conflictsWith; }

    @Override
    public String toString() {
        return "XmlDiff{" +
                "id='" + id + '\'' +
                ", operation=" + operation +
                ", xpath='" + xpath + '\'' +
                ", conflict=" + conflict +
                ", hasXmlContent=" + (xmlContent != null && !xmlContent.isEmpty()) +
                '}';
    }
}

