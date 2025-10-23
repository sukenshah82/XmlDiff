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

import com.xmldiff.exception.InvalidXmlException;
import com.xmldiff.exception.XmlDiffException;
import com.xmldiff.model.BatchApplyRequest;
import com.xmldiff.model.BatchApplyResponse;
import com.xmldiff.model.BatchDiffResponse;
import com.xmldiff.model.DiffOperation;
import com.xmldiff.model.DiffOptions;
import com.xmldiff.model.DiffSummary;
import com.xmldiff.model.TradeXmlResult;
import com.xmldiff.model.XmlDiff;
import com.xmldiff.model.XmlDiffResult;
import com.xmldiff.model.XmlPair;
import jakarta.inject.Singleton;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.w3c.dom.CDATASection;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;
import org.xmlunit.builder.DiffBuilder;
import org.xmlunit.diff.Diff;
import org.xmlunit.diff.Difference;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.transform.OutputKeys;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerException;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import javax.xml.xpath.XPath;
import javax.xml.xpath.XPathConstants;
import javax.xml.xpath.XPathExpression;
import javax.xml.xpath.XPathExpressionException;
import javax.xml.xpath.XPathFactory;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.StringReader;
import java.io.StringWriter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Singleton
public class XmlDiffServiceImpl implements XmlDiffService {

    private static final Logger LOG = LoggerFactory.getLogger(XmlDiffServiceImpl.class);
    private static final String DIFF_NODE_NAME = "XmlDiffs";
    private static final String IGNORE_PATTERNS_FILE = "xpath-ignore-patterns.txt";

    private final DocumentBuilderFactory documentBuilderFactory;
    private final TransformerFactory transformerFactory;
    private final XPathFactory xpathFactory;
    private final Set<String> defaultIgnorePatterns;

    public XmlDiffServiceImpl() {
        this.documentBuilderFactory = DocumentBuilderFactory.newInstance();
        this.documentBuilderFactory.setNamespaceAware(true);
        this.transformerFactory = TransformerFactory.newInstance();
        this.xpathFactory = XPathFactory.newInstance();
        this.defaultIgnorePatterns = loadDefaultIgnorePatterns();
    }

    // ===== SINGLE PROCESSING METHODS =====

    @Override
    public XmlDiffResult generateDiff(String originalXml, String modifiedXml, 
                                      DiffOptions options) {
        LOG.info("Generating two-way XML diff");
        
        // Validate XML inputs
        Document originalDoc = parseXml(originalXml);
        
        // Perform comparison using XMLUnit
        List<XmlDiff> diffs = performXmlComparison(originalXml, modifiedXml, options);

        // Embed diffs into original XML
        String xmlWithDiffs = embedDiffsIntoXml(originalDoc, diffs);

        // Generate summary
        DiffSummary summary = generateSummary(diffs);

        return new XmlDiffResult("success", xmlWithDiffs, diffs, summary);
    }

    @Override
    public XmlDiffResult generateThreeWayDiff(String originalXml, String modifiedXml,
                                              String existingDiffXml, DiffOptions options) {
        LOG.info("Generating three-way XML diff");

        // Parse existing diffs from existingDiffXml
        List<XmlDiff> existingDiffs = extractDiffsFromXml(existingDiffXml);
        existingDiffs.forEach(diff -> diff.setSource("existing"));

        // Generate new diffs
        List<XmlDiff> newDiffs = performXmlComparison(originalXml, modifiedXml, options);
        newDiffs.forEach(diff -> diff.setSource("new"));

        // Merge diffs and detect conflicts
        List<XmlDiff> mergedDiffs = mergeDiffs(existingDiffs, newDiffs);

        // Parse original XML and embed merged diffs
        Document originalDoc = parseXml(originalXml);
        String xmlWithDiffs = embedDiffsIntoXml(originalDoc, mergedDiffs);

        // Generate summary
        DiffSummary summary = generateSummary(mergedDiffs);

        return new XmlDiffResult("success", xmlWithDiffs, mergedDiffs, summary);
    }

    @Override
    public String applyDiffs(String xmlWithDiffs, List<String> selectedDiffIds) {
        LOG.info("Applying {} diffs", 
                 selectedDiffIds == null ? "all" : selectedDiffIds.size());

        Document doc = parseXml(xmlWithDiffs);
        List<XmlDiff> diffs = extractDiffsFromXml(xmlWithDiffs);

        // Filter diffs if specific IDs provided
        List<XmlDiff> diffsToApply = selectedDiffIds == null || selectedDiffIds.isEmpty()
                ? diffs
                : diffs.stream()
                       .filter(d -> selectedDiffIds.contains(d.getId()))
                       .collect(Collectors.toList());

        // Apply each diff to the document
        for (XmlDiff diff : diffsToApply) {
            applyDiffToDocument(doc, diff);
        }

        // Remove <XmlDiffs> section
        removeDiffsSection(doc);

        return documentToString(doc);
    }

