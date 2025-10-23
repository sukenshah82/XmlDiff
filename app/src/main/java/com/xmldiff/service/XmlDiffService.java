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
package com.xmldiff.service;

import com.xmldiff.model.BatchApplyRequest;
import com.xmldiff.model.BatchApplyResponse;
import com.xmldiff.model.BatchDiffResponse;
import com.xmldiff.model.DiffOptions;
import com.xmldiff.model.XmlDiffResult;
import com.xmldiff.model.XmlPair;
import java.util.List;

/**
 * Service interface for XML diff operations.
 * Supports both single and batch processing.
 */
public interface XmlDiffService {

    // ===== SINGLE PROCESSING METHODS =====

    /**
     * Generate two-way diff between original and modified XML.
     *
     * @param originalXml the original XML string
     * @param modifiedXml the modified XML string
     * @param options diff generation options
     * @return XmlDiffResult containing the XML with embedded diffs
     */
    XmlDiffResult generateDiff(String originalXml, String modifiedXml, DiffOptions options);

    /**
     * Generate three-way diff when existing diffs are present.
     * Detects conflicts between existing and new changes.
     *
     * @param originalXml the original XML string
     * @param modifiedXml the modified XML string
     * @param existingDiffXml XML with existing diffs
     * @param options diff generation options
     * @return XmlDiffResult with merged diffs and conflict detection
     */
    XmlDiffResult generateThreeWayDiff(String originalXml, String modifiedXml, 
                                       String existingDiffXml, DiffOptions options);

    /**
     * Apply selected diffs to XML.
     * If selectedDiffIds is null or empty, applies all diffs.
     *
     * @param xmlWithDiffs XML containing embedded diffs
     * @param selectedDiffIds list of diff IDs to apply (null = all)
     * @return XML string with diffs applied and diff section removed
     */
    String applyDiffs(String xmlWithDiffs, List<String> selectedDiffIds);

    /**
     * Reject (remove) selected diffs from XML.
     * If selectedDiffIds is null or empty, rejects all diffs.
     *
     * @param xmlWithDiffs XML containing embedded diffs
     * @param selectedDiffIds list of diff IDs to reject (null = all)
     * @return XML string with selected diffs removed
     */
    String rejectDiffs(String xmlWithDiffs, List<String> selectedDiffIds);

    // ===== BATCH PROCESSING METHODS =====

    /**
     * Generate diffs for multiple trade XMLs in batch.
     * Each trade is processed independently with individual error handling.
     * 
     * @param xmlPairs list of XML pairs (tradeId + original + modified)
     * @param options diff options applied to all pairs
     * @return batch response with results for each trade
     */
    BatchDiffResponse generateDiffBatch(List<XmlPair> xmlPairs, DiffOptions options);

    /**
     * Apply or reject diffs for multiple trades in batch.
     * 
     * @param trades list of trades with XMLs and selected diff IDs
     * @param action APPLY or REJECT
     * @return batch response with results for each trade
     */
    BatchApplyResponse applyDiffsBatch(List<BatchApplyRequest.TradeApplyRequest> trades, 
                                       BatchApplyRequest.DiffAction action);
}

