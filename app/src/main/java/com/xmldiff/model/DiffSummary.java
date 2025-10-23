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
 * Summary statistics for XML diffs.
 */
@Serdeable
public class DiffSummary {
    private int added;
    private int modified;
    private int removed;
    private int conflicts;

    // Constructors
    public DiffSummary() {}

    public DiffSummary(int added, int modified, int removed, int conflicts) {
        this.added = added;
        this.modified = modified;
        this.removed = removed;
        this.conflicts = conflicts;
    }

    // Getters and Setters
    public int getAdded() { return added; }
    public void setAdded(int added) { this.added = added; }

    public int getModified() { return modified; }
    public void setModified(int modified) { this.modified = modified; }

    public int getRemoved() { return removed; }
    public void setRemoved(int removed) { this.removed = removed; }

    public int getConflicts() { return conflicts; }
    public void setConflicts(int conflicts) { this.conflicts = conflicts; }
}