    @Override
    public String rejectDiffs(String xmlWithDiffs, List<String> selectedDiffIds) {
        LOG.info("Rejecting {} diffs", 
                 selectedDiffIds == null ? "all" : selectedDiffIds.size());

        if (selectedDiffIds == null || selectedDiffIds.isEmpty()) {
            // Reject all - just remove entire <XmlDiffs> section
            Document doc = parseXml(xmlWithDiffs);
            removeDiffsSection(doc);
            return documentToString(doc);
        }

        // Reject specific diffs - remove them from <XmlDiffs> section
        Document doc = parseXml(xmlWithDiffs);
        List<XmlDiff> allDiffs = extractDiffsFromXml(xmlWithDiffs);
        
        // Keep diffs that are NOT in selectedDiffIds
        List<XmlDiff> remainingDiffs = allDiffs.stream()
                .filter(d -> !selectedDiffIds.contains(d.getId()))
                .collect(Collectors.toList());

        // Remove old diffs section
        removeDiffsSection(doc);

        // Re-add remaining diffs if any
        if (!remainingDiffs.isEmpty()) {
            return embedDiffsIntoXml(doc, remainingDiffs);
        }

        return documentToString(doc);
    }

    // ===== BATCH PROCESSING METHODS =====

    @Override
    public BatchDiffResponse generateDiffBatch(List<XmlPair> xmlPairs, DiffOptions options) {
        LOG.info("Generating batch XML diffs for {} trades", xmlPairs.size());

        List<TradeXmlResult> results = new ArrayList<>();

        for (XmlPair pair : xmlPairs) {
            try {
                XmlDiffResult singleResult;

                if (pair.getExistingDiffXml() != null && 
                    !pair.getExistingDiffXml().trim().isEmpty()) {
                    // Three-way diff
                    singleResult = generateThreeWayDiff(
                            pair.getOriginalXml(),
                            pair.getModifiedXml(),
                            pair.getExistingDiffXml(),
                            options
                    );
                } else {
                    // Two-way diff
                    singleResult = generateDiff(
                            pair.getOriginalXml(),
                            pair.getModifiedXml(),
                            options
                    );
                }

                // Convert to TradeXmlResult
                TradeXmlResult tradeResult = new TradeXmlResult(
                        pair.getTradeId(),
                        singleResult.getXmlWithDiffs(),
                        singleResult.getDiffs(),
                        singleResult.getDiffSummary()
                );
                results.add(tradeResult);

                LOG.info("Successfully processed trade: {}, diffs: {}", 
                         pair.getTradeId(), tradeResult.getDiffCount());

            } catch (Exception e) {
                LOG.error("Error processing trade: {}", pair.getTradeId(), e);
                // Create error result for this trade
                TradeXmlResult errorResult = new TradeXmlResult(
                        pair.getTradeId(), 
                        "Error: " + e.getMessage()
                );
                results.add(errorResult);
            }
        }

        String overallStatus = results.stream()
                .allMatch(r -> "success".equals(r.getStatus())) 
                ? "success" 
                : "partial";

        return new BatchDiffResponse(overallStatus, results);
    }

    @Override
    public BatchApplyResponse applyDiffsBatch(
            List<BatchApplyRequest.TradeApplyRequest> trades,
            BatchApplyRequest.DiffAction action) {
        
        LOG.info("Batch {} diffs for {} trades", action, trades.size());

        List<BatchApplyResponse.TradeApplyResult> results = new ArrayList<>();

        for (BatchApplyRequest.TradeApplyRequest trade : trades) {
            try {
                String resultXml;
                int appliedCount = trade.getSelectedDiffIds() != null 
                        ? trade.getSelectedDiffIds().size() 
                        : extractDiffsFromXml(trade.getXmlWithDiffs()).size();

                if (action == BatchApplyRequest.DiffAction.APPLY) {
                    resultXml = applyDiffs(
                            trade.getXmlWithDiffs(),
                            trade.getSelectedDiffIds()
                    );
                } else {
                    resultXml = rejectDiffs(
                            trade.getXmlWithDiffs(),
                            trade.getSelectedDiffIds()
                    );
                }

                BatchApplyResponse.TradeApplyResult tradeResult = 
                        new BatchApplyResponse.TradeApplyResult(
                                trade.getTradeId(),
                                resultXml,
                                appliedCount
                        );
                results.add(tradeResult);

                LOG.info("Successfully {} {} diffs for trade: {}", 
                         action, appliedCount, trade.getTradeId());

            } catch (Exception e) {
                LOG.error("Error {} diffs for trade: {}", action, trade.getTradeId(), e);
                BatchApplyResponse.TradeApplyResult errorResult = 
                        new BatchApplyResponse.TradeApplyResult(
                                trade.getTradeId(),
                                "Error: " + e.getMessage()
                        );
                results.add(errorResult);
            }
        }

        String overallStatus = results.stream()
                .allMatch(r -> "success".equals(r.getStatus())) 
                ? "success" 
                : "partial";

        return new BatchApplyResponse(overallStatus, action.name(), results);
    }

    // ============= PRIVATE HELPER METHODS =============

    /**
     * Load default XPath ignore patterns from resource file.
     * Returns empty set if file not found or error occurs.
     */
    private Set<String> loadDefaultIgnorePatterns() {
        Set<String> patterns = new HashSet<>();
        
        try (InputStream is = getClass().getClassLoader().getResourceAsStream(IGNORE_PATTERNS_FILE)) {
            if (is == null) {
                LOG.info("XPath ignore patterns file not found: {}. Using empty default patterns.", 
                         IGNORE_PATTERNS_FILE);
                return patterns;
            }
            
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(is))) {
                String line;
                int lineNumber = 0;
                while ((line = reader.readLine()) != null) {
                    lineNumber++;
                    // Trim whitespace
                    line = line.trim();
                    
                    // Skip empty lines and comments
                    if (line.isEmpty() || line.startsWith("#")) {
                        continue;
                    }
                    
                    patterns.add(line);
                    LOG.debug("Loaded ignore pattern from line {}: {}", lineNumber, line);
                }
            }
            
            LOG.info("Loaded {} default XPath ignore patterns from {}", 
                     patterns.size(), IGNORE_PATTERNS_FILE);
        } catch (IOException e) {
            LOG.warn("Error reading XPath ignore patterns file: {}. Using empty default patterns.", 
                     e.getMessage());
        }
        
        return patterns;
    }
    
    /**
     * Merge default ignore patterns with API-provided patterns.
     * Returns union of both sets.
     */
    private Set<String> mergeIgnorePatterns(Set<String> defaults, DiffOptions options) {
        Set<String> merged = new HashSet<>(defaults);
        
        if (options.getIgnoreXpaths() != null && !options.getIgnoreXpaths().isEmpty()) {
            merged.addAll(options.getIgnoreXpaths());
        }
        
        return merged;
    }
    
    /**
     * Check if an XPath should be ignored based on ignore patterns.
     * Supports exact XPath matches.
     */
    private boolean shouldIgnoreXPath(String xpath, Set<String> ignorePatterns) {
        if (xpath == null || ignorePatterns.isEmpty()) {
            return false;
        }
        
        // Check for exact match
        return ignorePatterns.contains(xpath);
    }

    /**
     * Parse XML string into Document.
     */
    private Document parseXml(String xmlString) {
        try {
            DocumentBuilder builder = documentBuilderFactory.newDocumentBuilder();
            InputSource inputSource = new InputSource(new StringReader(xmlString));
            return builder.parse(inputSource);
        } catch (SAXException e) {
            throw new InvalidXmlException("XML parsing failed: " + e.getMessage(), e);
        } catch (IOException | ParserConfigurationException e) {
            throw new XmlDiffException("Error parsing XML", e);
        }
    }

    /**
     * Convert Document to XML string.
     */
    private String documentToString(Document doc) {
        try {
            Transformer transformer = transformerFactory.newTransformer();
            transformer.setOutputProperty(OutputKeys.INDENT, "yes");
            transformer.setOutputProperty("{http://xml.apache.org/xslt}indent-amount", "2");
            transformer.setOutputProperty(OutputKeys.OMIT_XML_DECLARATION, "no");
            
            StringWriter writer = new StringWriter();
            transformer.transform(new DOMSource(doc), new StreamResult(writer));
            return writer.toString();
        } catch (TransformerException e) {
            throw new XmlDiffException("Error converting document to string", e);
        }
    }

    /**
     * Perform XML comparison using XMLUnit.
     * Fully supports XML namespaces and namespace-aware comparisons.
     * Filters diffs based on merged ignore patterns from file and API.
     */
    private List<XmlDiff> performXmlComparison(String originalXml, String modifiedXml,
                                               DiffOptions options) {
        List<XmlDiff> diffs = new ArrayList<>();

        try {
            // Merge default and API-provided ignore patterns
            Set<String> ignorePatterns = mergeIgnorePatterns(defaultIgnorePatterns, options);
            
            if (!ignorePatterns.isEmpty()) {
                LOG.debug("Using {} XPath ignore patterns ({} default + {} API)", 
                         ignorePatterns.size(), 
                         defaultIgnorePatterns.size(),
                         options.getIgnoreXpaths() != null ? options.getIgnoreXpaths().size() : 0);
            }
            
            // Parse documents for later XML content extraction
            Document originalDoc = parseXml(originalXml);
            Document modifiedDoc = parseXml(modifiedXml);
            
            // Build XMLUnit diff with options
            // XMLUnit automatically handles namespaces when parsing with namespace-aware parsers
            DiffBuilder diffBuilder = DiffBuilder.compare(originalXml)
                    .withTest(modifiedXml)
                    .checkForSimilar()
                    .withNamespaceContext(null)  // Use default namespace handling
                    // Use element name-based matching instead of positional matching
                    // This allows elements to be added/removed in the middle without causing spurious MODIFY diffs
                    .withNodeMatcher(new org.xmlunit.diff.DefaultNodeMatcher(
                            org.xmlunit.diff.ElementSelectors.byName));

            if (options.isIgnoreWhitespace()) {
                diffBuilder = diffBuilder.ignoreWhitespace();
            }
            if (options.isIgnoreComments()) {
                diffBuilder = diffBuilder.ignoreComments();
            }
            if (options.isIgnoreAttributeOrder()) {
                // XMLUnit doesn't have direct attribute order ignore, but it's typically not an issue
                diffBuilder = diffBuilder.normalizeWhitespace();
            }

            Diff diff = diffBuilder.build();

            if (!diff.hasDifferences()) {
                LOG.info("No differences found between XMLs");
                return diffs;
            }

            // Convert XMLUnit differences to our XmlDiff objects
            int diffIndex = 0;
            int ignoredCount = 0;
            for (Difference difference : diff.getDifferences()) {
                // Skip less useful diffs (like child element counts)
                if (shouldSkipDifference(difference)) {
                    continue;
                }
                
                XmlDiff xmlDiff = convertDifferenceToXmlDiff(difference, diffIndex++, 
                                                            originalDoc, modifiedDoc);
                
                // Filter based on XPath ignore patterns
                if (xmlDiff != null) {
                    if (shouldIgnoreXPath(xmlDiff.getXpath(), ignorePatterns)) {
                        ignoredCount++;
                        LOG.debug("Ignoring diff at XPath: {}", xmlDiff.getXpath());
                    } else {
                        diffs.add(xmlDiff);
                    }
                }
            }

            if (ignoredCount > 0) {
                LOG.info("Found {} differences ({} ignored by XPath patterns, {} included)", 
                         diffIndex, ignoredCount, diffs.size());
            } else {
                LOG.info("Found {} differences", diffs.size());
            }
        } catch (Exception e) {
            throw new XmlDiffException("Error comparing XMLs: " + e.getMessage(), e);
        }

        return diffs;
    }

    /**
     * Check if a difference should be skipped (e.g., child element counts).
     * These are less useful and often duplicative with actual ADD/REMOVE operations.
     */
    private boolean shouldSkipDifference(Difference difference) {
        String comparisonType = difference.getComparison().getType().name();
        
        // Skip child node count differences - we'll see the actual ADD/REMOVE
        if (comparisonType.contains("CHILD_NODELIST_LENGTH") || 
            comparisonType.contains("NUMBER_OF_CHILDREN")) {
            return true;
        }
        
        // Skip differences that are just about element counts
        Object controlValue = difference.getComparison().getControlDetails().getValue();
        Object testValue = difference.getComparison().getTestDetails().getValue();
        
        // If both values are just numbers (element counts), skip it
        if (controlValue instanceof Number && testValue instanceof Number) {
            return true;
        }
        
        return false;
    }
    
    /**
     * Convert XMLUnit Difference to XmlDiff object.
     * Enhanced to generate better XPaths for ADD operations and capture complete XML content.
     */
    private XmlDiff convertDifferenceToXmlDiff(Difference difference, int index,
                                               Document originalDoc, Document modifiedDoc) {
        String id = UUID.randomUUID().toString();
        String xpath = difference.getComparison().getControlDetails().getXPath();
        
        String oldValue = extractValue(difference.getComparison().getControlDetails());
        String newValue = extractValue(difference.getComparison().getTestDetails());

        DiffOperation operation = determineDiffOperation(oldValue, newValue);
        
        // Extract complete XML content for ADD/REMOVE operations
        String xmlContent = null;
        String insertAfter = null;  // For ADD operations
        
        if (operation == DiffOperation.ADD) {
            xmlContent = extractXmlFragment(difference.getComparison().getTestDetails());
            
            // Try to get better XPath from test (new) side
            String testXPath = difference.getComparison().getTestDetails().getXPath();
            if (testXPath != null && !testXPath.isEmpty() && !testXPath.contains("unknown")) {
                xpath = testXPath;
            } else {
                // Try to extract element name from the new value
                xpath = generateAddXPath(newValue, difference.getComparison().getTestDetails(), index);
            }
            
            // If xmlContent is still null, try extracting from modifiedDoc using XPath
            if (xmlContent == null && xpath != null) {
                xmlContent = extractElementFromDocumentByXPath(modifiedDoc, xpath);
            }
            
            // Capture the full XPath of the preceding sibling to maintain correct insertion order
            insertAfter = extractPrecedingSiblingXPath(difference.getComparison().getTestDetails(), modifiedDoc, xpath);
        } else if (operation == DiffOperation.REMOVE) {
            xmlContent = extractXmlFragment(difference.getComparison().getControlDetails());
            
            // If xmlContent is still null, try extracting from originalDoc using XPath
            if (xmlContent == null && xpath != null) {
                xmlContent = extractElementFromDocumentByXPath(originalDoc, xpath);
            }
        } else if (xpath == null || xpath.isEmpty()) {
            xpath = "/unknown[" + index + "]";
        }

        XmlDiff diff = new XmlDiff(id, operation, xpath, oldValue, newValue, xmlContent);
        if (insertAfter != null) {
            diff.setInsertAfter(insertAfter);
        }
        return diff;
    }
    
    /**
     * Extract the full XPath of the preceding sibling element.
     * This is used to maintain correct insertion order when applying ADD operations.
     * 
     * @param detail Comparison detail containing the node being added
     * @param modifiedDoc The modified document for XPath fallback
     * @param xpathExpr XPath of the element being added (used for fallback)
     * @return Full XPath of the preceding sibling (e.g., "/trade[1]/id[1]"), or null if no preceding sibling
     */
    private String extractPrecedingSiblingXPath(org.xmlunit.diff.Comparison.Detail detail, 
                                                Document modifiedDoc, String xpathExpr) {
        try {
            // First try to get the node from the detail
            Object value = detail.getValue();
            if (value instanceof Node) {
                Node node = (Node) value;
                if (node.getNodeType() == Node.ELEMENT_NODE) {
                    Node previousSibling = node.getPreviousSibling();
                    // Skip text nodes (whitespace) to find the actual element sibling
                    while (previousSibling != null && previousSibling.getNodeType() != Node.ELEMENT_NODE) {
                        previousSibling = previousSibling.getPreviousSibling();
                    }
                    if (previousSibling != null && previousSibling.getNodeType() == Node.ELEMENT_NODE) {
                        return buildXPath(previousSibling);
                    }
                }
            }
            
            // Fallback: try using XPath to find the node in the modified document
            if (xpathExpr != null && modifiedDoc != null) {
                XPath xpath = xpathFactory.newXPath();
                XPathExpression expr = xpath.compile(xpathExpr);
                Object result = expr.evaluate(modifiedDoc, XPathConstants.NODE);
                
                if (result instanceof Node) {
                    Node node = (Node) result;
                    Node previousSibling = node.getPreviousSibling();
                    // Skip text nodes (whitespace) to find the actual element sibling
                    while (previousSibling != null && previousSibling.getNodeType() != Node.ELEMENT_NODE) {
                        previousSibling = previousSibling.getPreviousSibling();
                    }
                    if (previousSibling != null && previousSibling.getNodeType() == Node.ELEMENT_NODE) {
                        return buildXPath(previousSibling);
                    }
                }
            }
        } catch (Exception e) {
            LOG.debug("Could not extract preceding sibling XPath: {}", e.getMessage());
        }
        return null;  // No preceding sibling (element is first child)
    }
    
    /**
     * Build the full XPath for a given node.
     * For example: /trade[1]/details[1]/name[1]
     * 
     * @param node The node to build XPath for
     * @return The full XPath expression
     */
    private String buildXPath(Node node) {
        if (node == null || node.getNodeType() == Node.DOCUMENT_NODE) {
            return "";
        }
        
        StringBuilder xpath = new StringBuilder();
        Node current = node;
        
        // Build xpath from node to root, then reverse
        while (current != null && current.getNodeType() != Node.DOCUMENT_NODE) {
            if (current.getNodeType() == Node.ELEMENT_NODE) {
                String nodeName = current.getNodeName();
                int index = getNodeIndex(current);
                xpath.insert(0, "/" + nodeName + "[" + index + "]");
            }
            current = current.getParentNode();
        }
        
        return xpath.toString();
    }
    
    /**
     * Get the index of a node among its siblings with the same name.
     * XPath uses 1-based indexing.
     * 
     * @param node The node to get index for
     * @return 1-based index
     */
    private int getNodeIndex(Node node) {
        if (node == null) {
            return 1;
        }
        
        String nodeName = node.getNodeName();
        int index = 1;
        Node sibling = node.getPreviousSibling();
        
        while (sibling != null) {
            if (sibling.getNodeType() == Node.ELEMENT_NODE && 
                nodeName.equals(sibling.getNodeName())) {
                index++;
            }
            sibling = sibling.getPreviousSibling();
        }
        
        return index;
    }
    
    /**
     * Extract element from document using XPath.
     * Returns the complete XML element as a string.
     */
    private String extractElementFromDocumentByXPath(Document doc, String xpathExpr) {
        try {
            XPath xpath = xpathFactory.newXPath();
            XPathExpression expr = xpath.compile(xpathExpr);
            Object result = expr.evaluate(doc, XPathConstants.NODE);
            
            if (result instanceof Node) {
                Node node = (Node) result;
                if (node.getNodeType() == Node.ELEMENT_NODE) {
                    return nodeToString(node);
                } else if (node.getNodeType() == Node.TEXT_NODE && node.getParentNode() != null) {
                    // If it's a text node, get the parent element
                    Node parentNode = node.getParentNode();
                    if (parentNode.getNodeType() == Node.ELEMENT_NODE) {
                        return nodeToString(parentNode);
                    }
                }
            }
        } catch (XPathExpressionException e) {
            LOG.debug("Failed to extract element using XPath: {}", xpathExpr, e);
        }
        return null;
    }
    
    /**
     * Generate a better XPath for ADD operations.
     */
    private String generateAddXPath(String newValue, org.xmlunit.diff.Comparison.Detail detail, int index) {
        // Try to get XPath from detail
        String xpath = detail.getXPath();
        if (xpath != null && !xpath.isEmpty() && !xpath.contains("unknown")) {
            return xpath;
        }
        
        // Try to extract element name from the node
        Object value = detail.getValue();
        if (value instanceof Node) {
            Node node = (Node) value;
            String parentPath = detail.getParentXPath() != null ? detail.getParentXPath() : "";
            
            if (node.getNodeType() == Node.ELEMENT_NODE) {
                String nodeName = node.getNodeName();
                return parentPath + "/" + nodeName + "[1]";
            } else if (node.getNodeType() == Node.TEXT_NODE && node.getParentNode() != null) {
                String nodeName = node.getParentNode().getNodeName();
                return parentPath + "/" + nodeName + "[1]/text()[1]";
            }
        }
        
        // Fallback: try to extract element name from XML string
        if (newValue != null && newValue.trim().startsWith("<")) {
            try {
                int endOfTag = newValue.indexOf('>');
                if (endOfTag > 0) {
                    String tag = newValue.substring(1, endOfTag).trim();
                    int spaceIndex = tag.indexOf(' ');
                    String elementName = spaceIndex > 0 ? tag.substring(0, spaceIndex) : tag;
                    return "/added/" + elementName + "[1]";
                }
            } catch (Exception e) {
                // Ignore parsing errors
            }
        }
        
        return "/added[" + index + "]";
    }

    /**
     * Extract string value from comparison detail.
     */
    private String extractValue(org.xmlunit.diff.Comparison.Detail detail) {
        Object value = detail.getValue();
        if (value == null) {
            return null;
        }
        if (value instanceof Node) {
            Node node = (Node) value;
            if (node.getNodeType() == Node.TEXT_NODE || 
                node.getNodeType() == Node.ATTRIBUTE_NODE) {
                return node.getNodeValue();
            }
            return nodeToString(node);
        }
        return value.toString();
    }

    /**
     * Convert Node to XML string.
     */
    private String nodeToString(Node node) {
        try {
            Transformer transformer = transformerFactory.newTransformer();
            transformer.setOutputProperty(OutputKeys.OMIT_XML_DECLARATION, "yes");
            StringWriter writer = new StringWriter();
            transformer.transform(new DOMSource(node), new StreamResult(writer));
            return writer.toString().trim();
        } catch (TransformerException e) {
            return node.toString();
        }
    }

    /**
     * Extract complete XML fragment from comparison detail.
     * Used for ADD/REMOVE operations to capture full element structure with nested content.
     */
    private String extractXmlFragment(org.xmlunit.diff.Comparison.Detail detail) {
        if (detail == null) {
            return null;
        }
        
        Object value = detail.getValue();
        if (value instanceof Node) {
            Node node = (Node) value;
            
            // If it's an ELEMENT_NODE, use it directly
            if (node.getNodeType() == Node.ELEMENT_NODE) {
                return nodeToString(node);
            }
            
            // If it's a TEXT_NODE or ATTRIBUTE_NODE, get the parent element
            if (node.getNodeType() == Node.TEXT_NODE || 
                node.getNodeType() == Node.ATTRIBUTE_NODE) {
                Node parentNode = node.getParentNode();
                if (parentNode != null && parentNode.getNodeType() == Node.ELEMENT_NODE) {
                    return nodeToString(parentNode);
                }
            }
        }
        return null;
    }

    /**
     * Determine diff operation based on old and new values.
     */
    private DiffOperation determineDiffOperation(String oldValue, String newValue) {
        if (oldValue == null || oldValue.isEmpty()) {
            return DiffOperation.ADD;
        } else if (newValue == null || newValue.isEmpty()) {
            return DiffOperation.REMOVE;
        } else {
            return DiffOperation.MODIFY;
        }
    }

    /**
     * Embed diffs into original XML as <XmlDiffs> section.
     * ⭐ KEY METHOD: This is where the <XmlDiffs> tag is appended to the XML
     */
    private String embedDiffsIntoXml(Document doc, List<XmlDiff> diffs) {
        try {
            // Create <XmlDiffs> element
            Element diffsRoot = doc.createElement(DIFF_NODE_NAME);
            diffsRoot.setAttribute("version", "1.0");
            diffsRoot.setAttribute("count", String.valueOf(diffs.size()));

            // Add each diff as a <change> element
            for (XmlDiff diff : diffs) {
                Element changeElement = doc.createElement("change");
                changeElement.setAttribute("id", diff.getId());
                changeElement.setAttribute("xpath", diff.getXpath());
                changeElement.setAttribute("op", diff.getOperation().name());
                
                if (diff.getSource() != null) {
                    changeElement.setAttribute("source", diff.getSource());
                }
                
                if (diff.isConflict()) {
                    changeElement.setAttribute("conflict", "true");
                    if (diff.getConflictsWith() != null) {
                        changeElement.setAttribute("conflictsWith", diff.getConflictsWith());
                    }
                }

                if (diff.getOldValue() != null) {
                    changeElement.setAttribute("old", diff.getOldValue());
                }
                
                if (diff.getNewValue() != null) {
                    // For large values, use CDATA section
                    if (diff.getNewValue().length() > 100 || 
                        diff.getNewValue().contains("<")) {
                        Element newValueElement = doc.createElement("newValue");
                        CDATASection cdata = doc.createCDATASection(diff.getNewValue());
                        newValueElement.appendChild(cdata);
                        changeElement.appendChild(newValueElement);
                    } else {
                        changeElement.setAttribute("new", diff.getNewValue());
                    }
                }

                // Serialize xmlContent field for ADD/REMOVE operations
                if (diff.getXmlContent() != null && !diff.getXmlContent().isEmpty()) {
                    Element xmlContentElement = doc.createElement("xmlContent");
                    CDATASection cdata = doc.createCDATASection(diff.getXmlContent());
                    xmlContentElement.appendChild(cdata);
                    changeElement.appendChild(xmlContentElement);
                }
                
                // Serialize insertAfter field for ADD operations (maintains order)
                if (diff.getInsertAfter() != null && !diff.getInsertAfter().isEmpty()) {
                    changeElement.setAttribute("insertAfter", diff.getInsertAfter());
                }

                diffsRoot.appendChild(changeElement);
            }

            // ⭐ CRITICAL LINE: Append <XmlDiffs> to document root
            doc.getDocumentElement().appendChild(diffsRoot);

            return documentToString(doc);
        } catch (Exception e) {
            throw new XmlDiffException("Error embedding diffs into XML", e);
        }
    }

    /**
     * Extract XmlDiff objects from XML with <XmlDiffs> section.
     */
    private List<XmlDiff> extractDiffsFromXml(String xmlWithDiffs) {
        List<XmlDiff> diffs = new ArrayList<>();
        Document doc = parseXml(xmlWithDiffs);

        NodeList diffNodes = doc.getElementsByTagName(DIFF_NODE_NAME);
        if (diffNodes.getLength() == 0) {
            return diffs;
        }

        Element diffsElement = (Element) diffNodes.item(0);
        NodeList changeNodes = diffsElement.getElementsByTagName("change");

        for (int i = 0; i < changeNodes.getLength(); i++) {
            Element changeElement = (Element) changeNodes.item(i);
            XmlDiff diff = new XmlDiff();
            
            diff.setId(changeElement.getAttribute("id"));
            diff.setXpath(changeElement.getAttribute("xpath"));
            diff.setOperation(DiffOperation.valueOf(changeElement.getAttribute("op")));
            
            if (changeElement.hasAttribute("source")) {
                diff.setSource(changeElement.getAttribute("source"));
            }
            
            if (changeElement.hasAttribute("conflict")) {
                diff.setConflict(Boolean.parseBoolean(changeElement.getAttribute("conflict")));
            }
            
            if (changeElement.hasAttribute("conflictsWith")) {
                diff.setConflictsWith(changeElement.getAttribute("conflictsWith"));
            }
            
            if (changeElement.hasAttribute("old")) {
                diff.setOldValue(changeElement.getAttribute("old"));
            }
            
            if (changeElement.hasAttribute("new")) {
                diff.setNewValue(changeElement.getAttribute("new"));
            } else {
                // Check for <newValue> child element with CDATA
                NodeList newValueNodes = changeElement.getElementsByTagName("newValue");
                if (newValueNodes.getLength() > 0) {
                    diff.setNewValue(newValueNodes.item(0).getTextContent());
                }
            }

            // Deserialize xmlContent field for ADD/REMOVE operations
            NodeList xmlContentNodes = changeElement.getElementsByTagName("xmlContent");
            if (xmlContentNodes.getLength() > 0) {
                diff.setXmlContent(xmlContentNodes.item(0).getTextContent());
            }
            
            // Deserialize insertAfter field for ADD operations
            if (changeElement.hasAttribute("insertAfter")) {
                diff.setInsertAfter(changeElement.getAttribute("insertAfter"));
            }

            diffs.add(diff);
        }

        return diffs;
    }

    /**
     * Remove <XmlDiffs> section from document.
     */
    private void removeDiffsSection(Document doc) {
        NodeList diffNodes = doc.getElementsByTagName(DIFF_NODE_NAME);
        if (diffNodes.getLength() > 0) {
            Node diffsNode = diffNodes.item(0);
            diffsNode.getParentNode().removeChild(diffsNode);
        }
    }

    /**
     * Merge existing and new diffs, detecting conflicts.
     */
    private List<XmlDiff> mergeDiffs(List<XmlDiff> existingDiffs, List<XmlDiff> newDiffs) {
        List<XmlDiff> merged = new ArrayList<>(existingDiffs);
        
        // Create map of existing diffs by xpath for conflict detection
        Map<String, XmlDiff> existingByXpath = existingDiffs.stream()
                .collect(Collectors.toMap(XmlDiff::getXpath, d -> d, (a, b) -> a));

        for (XmlDiff newDiff : newDiffs) {
            XmlDiff existingDiff = existingByXpath.get(newDiff.getXpath());
            
            if (existingDiff != null && 
                !existingDiff.getOperation().equals(newDiff.getOperation())) {
                // Conflict detected - same xpath, different operations
                newDiff.setConflict(true);
                newDiff.setConflictsWith(existingDiff.getId());
                existingDiff.setConflict(true);
                existingDiff.setConflictsWith(newDiff.getId());
            }
            
            merged.add(newDiff);
        }

        return merged;
    }

    /**
     * Apply a single diff to the document.
     */
    private void applyDiffToDocument(Document doc, XmlDiff diff) {
        try {
            XPath xpath = xpathFactory.newXPath();
            
            switch (diff.getOperation()) {
                case MODIFY:
                case REMOVE:
                    // For MODIFY and REMOVE, the target node must exist
                    XPathExpression expr = xpath.compile(diff.getXpath());
                    Object result = expr.evaluate(doc, XPathConstants.NODE);
                    
                    if (result == null) {
                        LOG.warn("XPath not found in document: {}", diff.getXpath());
                        return;
                    }
                    
                    Node targetNode = (Node) result;
                    
                    if (diff.getOperation() == DiffOperation.MODIFY) {
                        if (targetNode.getNodeType() == Node.ATTRIBUTE_NODE) {
                            targetNode.setNodeValue(diff.getNewValue());
                        } else if (targetNode.getNodeType() == Node.TEXT_NODE) {
                            // For text nodes, set the node value directly
                            targetNode.setNodeValue(diff.getNewValue());
                        } else if (targetNode.getNodeType() == Node.ELEMENT_NODE) {
                            targetNode.setTextContent(diff.getNewValue());
                        }
                    } else {  // REMOVE
                        if (diff.getXmlContent() != null) {
                            LOG.debug("Removing element with xmlContent: {}", diff.getXmlContent());
                        }
                        Node parent = targetNode.getParentNode();
                        if (parent != null) {
                            parent.removeChild(targetNode);
                        }
                    }
                    break;

                case ADD:
                    // For ADD operations, the target node doesn't exist yet
                    // We need to find the parent and append the new element
                    String parentXPath = getParentXPath(diff.getXpath());
                    
                    if (parentXPath == null) {
                        LOG.warn("Cannot determine parent XPath for: {}", diff.getXpath());
                        return;
                    }
                    
                    XPathExpression parentExpr = xpath.compile(parentXPath);
                    Object parentResult = parentExpr.evaluate(doc, XPathConstants.NODE);
                    
                    if (parentResult == null) {
                        LOG.warn("Parent XPath not found in document: {}", parentXPath);
                        return;
                    }
                    
                    Node parentNode = (Node) parentResult;
                    
                    // Prioritize xmlContent over newValue for ADD operations
                    String contentToAdd = diff.getXmlContent() != null 
                            ? diff.getXmlContent() 
                            : diff.getNewValue();
                    
                    Node nodeToInsert = null;
                    
                    if (contentToAdd != null && contentToAdd.trim().startsWith("<")) {
                        // Parse and import complete XML fragment
                        Document fragment = parseXml(contentToAdd);
                        nodeToInsert = doc.importNode(fragment.getDocumentElement(), true);
                        LOG.debug("Added element from xmlContent: {}", diff.getXmlContent());
                    } else if (contentToAdd != null) {
                        // Simple text content - create new element
                        String elementName = extractElementNameFromXPath(diff.getXpath());
                        if (elementName != null) {
                            Element newElement = doc.createElement(elementName);
                            newElement.setTextContent(contentToAdd);
                            nodeToInsert = newElement;
                            LOG.debug("Added simple element: {} with value: {}", elementName, contentToAdd);
                        }
                    }
                    
                    // Insert the node at the correct position
                    if (nodeToInsert != null) {
                        insertNodeAtCorrectPosition(parentNode, nodeToInsert, diff.getInsertAfter());
                    }
                    break;
            }

            LOG.debug("Applied diff: {} at {}", diff.getOperation(), diff.getXpath());
        } catch (XPathExpressionException e) {
            LOG.error("Invalid XPath expression: {}", diff.getXpath(), e);
            throw new XmlDiffException("Invalid XPath: " + diff.getXpath(), e);
        }
    }
    
    /**
     * Insert a node at the correct position within its parent.
     * Uses the insertAfter XPath to locate the exact preceding sibling.
     * 
     * @param parentNode The parent node to insert into
     * @param nodeToInsert The node to insert
     * @param insertAfterXPath Full XPath of the preceding sibling (e.g., "/trade[1]/id[1]")
     */
    private void insertNodeAtCorrectPosition(Node parentNode, Node nodeToInsert, String insertAfterXPath) {
        if (insertAfterXPath == null || insertAfterXPath.isEmpty()) {
            // No position hint - append at the end
            parentNode.appendChild(nodeToInsert);
            return;
        }
        
        try {
            // Use XPath to find the exact preceding sibling
            Document doc = parentNode.getOwnerDocument();
            if (doc == null && parentNode instanceof Document) {
                doc = (Document) parentNode;
            }
            
            if (doc != null) {
                XPath xpath = xpathFactory.newXPath();
                XPathExpression expr = xpath.compile(insertAfterXPath);
                Object result = expr.evaluate(doc, XPathConstants.NODE);
                
                if (result instanceof Node) {
                    Node referenceNode = (Node) result;
                    
                    // Insert after the reference node
                    Node nextSibling = referenceNode.getNextSibling();
                    if (nextSibling != null) {
                        parentNode.insertBefore(nodeToInsert, nextSibling);
                    } else {
                        parentNode.appendChild(nodeToInsert);
                    }
                    LOG.debug("Inserted element after XPath: {}", insertAfterXPath);
                    return;
                }
            }
        } catch (Exception e) {
            LOG.debug("Could not find reference node using XPath '{}': {}", insertAfterXPath, e.getMessage());
        }
        
        // Fallback: if XPath lookup failed, append at the end
        parentNode.appendChild(nodeToInsert);
        LOG.debug("Inserted element at end (XPath reference '{}' not found)", insertAfterXPath);
    }
    
    /**
     * Extract parent XPath from a child XPath.
     * Example: /trade[1]/currency2[1] -> /trade[1]
     */
    private String getParentXPath(String xpath) {
        if (xpath == null || xpath.isEmpty()) {
            return null;
        }
        
        int lastSlash = xpath.lastIndexOf('/');
        if (lastSlash <= 0) {
            return null;  // No parent (root element)
        }
        
        return xpath.substring(0, lastSlash);
    }
    
    /**
     * Extract element name from XPath.
     * Example: /trade[1]/currency2[1] -> currency2
     */
    private String extractElementNameFromXPath(String xpath) {
        if (xpath == null || xpath.isEmpty()) {
            return null;
        }
        
        // Get the last segment after the last '/'
        int lastSlash = xpath.lastIndexOf('/');
        String lastSegment = xpath.substring(lastSlash + 1);
        
        // Remove any predicates like [1]
        int bracketIndex = lastSegment.indexOf('[');
        if (bracketIndex > 0) {
            return lastSegment.substring(0, bracketIndex);
        }
        
        return lastSegment;
    }

    /**
     * Generate summary statistics for diffs.
     */
    private DiffSummary generateSummary(List<XmlDiff> diffs) {
        int added = 0, modified = 0, removed = 0, conflicts = 0;

        for (XmlDiff diff : diffs) {
            switch (diff.getOperation()) {
                case ADD: added++; break;
                case MODIFY: modified++; break;
                case REMOVE: removed++; break;
            }
            if (diff.isConflict()) {
                conflicts++;
            }
        }

        return new DiffSummary(added, modified, removed, conflicts);
    }
}

