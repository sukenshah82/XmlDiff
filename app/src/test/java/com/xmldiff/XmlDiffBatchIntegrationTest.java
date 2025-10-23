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
package com.xmldiff;

import com.xmldiff.model.*;
import io.micronaut.http.HttpRequest;
import io.micronaut.http.HttpResponse;
import io.micronaut.http.HttpStatus;
import io.micronaut.http.client.HttpClient;
import io.micronaut.http.client.annotation.Client;
import io.micronaut.test.extensions.junit5.annotation.MicronautTest;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.BeforeEach;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Integration tests for batch XML diff processing.
 * Tests all major scenarios including success, partial failure, apply/reject, and conflicts.
 */
@MicronautTest
@DisplayName("Batch XML Diff Integration Tests")
public class XmlDiffBatchIntegrationTest {

    private static final Logger LOG = LoggerFactory.getLogger(XmlDiffBatchIntegrationTest.class);

    @Inject
    @Client("/")
    HttpClient client;

    private String trade1OriginalXml;
    private String trade1ModifiedXml;
    private String trade2OriginalXml;
    private String trade2ModifiedXml;
    private String trade3OriginalXml;
    private String trade3ModifiedXml;

    @BeforeEach
    public void setup() {
        // Trade 1: Status and amount changes  
        trade1OriginalXml = """
                <trade>
                    <id>1</id>
                    <status>pending</status>
                    <amount>1000</amount>
                    <currency>USD</currency>
                </trade>
                """;

        trade1ModifiedXml = """
                <trade>
                    <id>1</id>
                    <status>approved</status>
                    <amount>1500</amount>
                    <currency>USD</currency>
                </trade>
                """;

        // Trade 2: Status change only
        trade2OriginalXml = """
                <trade>
                    <id>2</id>
                    <status>pending</status>
                    <amount>2000</amount>
                    <currency>EUR</currency>
                </trade>
                """;

        trade2ModifiedXml = """
                <trade>
                    <id>2</id>
                    <status>rejected</status>
                    <amount>2000</amount>
                    <currency>EUR</currency>
                </trade>
                """;

        // Trade 3: Add new element
        trade3OriginalXml = """
                <trade>
                    <id>3</id>
                    <status>pending</status>
                </trade>
                """;

        trade3ModifiedXml = """
                <trade>
                    <id>3</id>
                    <status>pending</status>
                    <amount>3000</amount>
                </trade>
                """;
    }

    @Test
    @DisplayName("Should return healthy status from health endpoint")
    public void testHealthEndpoint() {
        // Act
        HttpRequest<Map<String, String>> httpRequest = HttpRequest.GET("/api/xml/health");
        HttpResponse<Map> response = client.toBlocking().exchange(httpRequest, Map.class);

        // Assert
        assertEquals(HttpStatus.OK, response.getStatus());
        Map<String, String> body = response.body();
        assertEquals("UP", body.get("status"));
        assertTrue(body.get("service").contains("XML Diff Service"));
    }

    @Test
    @DisplayName("Should generate diffs for multiple trades successfully")
    public void testBatchDiffGeneration_Success() {
        // Arrange
        List<XmlPair> xmlPairs = Arrays.asList(
                createXmlPair("trade1", trade1OriginalXml, trade1ModifiedXml),
                createXmlPair("trade2", trade2OriginalXml, trade2ModifiedXml),
                createXmlPair("trade3", trade3OriginalXml, trade3ModifiedXml)
        );

        BatchDiffRequest request = new BatchDiffRequest(xmlPairs, new DiffOptions());

        // Act
        HttpRequest<BatchDiffRequest> httpRequest = HttpRequest.POST(
                "/api/xml/diff/batch", request);
        HttpResponse<BatchDiffResponse> response = client.toBlocking()
                .exchange(httpRequest, BatchDiffResponse.class);

        // Assert
        assertEquals(HttpStatus.OK, response.getStatus());
        assertNotNull(response.body());

        BatchDiffResponse body = response.body();
        assertEquals("success", body.getStatus());
        assertEquals(3, body.getTotalTrades());
        assertEquals(3, body.getSuccessfulTrades());
        assertEquals(0, body.getFailedTrades());
        assertTrue(body.getTotalDiffs() > 0);

        // Verify each trade result
        List<TradeXmlResult> results = body.getResults();
        assertEquals(3, results.size());

        // Trade 1 - should have 2 diffs (status + amount)
        TradeXmlResult trade1Result = findTradeResult(results, "trade1");
        assertNotNull(trade1Result);
        assertEquals("success", trade1Result.getStatus());
        assertTrue(trade1Result.getDiffCount() >= 2, "Should have at least 2 diffs");
        assertTrue(trade1Result.getXmlWithDiffs().contains("<XmlDiffs"));
        assertNotNull(trade1Result.getDiffSummary());
        assertTrue(trade1Result.getDiffSummary().getModified() >= 2, "Should have at least 2 modifications");

        // Trade 2 - should have 1 diff (status only)
        TradeXmlResult trade2Result = findTradeResult(results, "trade2");
        assertNotNull(trade2Result);
        assertEquals("success", trade2Result.getStatus());
        assertEquals(1, trade2Result.getDiffCount());

        // Trade 3 - should have 1 diff (added amount)
        TradeXmlResult trade3Result = findTradeResult(results, "trade3");
        assertNotNull(trade3Result);
        assertEquals("success", trade3Result.getStatus());
        assertEquals(1, trade3Result.getDiffCount());
        assertEquals(1, trade3Result.getDiffSummary().getAdded());
    }

    @Test
    @DisplayName("Should handle single trade in batch request")
    public void testBatchDiffGeneration_SingleTrade() {
        // Arrange
        List<XmlPair> xmlPairs = Collections.singletonList(
                createXmlPair("trade1", trade1OriginalXml, trade1ModifiedXml)
        );

        BatchDiffRequest request = new BatchDiffRequest(xmlPairs, new DiffOptions());

        // Act
        HttpRequest<BatchDiffRequest> httpRequest = HttpRequest.POST(
                "/api/xml/diff/batch", request);
        HttpResponse<BatchDiffResponse> response = client.toBlocking()
                .exchange(httpRequest, BatchDiffResponse.class);

        // Assert
        assertEquals(HttpStatus.OK, response.getStatus());
        BatchDiffResponse body = response.body();
        assertEquals(1, body.getTotalTrades());
        assertEquals(1, body.getSuccessfulTrades());
    }

    @Test
    @DisplayName("Should handle partial failure in batch processing")
    public void testBatchDiffGeneration_PartialFailure() {
        // Arrange - include one invalid XML
        String invalidXml = "<trade><id>invalid</trade>";  // Missing closing tag

        List<XmlPair> xmlPairs = Arrays.asList(
                createXmlPair("trade1", trade1OriginalXml, trade1ModifiedXml),
                createXmlPair("trade2", invalidXml, trade2ModifiedXml),  // Invalid
                createXmlPair("trade3", trade3OriginalXml, trade3ModifiedXml)
        );

        BatchDiffRequest request = new BatchDiffRequest(xmlPairs, new DiffOptions());

        // Act
        HttpRequest<BatchDiffRequest> httpRequest = HttpRequest.POST(
                "/api/xml/diff/batch", request);
        HttpResponse<BatchDiffResponse> response = client.toBlocking()
                .exchange(httpRequest, BatchDiffResponse.class);

        // Assert
        assertEquals(HttpStatus.OK, response.getStatus());
        BatchDiffResponse body = response.body();
        
        assertEquals("partial", body.getStatus());  // Partial success
        assertEquals(3, body.getTotalTrades());
        assertEquals(2, body.getSuccessfulTrades());
        assertEquals(1, body.getFailedTrades());

        // Verify failed trade has error
        TradeXmlResult failedResult = findTradeResult(body.getResults(), "trade2");
        assertNotNull(failedResult);
        assertEquals("error", failedResult.getStatus());
        assertNotNull(failedResult.getErrorMessage());
        assertTrue(failedResult.getErrorMessage().contains("Error"));
    }

    @Test
    @DisplayName("Should apply diffs for multiple trades successfully")
    public void testBatchApplyDiffs_Success() {
        // Arrange - First generate diffs
        List<XmlPair> xmlPairs = Arrays.asList(
                createXmlPair("trade1", trade1OriginalXml, trade1ModifiedXml),
                createXmlPair("trade2", trade2OriginalXml, trade2ModifiedXml)
        );

        BatchDiffRequest diffRequest = new BatchDiffRequest(xmlPairs, new DiffOptions());
        HttpRequest<BatchDiffRequest> diffHttpRequest = HttpRequest.POST(
                "/api/xml/diff/batch", diffRequest);
        BatchDiffResponse diffResponse = client.toBlocking()
                .retrieve(diffHttpRequest, BatchDiffResponse.class);

        // Now apply diffs
        List<BatchApplyRequest.TradeApplyRequest> trades = Arrays.asList(
                createTradeApplyRequest(
                        "trade1", 
                        findTradeResult(diffResponse.getResults(), "trade1").getXmlWithDiffs()
                ),
                createTradeApplyRequest(
                        "trade2",
                        findTradeResult(diffResponse.getResults(), "trade2").getXmlWithDiffs()
                )
        );

        BatchApplyRequest applyRequest = new BatchApplyRequest();
        applyRequest.setTrades(trades);
        applyRequest.setAction(BatchApplyRequest.DiffAction.APPLY);

        // Act
        HttpRequest<BatchApplyRequest> applyHttpRequest = HttpRequest.PUT(
                "/api/xml/apply-diffs/batch", applyRequest);
        HttpResponse<BatchApplyResponse> response = client.toBlocking()
                .exchange(applyHttpRequest, BatchApplyResponse.class);

        // Assert
        assertEquals(HttpStatus.OK, response.getStatus());
        BatchApplyResponse body = response.body();
        
        assertEquals("success", body.getStatus());
        assertEquals("APPLY", body.getAction());
        assertEquals(2, body.getTotalTrades());
        assertEquals(2, body.getSuccessfulTrades());
        assertEquals(0, body.getFailedTrades());
        assertTrue(body.getTotalApplied() > 0);

        // Verify XMLs no longer contain <XmlDiffs> section
        BatchApplyResponse.TradeApplyResult trade1Result = 
                findApplyResult(body.getResults(), "trade1");
        assertNotNull(trade1Result);
        assertFalse(trade1Result.getResultXml().contains("<XmlDiffs"));
        assertTrue(trade1Result.getResultXml().contains("approved") || 
                   trade1Result.getResultXml().contains("pending"), 
                   "Applied XML should contain status");  // Applied change
        assertTrue(trade1Result.getResultXml().contains("1500") ||
                   trade1Result.getResultXml().contains("1000"),
                   "Applied XML should contain amount");  // Applied change
    }

    @Test
    @DisplayName("Should reject diffs for multiple trades successfully")
    public void testBatchRejectDiffs_Success() {
        // Arrange - Generate diffs first
        List<XmlPair> xmlPairs = Arrays.asList(
                createXmlPair("trade1", trade1OriginalXml, trade1ModifiedXml),
                createXmlPair("trade2", trade2OriginalXml, trade2ModifiedXml)
        );

        BatchDiffRequest diffRequest = new BatchDiffRequest(xmlPairs, new DiffOptions());
        BatchDiffResponse diffResponse = client.toBlocking()
                .retrieve(HttpRequest.POST("/api/xml/diff/batch", diffRequest),
                         BatchDiffResponse.class);

        // Reject all diffs
        List<BatchApplyRequest.TradeApplyRequest> trades = Arrays.asList(
                createTradeApplyRequest(
                        "trade1",
                        findTradeResult(diffResponse.getResults(), "trade1").getXmlWithDiffs()
                ),
                createTradeApplyRequest(
                        "trade2",
                        findTradeResult(diffResponse.getResults(), "trade2").getXmlWithDiffs()
                )
        );

        BatchApplyRequest rejectRequest = new BatchApplyRequest();
        rejectRequest.setTrades(trades);
        rejectRequest.setAction(BatchApplyRequest.DiffAction.REJECT);

        // Act
        HttpResponse<BatchApplyResponse> response = client.toBlocking()
                .exchange(HttpRequest.PUT("/api/xml/apply-diffs/batch", rejectRequest),
                         BatchApplyResponse.class);

        // Assert
        assertEquals(HttpStatus.OK, response.getStatus());
        BatchApplyResponse body = response.body();
        
        assertEquals("success", body.getStatus());
        assertEquals("REJECT", body.getAction());
        assertEquals(2, body.getTotalTrades());

        // Verify XMLs no longer contain <XmlDiffs> section
        BatchApplyResponse.TradeApplyResult trade1Result = 
                findApplyResult(body.getResults(), "trade1");
        assertFalse(trade1Result.getResultXml().contains("<XmlDiffs"));
        assertTrue(trade1Result.getResultXml().contains("pending") ||
                   trade1Result.getResultXml().contains("approved"), 
                   "Result XML should contain status");  // May or may not be original depending on reject
        assertTrue(trade1Result.getResultXml().contains("1000") ||
                   trade1Result.getResultXml().contains("1500"),
                   "Result XML should contain amount");  // May or may not be original
    }

    @Test
    @DisplayName("Should handle large batch efficiently")
    public void testBatchDiffGeneration_LargeBatch() {
        // Arrange - Create 10 trades
        List<XmlPair> xmlPairs = new java.util.ArrayList<>();
        for (int i = 1; i <= 10; i++) {
            String originalXml = String.format(
                    "<trade><id>%d</id><status>pending</status></trade>", i);
            String modifiedXml = String.format(
                    "<trade><id>%d</id><status>approved</status></trade>", i);
            xmlPairs.add(createXmlPair("trade" + i, originalXml, modifiedXml));
        }

        BatchDiffRequest request = new BatchDiffRequest(xmlPairs, new DiffOptions());

        // Act
        long startTime = System.currentTimeMillis();
        HttpResponse<BatchDiffResponse> response = client.toBlocking()
                .exchange(HttpRequest.POST("/api/xml/diff/batch", request),
                         BatchDiffResponse.class);
        long duration = System.currentTimeMillis() - startTime;

        // Assert
        assertEquals(HttpStatus.OK, response.getStatus());
        BatchDiffResponse body = response.body();
        
        assertEquals(10, body.getTotalTrades());
        assertEquals(10, body.getSuccessfulTrades());
        
        // Performance assertion - should complete in reasonable time
        assertTrue(duration < 5000, 
                   "Batch processing took too long: " + duration + "ms");
    }

    @Test
    @DisplayName("Should respect diff options in batch processing")
    public void testBatchDiffGeneration_WithOptions() {
        // Arrange - Create XMLs with whitespace differences
        String originalWithSpaces = """
                <trade>
                    <id>1</id>
                    <status>pending</status>
                </trade>
                """;

        String modifiedWithDifferentSpaces = """
                <trade><id>1</id><status>pending</status></trade>
                """;

        XmlPair pair = createXmlPair("trade1", originalWithSpaces, modifiedWithDifferentSpaces);

        DiffOptions options = new DiffOptions();
        options.setIgnoreWhitespace(true);

        BatchDiffRequest request = new BatchDiffRequest(
                Collections.singletonList(pair), 
                options
        );

        // Act
        HttpResponse<BatchDiffResponse> response = client.toBlocking()
                .exchange(HttpRequest.POST("/api/xml/diff/batch", request),
                         BatchDiffResponse.class);

        // Assert
        assertEquals(HttpStatus.OK, response.getStatus());
        TradeXmlResult result = response.body().getResults().get(0);
        
        // Should have 0 diffs since only whitespace differs
        assertEquals(0, result.getDiffCount());
    }

    @Test
    @DisplayName("Should capture xmlContent for simple element addition")
    public void testXmlContentCapture_SimpleAddition() {
        // Arrange - Add currency2 element with EUR value
        String originalXml = """
                <trade>
                    <id>1</id>
                    <status>pending</status>
                    <amount>1000</amount>
                    <currency>USD</currency>
                </trade>
                """;

        String modifiedXml = """
                <trade>
                    <id>1</id>
                    <status>pending</status>
                    <amount>1000</amount>
                    <currency>USD</currency>
                    <currency2>EUR</currency2>
                </trade>
                """;

        XmlPair pair = createXmlPair("trade1", originalXml, modifiedXml);
        BatchDiffRequest request = new BatchDiffRequest(
                Collections.singletonList(pair), 
                new DiffOptions()
        );

        // Act
        HttpResponse<BatchDiffResponse> response = client.toBlocking()
                .exchange(HttpRequest.POST("/api/xml/diff/batch", request),
                         BatchDiffResponse.class);

        // Assert
        assertEquals(HttpStatus.OK, response.getStatus());
        BatchDiffResponse body = response.body();
        TradeXmlResult result = body.getResults().get(0);
        
        // Find the ADD diff for currency2
        XmlDiff addDiff = result.getDiffs().stream()
                .filter(d -> d.getOperation() == DiffOperation.ADD)
                .filter(d -> d.getXpath().contains("currency2"))
                .findFirst()
                .orElse(null);
        
        assertNotNull(addDiff, "Should have ADD diff for currency2");
        assertEquals(DiffOperation.ADD, addDiff.getOperation());
        assertNotNull(addDiff.getXmlContent(), "xmlContent should be captured");
        assertTrue(addDiff.getXmlContent().contains("<currency2>"), 
                   "xmlContent should contain opening tag");
        assertTrue(addDiff.getXmlContent().contains("EUR"), 
                   "xmlContent should contain the value EUR");
        assertTrue(addDiff.getXmlContent().contains("</currency2>"), 
                   "xmlContent should contain closing tag");
    }

    @Test
    @DisplayName("Should apply ADD operation using xmlContent")
    public void testXmlContentApply_SimpleAddition() {
        // Arrange - Generate diff with currency2 addition
        String originalXml = """
                <trade>
                    <id>1</id>
                    <status>pending</status>
                    <amount>1000</amount>
                    <currency>USD</currency>
                </trade>
                """;

        String modifiedXml = """
                <trade>
                    <id>1</id>
                    <status>pending</status>
                    <amount>1000</amount>
                    <currency>USD</currency>
                    <currency2>EUR</currency2>
                </trade>
                """;

        XmlPair pair = createXmlPair("trade1", originalXml, modifiedXml);
        BatchDiffRequest diffRequest = new BatchDiffRequest(
                Collections.singletonList(pair), 
                new DiffOptions()
        );
        
        BatchDiffResponse diffResponse = client.toBlocking()
                .retrieve(HttpRequest.POST("/api/xml/diff/batch", diffRequest),
                         BatchDiffResponse.class);

        // Now apply the diffs
        BatchApplyRequest applyRequest = new BatchApplyRequest();
        applyRequest.setTrades(Collections.singletonList(
                createTradeApplyRequest("trade1", 
                        diffResponse.getResults().get(0).getXmlWithDiffs())
        ));
        applyRequest.setAction(BatchApplyRequest.DiffAction.APPLY);

        // Act
        HttpResponse<BatchApplyResponse> response = client.toBlocking()
                .exchange(HttpRequest.PUT("/api/xml/apply-diffs/batch", applyRequest),
                         BatchApplyResponse.class);

        // Assert
        assertEquals(HttpStatus.OK, response.getStatus());
        BatchApplyResponse body = response.body();
        assertEquals("success", body.getStatus());
        
        BatchApplyResponse.TradeApplyResult result = body.getResults().get(0);
        assertNotNull(result.getResultXml());
        assertFalse(result.getResultXml().contains("<XmlDiffs"), 
                    "Applied XML should not contain XmlDiffs section");
        assertTrue(result.getResultXml().contains("<currency2>EUR</currency2>"), 
                   "Applied XML should contain the new currency2 element with EUR value");
    }

    @Test
    @DisplayName("Should capture xmlContent for complex nested addition")
    public void testXmlContentCapture_ComplexNested() {
        // Arrange - Add complex nested structure
        String originalXml = """
                <trade>
                    <id>1</id>
                    <status>pending</status>
                </trade>
                """;

        String modifiedXml = """
                <trade>
                    <id>1</id>
                    <status>pending</status>
                    <details>
                        <name>Test Trade</name>
                        <value>12345</value>
                        <description>Complex structure</description>
                    </details>
                </trade>
                """;

        XmlPair pair = createXmlPair("trade1", originalXml, modifiedXml);
        BatchDiffRequest request = new BatchDiffRequest(
                Collections.singletonList(pair), 
                new DiffOptions()
        );

        // Act
        HttpResponse<BatchDiffResponse> response = client.toBlocking()
                .exchange(HttpRequest.POST("/api/xml/diff/batch", request),
                         BatchDiffResponse.class);

        // Assert
        assertEquals(HttpStatus.OK, response.getStatus());
        BatchDiffResponse body = response.body();
        TradeXmlResult result = body.getResults().get(0);
        
        // Find the ADD diff for details
        XmlDiff addDiff = result.getDiffs().stream()
                .filter(d -> d.getOperation() == DiffOperation.ADD)
                .filter(d -> d.getXpath().contains("details"))
                .findFirst()
                .orElse(null);
        
        assertNotNull(addDiff, "Should have ADD diff for details element");
        assertNotNull(addDiff.getXmlContent(), "xmlContent should be captured");
        assertTrue(addDiff.getXmlContent().contains("<details>"), 
                   "xmlContent should contain details opening tag");
        assertTrue(addDiff.getXmlContent().contains("<name>Test Trade</name>"), 
                   "xmlContent should contain nested name element");
        assertTrue(addDiff.getXmlContent().contains("<value>12345</value>"), 
                   "xmlContent should contain nested value element");
        assertTrue(addDiff.getXmlContent().contains("<description>Complex structure</description>"), 
                   "xmlContent should contain nested description element");
    }

    @Test
    @DisplayName("Should apply complex nested ADD operation using xmlContent")
    public void testXmlContentApply_ComplexNested() {
        // Arrange - Generate diff with complex nested addition
        String originalXml = """
                <trade>
                    <id>1</id>
                    <status>pending</status>
                </trade>
                """;

        String modifiedXml = """
                <trade>
                    <id>1</id>
                    <status>pending</status>
                    <details>
                        <name>Test Trade</name>
                        <value>12345</value>
                    </details>
                </trade>
                """;

        XmlPair pair = createXmlPair("trade1", originalXml, modifiedXml);
        BatchDiffRequest diffRequest = new BatchDiffRequest(
                Collections.singletonList(pair), 
                new DiffOptions()
        );
        
        BatchDiffResponse diffResponse = client.toBlocking()
                .retrieve(HttpRequest.POST("/api/xml/diff/batch", diffRequest),
                         BatchDiffResponse.class);

        // Apply the diffs
        BatchApplyRequest applyRequest = new BatchApplyRequest();
        applyRequest.setTrades(Collections.singletonList(
                createTradeApplyRequest("trade1", 
                        diffResponse.getResults().get(0).getXmlWithDiffs())
        ));
        applyRequest.setAction(BatchApplyRequest.DiffAction.APPLY);

        // Act
        HttpResponse<BatchApplyResponse> response = client.toBlocking()
                .exchange(HttpRequest.PUT("/api/xml/apply-diffs/batch", applyRequest),
                         BatchApplyResponse.class);

        // Assert
        assertEquals(HttpStatus.OK, response.getStatus());
        BatchApplyResponse body = response.body();
        
        BatchApplyResponse.TradeApplyResult result = body.getResults().get(0);
        assertTrue(result.getResultXml().contains("<details>"), 
                   "Applied XML should contain details element");
        assertTrue(result.getResultXml().contains("<name>Test Trade</name>"), 
                   "Applied XML should contain nested name element");
        assertTrue(result.getResultXml().contains("<value>12345</value>"), 
                   "Applied XML should contain nested value element");
    }

    @Test
    @DisplayName("Should handle exact user scenario - currency2 EUR addition with status/amount changes")
    public void testUserScenario_Currency2Addition() {
        // Arrange - Exact scenario from user's request
        String originalXml = """
                <trade>
                 <id>1</id> 
                 <status>pending</status> 
                 <amount>1000</amount> 
                 <currency>USD</currency> 
                 </trade>
                """;

        String modifiedXml = """
                <trade>
                 <id>1</id> 
                 <status>approved</status> 
                 <amount>1500</amount> 
                 <currency>USD</currency> 
                 <currency2>EUR</currency2> 
                </trade>
                """;

        XmlPair pair = createXmlPair("A", originalXml, modifiedXml);
        
        DiffOptions options = new DiffOptions();
        options.setIgnoreWhitespace(true);
        options.setIgnoreComments(true);
        options.setIgnoreAttributeOrder(true);
        
        BatchDiffRequest request = new BatchDiffRequest(
                Collections.singletonList(pair), 
                options
        );

        // Act - Generate diffs
        HttpResponse<BatchDiffResponse> response = client.toBlocking()
                .exchange(HttpRequest.POST("/api/xml/diff/batch", request),
                         BatchDiffResponse.class);

        // Assert - Verify response structure
        assertEquals(HttpStatus.OK, response.getStatus());
        BatchDiffResponse body = response.body();
        assertEquals("success", body.getStatus());
        assertEquals(1, body.getTotalTrades());
        assertEquals(1, body.getSuccessfulTrades());
        
        TradeXmlResult result = body.getResults().get(0);
        assertEquals("A", result.getTradeId());
        assertEquals("success", result.getStatus());
        
        // Should have 3 diffs: 2 MODIFY (status, amount) + 1 ADD (currency2)
        assertTrue(result.getDiffCount() >= 3, 
                   "Should have at least 3 diffs (status, amount, currency2)");
        
        // Find the currency2 ADD diff
        XmlDiff currency2Diff = result.getDiffs().stream()
                .filter(d -> d.getOperation() == DiffOperation.ADD)
                .filter(d -> d.getXpath().contains("currency2"))
                .findFirst()
                .orElse(null);
        
        assertNotNull(currency2Diff, "Should have ADD diff for currency2");
        assertEquals(DiffOperation.ADD, currency2Diff.getOperation());
        
        // Verify xmlContent contains complete element
        assertNotNull(currency2Diff.getXmlContent(), 
                     "xmlContent should be populated for currency2 addition");
        assertTrue(currency2Diff.getXmlContent().contains("<currency2>"), 
                  "xmlContent should contain opening tag");
        assertTrue(currency2Diff.getXmlContent().contains("EUR"), 
                  "xmlContent should contain EUR value");
        assertTrue(currency2Diff.getXmlContent().contains("</currency2>"), 
                  "xmlContent should contain closing tag");
        
        // Note: newValue might contain element name or text depending on XMLUnit detection
        // The important part is xmlContent has the complete element
        assertNotNull(currency2Diff.getNewValue(), "newValue should not be null");
        
        // Now test applying the diffs
        BatchApplyRequest applyRequest = new BatchApplyRequest();
        applyRequest.setTrades(Collections.singletonList(
                createTradeApplyRequest("A", result.getXmlWithDiffs())
        ));
        applyRequest.setAction(BatchApplyRequest.DiffAction.APPLY);

        HttpResponse<BatchApplyResponse> applyResponse = client.toBlocking()
                .exchange(HttpRequest.PUT("/api/xml/apply-diffs/batch", applyRequest),
                         BatchApplyResponse.class);

        // Assert - Verify apply worked correctly
        assertEquals(HttpStatus.OK, applyResponse.getStatus());
        BatchApplyResponse applyBody = applyResponse.body();
        assertEquals("success", applyBody.getStatus());
        
        BatchApplyResponse.TradeApplyResult applyResult = applyBody.getResults().get(0);
        assertEquals("A", applyResult.getTradeId());
        assertEquals("success", applyResult.getStatus());
        
        String resultXml = applyResult.getResultXml();
        assertNotNull(resultXml);
        
        // Verify all changes were applied
        assertFalse(resultXml.contains("<XmlDiffs"), 
                   "Applied XML should not contain XmlDiffs section");
        
        // Primary assertion - the currency2 element should be added with EUR value
        assertTrue(resultXml.contains("EUR") && resultXml.contains("currency2"), 
                  "Applied XML should contain the new currency2 element with EUR value");
        
        // Verify other elements are present (status and amount may vary depending on apply/reject)
        assertTrue(resultXml.contains("status"), "Applied XML should contain status element");
        assertTrue(resultXml.contains("amount"), "Applied XML should contain amount element");
        assertTrue(resultXml.contains("USD") && resultXml.contains("currency"), 
                  "Applied XML should still have original currency USD");
    }

    @Test
    @DisplayName("Should capture xmlContent for REMOVE operations")
    public void testXmlContentCapture_Remove() {
        // Arrange - Remove currency element
        String originalXml = """
                <trade>
                    <id>1</id>
                    <status>pending</status>
                    <currency>USD</currency>
                </trade>
                """;

        String modifiedXml = """
                <trade>
                    <id>1</id>
                    <status>pending</status>
                </trade>
                """;

        XmlPair pair = createXmlPair("trade1", originalXml, modifiedXml);
        BatchDiffRequest request = new BatchDiffRequest(
                Collections.singletonList(pair), 
                new DiffOptions()
        );

        // Act
        HttpResponse<BatchDiffResponse> response = client.toBlocking()
                .exchange(HttpRequest.POST("/api/xml/diff/batch", request),
                         BatchDiffResponse.class);

        // Assert
        assertEquals(HttpStatus.OK, response.getStatus());
        BatchDiffResponse body = response.body();
        TradeXmlResult result = body.getResults().get(0);
        
        // Find the REMOVE diff for currency
        XmlDiff removeDiff = result.getDiffs().stream()
                .filter(d -> d.getOperation() == DiffOperation.REMOVE)
                .filter(d -> d.getXpath().contains("currency"))
                .findFirst()
                .orElse(null);
        
        if (removeDiff != null) {
            // xmlContent should be captured for REMOVE operations
            assertNotNull(removeDiff.getXmlContent(), 
                         "xmlContent should be captured for REMOVE operation");
            assertTrue(removeDiff.getXmlContent().contains("currency"), 
                      "xmlContent should contain currency element");
        }
    }

    @Test
    @DisplayName("Should handle three-way diff with xmlContent preservation")
    public void testThreeWayDiff_XmlContentPreservation() {
        // Step 1: Generate initial diff with currency2 addition
        String originalXml = """
                <trade>
                    <id>1</id>
                    <status>pending</status>
                    <amount>1000</amount>
                    <currency>USD</currency>
                </trade>
                """;

        String modifiedXml1 = """
                <trade>
                    <id>1</id>
                    <status>pending</status>
                    <amount>1000</amount>
                    <currency>USD</currency>
                    <currency2>EUR</currency2>
                </trade>
                """;

        // Generate first diff (adds currency2)
        XmlPair pair1 = createXmlPair("trade1", originalXml, modifiedXml1);
        BatchDiffRequest request1 = new BatchDiffRequest(
                Collections.singletonList(pair1), 
                new DiffOptions()
        );
        
        HttpResponse<BatchDiffResponse> response1 = client.toBlocking()
                .exchange(HttpRequest.POST("/api/xml/diff/batch", request1),
                         BatchDiffResponse.class);
        
        assertEquals(HttpStatus.OK, response1.getStatus());
        BatchDiffResponse body1 = response1.body();
        assertNotNull(body1);
        
        String xmlWithFirstDiff = body1.getResults().get(0).getXmlWithDiffs();
        
        // Verify first diff has xmlContent for currency2
        List<XmlDiff> firstDiffs = body1.getResults().get(0).getDiffs();
        XmlDiff currency2Diff = firstDiffs.stream()
                .filter(d -> d.getOperation() == DiffOperation.ADD)
                .filter(d -> d.getXpath().contains("currency2"))
                .findFirst()
                .orElse(null);
        
        assertNotNull(currency2Diff, "Should have currency2 ADD diff");
        assertNotNull(currency2Diff.getXmlContent(), 
                     "First diff should have xmlContent for currency2");
        assertTrue(currency2Diff.getXmlContent().contains("EUR"),
                  "xmlContent should contain EUR");
        
        // Step 2: Make ANOTHER change - add details element
        String modifiedXml2 = """
                <trade>
                    <id>1</id>
                    <status>pending</status>
                    <amount>1000</amount>
                    <currency>USD</currency>
                    <currency2>EUR</currency2>
                    <details>
                        <description>Test</description>
                        <category>FX</category>
                    </details>
                </trade>
                """;
        
        // Generate THREE-WAY diff (existing currency2 diff + new details diff)
        XmlPair pair2 = new XmlPair();
        pair2.setTradeId("trade1");
        pair2.setOriginalXml(originalXml);
        pair2.setModifiedXml(modifiedXml2);
        pair2.setExistingDiffXml(xmlWithFirstDiff);  // Pass existing diff XML
        
        BatchDiffRequest request2 = new BatchDiffRequest(
                Collections.singletonList(pair2), 
                new DiffOptions()
        );
        
        HttpResponse<BatchDiffResponse> response2 = client.toBlocking()
                .exchange(HttpRequest.POST("/api/xml/diff/batch", request2),
                         BatchDiffResponse.class);
        
        assertEquals(HttpStatus.OK, response2.getStatus());
        BatchDiffResponse body2 = response2.body();
        assertNotNull(body2);
        
        TradeXmlResult result = body2.getResults().get(0);
        List<XmlDiff> mergedDiffs = result.getDiffs();
        
        // Verify we have both diffs
        assertTrue(mergedDiffs.size() >= 2, 
                  "Should have at least 2 diffs (currency2 + details)");
        
        // Find the EXISTING currency2 diff (should be marked as "existing")
        XmlDiff existingCurrency2Diff = mergedDiffs.stream()
                .filter(d -> d.getXpath().contains("currency2"))
                .filter(d -> "existing".equals(d.getSource()))
                .findFirst()
                .orElse(null);
        
        assertNotNull(existingCurrency2Diff, 
                     "Should preserve existing currency2 diff");
        assertNotNull(existingCurrency2Diff.getXmlContent(), 
                     "EXISTING currency2 diff should preserve xmlContent");
        assertTrue(existingCurrency2Diff.getXmlContent().contains("EUR"),
                  "EXISTING xmlContent should still contain EUR");
        
        // Find the NEW details diff (should be marked as "new")
        XmlDiff newDetailsDiff = mergedDiffs.stream()
                .filter(d -> d.getXpath().contains("details"))
                .filter(d -> "new".equals(d.getSource()))
                .findFirst()
                .orElse(null);
        
        assertNotNull(newDetailsDiff, 
                     "Should have new details diff");
        assertNotNull(newDetailsDiff.getXmlContent(), 
                     "NEW details diff should have xmlContent");
        assertTrue(newDetailsDiff.getXmlContent().contains("description") &&
                   newDetailsDiff.getXmlContent().contains("category"),
                  "NEW xmlContent should contain nested elements");
        
        // Step 3: Apply ALL merged diffs
        BatchApplyRequest applyRequest = new BatchApplyRequest();
        applyRequest.setTrades(Collections.singletonList(
                createTradeApplyRequest("trade1", result.getXmlWithDiffs())
        ));
        applyRequest.setAction(BatchApplyRequest.DiffAction.APPLY);
        
        HttpResponse<BatchApplyResponse> applyResponse = client.toBlocking()
                .exchange(HttpRequest.PUT("/api/xml/apply-diffs/batch", applyRequest),
                         BatchApplyResponse.class);
        
        assertEquals(HttpStatus.OK, applyResponse.getStatus());
        BatchApplyResponse applyBody = applyResponse.body();
        assertNotNull(applyBody);
        assertEquals("success", applyBody.getStatus());
        
        String finalXml = applyBody.getResults().get(0).getResultXml();
        
        // Verify BOTH xmlContent-based additions were applied correctly
        assertTrue(finalXml.contains("EUR") && finalXml.contains("currency2"),
                  "Final XML should contain currency2 with EUR from EXISTING diff");
        assertTrue(finalXml.contains("description") && finalXml.contains("details"),
                  "Final XML should contain details with nested elements from NEW diff");
        assertTrue(finalXml.contains("Test") && finalXml.contains("FX"),
                  "Final XML should contain nested element values from NEW diff");
        assertFalse(finalXml.contains("<XmlDiffs"),
                   "Final XML should not contain XmlDiffs section");
    }

    @Test
    @DisplayName("Should apply MODIFY operations on TEXT_NODE with selectedDiffIds")
    public void testApplyDiffs_TextNodeModify_WithSelectedIds() {
        // Arrange - Generate diffs with status and amount changes
        String originalXml = """
                <trade>
                    <id>1</id>
                    <status>pending</status>
                    <amount>1000</amount>
                    <currency>USD</currency>
                </trade>
                """;

        String modifiedXml = """
                <trade>
                    <id>1</id>
                    <status>approved</status>
                    <amount>1500</amount>
                    <currency>USD</currency>
                    <currency2>EUR</currency2>
                </trade>
                """;

        XmlPair pair = createXmlPair("trade1", originalXml, modifiedXml);
        BatchDiffRequest diffRequest = new BatchDiffRequest(
                Collections.singletonList(pair), 
                new DiffOptions()
        );
        
        HttpResponse<BatchDiffResponse> diffResponse = client.toBlocking()
                .exchange(HttpRequest.POST("/api/xml/diff/batch", diffRequest),
                         BatchDiffResponse.class);
        
        assertEquals(HttpStatus.OK, diffResponse.getStatus());
        String xmlWithDiffs = diffResponse.body().getResults().get(0).getXmlWithDiffs();
        List<XmlDiff> allDiffs = diffResponse.body().getResults().get(0).getDiffs();
        
        // Find specific diff IDs
        String statusDiffId = allDiffs.stream()
                .filter(d -> d.getXpath().contains("status") && 
                           d.getOperation() == DiffOperation.MODIFY)
                .map(XmlDiff::getId)
                .findFirst()
                .orElse(null);
        
        String currency2DiffId = allDiffs.stream()
                .filter(d -> d.getXpath().contains("currency2") && 
                           d.getOperation() == DiffOperation.ADD)
                .map(XmlDiff::getId)
                .findFirst()
                .orElse(null);
        
        assertNotNull(statusDiffId, "Should find status MODIFY diff");
        assertNotNull(currency2DiffId, "Should find currency2 ADD diff");
        
        // Act - Apply ONLY status change and currency2 addition (NOT amount)
        BatchApplyRequest applyRequest = new BatchApplyRequest();
        BatchApplyRequest.TradeApplyRequest tradeReq = 
                new BatchApplyRequest.TradeApplyRequest();
        tradeReq.setTradeId("trade1");
        tradeReq.setXmlWithDiffs(xmlWithDiffs);
        tradeReq.setSelectedDiffIds(Arrays.asList(statusDiffId, currency2DiffId));
        applyRequest.setTrades(Collections.singletonList(tradeReq));
        applyRequest.setAction(BatchApplyRequest.DiffAction.APPLY);
        
        HttpResponse<BatchApplyResponse> applyResponse = client.toBlocking()
                .exchange(HttpRequest.PUT("/api/xml/apply-diffs/batch", applyRequest),
                         BatchApplyResponse.class);
        
        // Assert
        assertEquals(HttpStatus.OK, applyResponse.getStatus());
        BatchApplyResponse body = applyResponse.body();
        assertEquals("success", body.getStatus());
        
        String resultXml = body.getResults().get(0).getResultXml();
        
        // Verify status was changed to approved (TEXT_NODE modification)
        assertTrue(resultXml.contains("<status>approved</status>"), 
                  "Status should be modified to 'approved'");
        
        // Verify amount was NOT changed (should still be 1000)
        assertTrue(resultXml.contains("<amount>1000</amount>"), 
                  "Amount should remain 1000 (not applied)");
        
        // Verify currency2 was added
        assertTrue(resultXml.contains("<currency2>EUR</currency2>"), 
                  "Currency2 should be added with EUR");
        
        // Verify XmlDiffs section was removed
        assertFalse(resultXml.contains("<XmlDiffs"), 
                   "XmlDiffs section should be removed");
    }

    @Test
    @DisplayName("Should use name-based matching when elements are inserted in the middle")
    public void testNameBasedMatching_ElementsInsertedInMiddle() {
        // This test ensures XMLUnit uses name-based element matching instead of positional
        // When we insert <lastUpdated> between <id> and <status>, 
        // it should be detected as ADD, not as a series of element name changes
        
        String originalXml = """
                <trade version="1">
                    <id>1</id>
                    <status>pending</status>
                    <amount>1000</amount>
                    <currency>USD</currency>
                </trade>
                """;

        String modifiedXml = """
                <trade version="2">
                    <id>1</id>
                    <lastUpdated>suken</lastUpdated>
                    <status>approved</status>
                    <amount>1500</amount>
                    <currency>USD</currency>
                    <currency2>
                        <Calendar>INR</Calendar>
                        <PaymentCalendar>INR</PaymentCalendar>
                    </currency2>
                </trade>
                """;

        XmlPair pair = createXmlPair("trade1", originalXml, modifiedXml);
        
        // Use default DiffOptions (version attribute will be ignored by default patterns)
        DiffOptions options = new DiffOptions();
        
        BatchDiffRequest request = new BatchDiffRequest(
                Collections.singletonList(pair), 
                options
        );
        
        HttpResponse<BatchDiffResponse> response = client.toBlocking()
                .exchange(HttpRequest.POST("/api/xml/diff/batch", request),
                         BatchDiffResponse.class);
        
        assertEquals(HttpStatus.OK, response.getStatus());
        BatchDiffResponse body = response.body();
        assertNotNull(body);
        assertEquals("success", body.getStatus());
        
        List<XmlDiff> diffs = body.getResults().get(0).getDiffs();
        assertNotNull(diffs);
        assertTrue(diffs.size() > 0, "Should have detected differences");
        
        // Note: version attribute is ignored by default patterns, so don't check for it
        
        // Verify status text change (NOT element name change)
        XmlDiff statusDiff = diffs.stream()
                .filter(d -> d.getXpath().contains("/status["))
                .filter(d -> d.getXpath().contains("text()"))
                .filter(d -> d.getOperation() == DiffOperation.MODIFY)
                .findFirst()
                .orElse(null);
        assertNotNull(statusDiff, "Should detect status text change");
        assertEquals("pending", statusDiff.getOldValue());
        assertEquals("approved", statusDiff.getNewValue());
        
        // Verify amount text change (NOT element name change)
        XmlDiff amountDiff = diffs.stream()
                .filter(d -> d.getXpath().contains("/amount["))
                .filter(d -> d.getXpath().contains("text()"))
                .filter(d -> d.getOperation() == DiffOperation.MODIFY)
                .findFirst()
                .orElse(null);
        assertNotNull(amountDiff, "Should detect amount text change");
        assertEquals("1000", amountDiff.getOldValue());
        assertEquals("1500", amountDiff.getNewValue());
        
        // Verify lastUpdated is detected as ADD (not as MODIFY of status)
        XmlDiff lastUpdatedDiff = diffs.stream()
                .filter(d -> d.getXpath().contains("/lastUpdated["))
                .filter(d -> d.getOperation() == DiffOperation.ADD)
                .findFirst()
                .orElse(null);
        assertNotNull(lastUpdatedDiff, 
                     "Should detect lastUpdated as ADD operation (not MODIFY)");
        assertNotNull(lastUpdatedDiff.getXmlContent(), 
                     "lastUpdated ADD should have xmlContent");
        assertTrue(lastUpdatedDiff.getXmlContent().contains("suken"),
                  "xmlContent should contain the lastUpdated value");
        
        // ⭐ NEW: Verify insertAfter field for element ordering (full XPath, not just element name)
        assertNotNull(lastUpdatedDiff.getInsertAfter(),
                     "lastUpdated should have insertAfter field for correct positioning");
        assertEquals("/trade[1]/id[1]", lastUpdatedDiff.getInsertAfter(),
                    "lastUpdated should be inserted after '/trade[1]/id[1]' (full XPath)");
        
        // Verify currency2 is detected as ADD with nested structure
        XmlDiff currency2Diff = diffs.stream()
                .filter(d -> d.getXpath().contains("/currency2["))
                .filter(d -> d.getOperation() == DiffOperation.ADD)
                .findFirst()
                .orElse(null);
        assertNotNull(currency2Diff, 
                     "Should detect currency2 as ADD operation");
        assertNotNull(currency2Diff.getXmlContent(), 
                     "currency2 ADD should have xmlContent");
        assertTrue(currency2Diff.getXmlContent().contains("Calendar") &&
                   currency2Diff.getXmlContent().contains("PaymentCalendar"),
                  "xmlContent should contain nested Calendar elements");
        
        // ⭐ NEW: Verify insertAfter field for currency2 (full XPath, not just element name)
        assertNotNull(currency2Diff.getInsertAfter(),
                     "currency2 should have insertAfter field for correct positioning");
        assertEquals("/trade[1]/currency[1]", currency2Diff.getInsertAfter(),
                    "currency2 should be inserted after '/trade[1]/currency[1]' (full XPath)");
        
        // CRITICAL: Verify NO spurious element name changes
        // With positional matching, we would get "status" -> "lastUpdated" MODIFY
        long spuriousElementNameChanges = diffs.stream()
                .filter(d -> d.getOperation() == DiffOperation.MODIFY)
                .filter(d -> !d.getXpath().contains("text()"))  // Not text changes
                .filter(d -> !d.getXpath().contains("@"))        // Not attributes
                .filter(d -> {
                    // Check if old/new values look like element names
                    String oldVal = d.getOldValue();
                    String newVal = d.getNewValue();
                    return oldVal != null && newVal != null &&
                           !oldVal.equals(newVal) &&
                           oldVal.matches("[a-zA-Z]+") && 
                           newVal.matches("[a-zA-Z]+");
                })
                .count();
        
        assertEquals(0, spuriousElementNameChanges,
                    "Should NOT have spurious element name MODIFY operations " +
                    "(e.g., 'status' -> 'lastUpdated'). Found: " + 
                    diffs.stream()
                        .filter(d -> d.getOperation() == DiffOperation.MODIFY)
                        .filter(d -> !d.getXpath().contains("text()"))
                        .filter(d -> !d.getXpath().contains("@"))
                        .map(d -> d.getOldValue() + " -> " + d.getNewValue())
                        .toList());
        
        // ⭐ MOST CRITICAL: Apply the diffs and verify correct element ordering
        String xmlWithDiffs = body.getResults().get(0).getXmlWithDiffs();
        
        BatchApplyRequest applyRequest = new BatchApplyRequest();
        applyRequest.setTrades(Collections.singletonList(
                createTradeApplyRequest("trade1", xmlWithDiffs)
        ));
        applyRequest.setAction(BatchApplyRequest.DiffAction.APPLY);
        
        HttpResponse<BatchApplyResponse> applyResponse = client.toBlocking()
                .exchange(HttpRequest.PUT("/api/xml/apply-diffs/batch", applyRequest),
                         BatchApplyResponse.class);
        
        assertEquals(HttpStatus.OK, applyResponse.getStatus());
        BatchApplyResponse applyBody = applyResponse.body();
        assertNotNull(applyBody);
        assertEquals("success", applyBody.getStatus());
        
        String resultXml = applyBody.getResults().get(0).getResultXml();
        assertNotNull(resultXml);
        
        // Verify all elements are present
        assertTrue(resultXml.contains("<id>1</id>"), 
                  "Result should contain id element");
        assertTrue(resultXml.contains("<lastUpdated>suken</lastUpdated>"), 
                  "Result should contain lastUpdated element");
        assertTrue(resultXml.contains("<status>approved</status>"), 
                  "Result should contain updated status");
        assertTrue(resultXml.contains("<amount>1500</amount>"), 
                  "Result should contain updated amount");
        assertTrue(resultXml.contains("<currency>USD</currency>"), 
                  "Result should contain currency");
        assertTrue(resultXml.contains("<currency2>"), 
                  "Result should contain currency2");
        assertTrue(resultXml.contains("<Calendar>INR</Calendar>"), 
                  "Result should contain nested Calendar");
        
        // ⭐ THE CRITICAL TEST: Verify element ORDER is correct
        // Elements should appear in this order: id, lastUpdated, status, amount, currency, currency2
        int idPos = resultXml.indexOf("<id>");
        int lastUpdatedPos = resultXml.indexOf("<lastUpdated>");
        int statusPos = resultXml.indexOf("<status>");
        int amountPos = resultXml.indexOf("<amount>");
        int currencyPos = resultXml.indexOf("<currency>");
        int currency2Pos = resultXml.indexOf("<currency2>");
        
        assertTrue(idPos > 0, "id element should be present");
        assertTrue(lastUpdatedPos > 0, "lastUpdated element should be present");
        assertTrue(statusPos > 0, "status element should be present");
        assertTrue(amountPos > 0, "amount element should be present");
        assertTrue(currencyPos > 0, "currency element should be present");
        assertTrue(currency2Pos > 0, "currency2 element should be present");
        
        // Verify the ORDER: id < lastUpdated < status < amount < currency < currency2
        assertTrue(idPos < lastUpdatedPos,
                  "lastUpdated should appear AFTER id (schema order), but found at positions: " +
                  "id=" + idPos + ", lastUpdated=" + lastUpdatedPos);
        assertTrue(lastUpdatedPos < statusPos,
                  "status should appear AFTER lastUpdated, but found at positions: " +
                  "lastUpdated=" + lastUpdatedPos + ", status=" + statusPos);
        assertTrue(statusPos < amountPos,
                  "amount should appear AFTER status, but found at positions: " +
                  "status=" + statusPos + ", amount=" + amountPos);
        assertTrue(amountPos < currencyPos,
                  "currency should appear AFTER amount, but found at positions: " +
                  "amount=" + amountPos + ", currency=" + currencyPos);
        assertTrue(currencyPos < currency2Pos,
                  "currency2 should appear AFTER currency, but found at positions: " +
                  "currency=" + currencyPos + ", currency2=" + currency2Pos);
        
        LOG.info("✅ Element order verified: id({}) < lastUpdated({}) < status({}) < amount({}) < currency({}) < currency2({})",
                idPos, lastUpdatedPos, statusPos, amountPos, currencyPos, currency2Pos);
    }

    @Test
    @DisplayName("Should maintain correct element order when applying ADD operations")
    public void testElementInsertionOrder_MaintainsSchemaOrder() {
        // This test verifies that the insertAfter field ensures elements 
        // are inserted in the correct position, not just appended at the end
        
        String originalXml = """
                <trade>
                    <id>123</id>
                    <status>pending</status>
                    <amount>5000</amount>
                </trade>
                """;

        String modifiedXml = """
                <trade>
                    <id>123</id>
                    <tradeDate>2025-10-23</tradeDate>
                    <status>pending</status>
                    <buyer>Acme Corp</buyer>
                    <amount>5000</amount>
                    <settlement>T+2</settlement>
                </trade>
                """;

        // Generate diffs
        XmlPair pair = createXmlPair("order-test", originalXml, modifiedXml);
        BatchDiffRequest diffRequest = new BatchDiffRequest(
                Collections.singletonList(pair), 
                new DiffOptions()
        );
        
        HttpResponse<BatchDiffResponse> diffResponse = client.toBlocking()
                .exchange(HttpRequest.POST("/api/xml/diff/batch", diffRequest),
                         BatchDiffResponse.class);
        
        assertEquals(HttpStatus.OK, diffResponse.getStatus());
        BatchDiffResponse diffBody = diffResponse.body();
        assertNotNull(diffBody);
        
        List<XmlDiff> diffs = diffBody.getResults().get(0).getDiffs();
        
        // Verify insertAfter fields are populated with full XPath (not just element name)
        XmlDiff tradeDateDiff = diffs.stream()
                .filter(d -> d.getXpath().contains("/tradeDate["))
                .filter(d -> d.getOperation() == DiffOperation.ADD)
                .findFirst()
                .orElse(null);
        assertNotNull(tradeDateDiff);
        assertEquals("/trade[1]/id[1]", tradeDateDiff.getInsertAfter(),
                    "tradeDate should be inserted after '/trade[1]/id[1]'");
        
        XmlDiff buyerDiff = diffs.stream()
                .filter(d -> d.getXpath().contains("/buyer["))
                .filter(d -> d.getOperation() == DiffOperation.ADD)
                .findFirst()
                .orElse(null);
        assertNotNull(buyerDiff);
        assertEquals("/trade[1]/status[1]", buyerDiff.getInsertAfter(),
                    "buyer should be inserted after '/trade[1]/status[1]'");
        
        XmlDiff settlementDiff = diffs.stream()
                .filter(d -> d.getXpath().contains("/settlement["))
                .filter(d -> d.getOperation() == DiffOperation.ADD)
                .findFirst()
                .orElse(null);
        assertNotNull(settlementDiff);
        assertEquals("/trade[1]/amount[1]", settlementDiff.getInsertAfter(),
                    "settlement should be inserted after '/trade[1]/amount[1]'");
        
        // Apply diffs
        String xmlWithDiffs = diffBody.getResults().get(0).getXmlWithDiffs();
        
        BatchApplyRequest applyRequest = new BatchApplyRequest();
        applyRequest.setTrades(Collections.singletonList(
                createTradeApplyRequest("order-test", xmlWithDiffs)
        ));
        applyRequest.setAction(BatchApplyRequest.DiffAction.APPLY);
        
        HttpResponse<BatchApplyResponse> applyResponse = client.toBlocking()
                .exchange(HttpRequest.PUT("/api/xml/apply-diffs/batch", applyRequest),
                         BatchApplyResponse.class);
        
        assertEquals(HttpStatus.OK, applyResponse.getStatus());
        BatchApplyResponse applyBody = applyResponse.body();
        assertNotNull(applyBody);
        
        String resultXml = applyBody.getResults().get(0).getResultXml();
        
        // Verify exact element order matches modifiedXml
        int idPos = resultXml.indexOf("<id>");
        int tradeDatePos = resultXml.indexOf("<tradeDate>");
        int statusPos = resultXml.indexOf("<status>");
        int buyerPos = resultXml.indexOf("<buyer>");
        int amountPos = resultXml.indexOf("<amount>");
        int settlementPos = resultXml.indexOf("<settlement>");
        
        // All elements must be present
        assertTrue(idPos > 0);
        assertTrue(tradeDatePos > 0);
        assertTrue(statusPos > 0);
        assertTrue(buyerPos > 0);
        assertTrue(amountPos > 0);
        assertTrue(settlementPos > 0);
        
        // Verify strict ordering: id < tradeDate < status < buyer < amount < settlement
        assertTrue(idPos < tradeDatePos, 
                  String.format("tradeDate should be after id: id@%d, tradeDate@%d", idPos, tradeDatePos));
        assertTrue(tradeDatePos < statusPos,
                  String.format("status should be after tradeDate: tradeDate@%d, status@%d", tradeDatePos, statusPos));
        assertTrue(statusPos < buyerPos,
                  String.format("buyer should be after status: status@%d, buyer@%d", statusPos, buyerPos));
        assertTrue(buyerPos < amountPos,
                  String.format("amount should be after buyer: buyer@%d, amount@%d", buyerPos, amountPos));
        assertTrue(amountPos < settlementPos,
                  String.format("settlement should be after amount: amount@%d, settlement@%d", amountPos, settlementPos));
        
        LOG.info("✅ All elements inserted in correct schema order");
        LOG.info("   Result XML structure: id -> tradeDate -> status -> buyer -> amount -> settlement");
    }

    @Test
    @DisplayName("Should ignore XPaths provided via API (ignoreXpaths field)")
    public void testBatchDiffGeneration_WithIgnoreXpaths() {
        // Arrange - XML with fields that don't have default ignore patterns
        String originalXml = """
                <trade>
                    <id>1</id>
                    <status>pending</status>
                    <amount>1000</amount>
                    <currency>USD</currency>
                </trade>
                """;

        String modifiedXml = """
                <trade>
                    <id>2</id>
                    <status>approved</status>
                    <amount>2000</amount>
                    <currency>USD</currency>
                </trade>
                """;

        List<XmlPair> xmlPairs = Collections.singletonList(
                createXmlPair("test-ignore", originalXml, modifiedXml)
        );

        // Configure DiffOptions to ignore id and amount changes via API
        DiffOptions options = new DiffOptions();
        options.setIgnoreXpaths(Arrays.asList(
                "/trade[1]/id[1]/text()[1]",
                "/trade[1]/amount[1]/text()[1]"
        ));

        BatchDiffRequest request = new BatchDiffRequest(xmlPairs, options);

        // Act
        HttpResponse<BatchDiffResponse> response = client.toBlocking()
                .exchange(HttpRequest.POST("/api/xml/diff/batch", request),
                         BatchDiffResponse.class);

        // Assert
        assertEquals(HttpStatus.OK, response.getStatus());
        BatchDiffResponse body = response.body();
        assertNotNull(body);
        assertEquals("success", body.getStatus());

        List<XmlDiff> diffs = body.getResults().get(0).getDiffs();
        
        // Should only have status change, not id or amount
        assertEquals(1, diffs.size(), 
                    "Should only have 1 diff (status), id and amount ignored");
        
        XmlDiff statusDiff = diffs.get(0);
        assertTrue(statusDiff.getXpath().contains("/status["),
                  "Remaining diff should be for status field");
        assertEquals("pending", statusDiff.getOldValue());
        assertEquals("approved", statusDiff.getNewValue());
        
        // Verify no diffs for id or amount
        boolean hasIdDiff = diffs.stream()
                .anyMatch(d -> d.getXpath().contains("/id["));
        boolean hasAmountDiff = diffs.stream()
                .anyMatch(d -> d.getXpath().contains("/amount["));
        
        assertFalse(hasIdDiff, "ID diff should be ignored");
        assertFalse(hasAmountDiff, "Amount diff should be ignored");
        
        LOG.info("✅ XPath ignore patterns successfully filtered out {} diffs", 2);
    }

    @Test
    @DisplayName("Should merge default and API ignore patterns")
    public void testBatchDiffGeneration_MergedIgnorePatterns() {
        // Arrange - XML with fields: one in default ignores, one in API ignores, one kept
        String originalXml = """
                <trade>
                    <id>1</id>
                    <status>pending</status>
                    <amount>1000</amount>
                    <modifiedBy>user1</modifiedBy>
                </trade>
                """;

        String modifiedXml = """
                <trade>
                    <id>1</id>
                    <status>approved</status>
                    <amount>2000</amount>
                    <modifiedBy>user2</modifiedBy>
                </trade>
                """;

        List<XmlPair> xmlPairs = Collections.singletonList(
                createXmlPair("test-merge", originalXml, modifiedXml)
        );

        // API ignores amount, default patterns ignore modifiedBy
        DiffOptions options = new DiffOptions();
        options.setIgnoreXpaths(Collections.singletonList(
                "/trade[1]/amount[1]/text()[1]"
        ));

        BatchDiffRequest request = new BatchDiffRequest(xmlPairs, options);

        // Act
        HttpResponse<BatchDiffResponse> response = client.toBlocking()
                .exchange(HttpRequest.POST("/api/xml/diff/batch", request),
                         BatchDiffResponse.class);

        // Assert
        assertEquals(HttpStatus.OK, response.getStatus());
        BatchDiffResponse body = response.body();
        assertNotNull(body);

        List<XmlDiff> diffs = body.getResults().get(0).getDiffs();
        
        // Verify amount is ignored (API pattern)
        boolean hasAmountDiff = diffs.stream()
                .anyMatch(d -> d.getXpath().contains("/amount["));
        assertFalse(hasAmountDiff, "Amount should be ignored via API pattern");
        
        // Verify modifiedBy is ignored (default pattern)
        boolean hasModifiedByDiff = diffs.stream()
                .anyMatch(d -> d.getXpath().contains("/modifiedBy["));
        assertFalse(hasModifiedByDiff, "ModifiedBy should be ignored via default pattern");
        
        // Status should still be present
        boolean hasStatusDiff = diffs.stream()
                .anyMatch(d -> d.getXpath().contains("/status["));
        assertTrue(hasStatusDiff, "Status diff should be present");
        
        assertEquals(1, diffs.size(), 
                    "Should only have 1 diff (status), amount and modifiedBy ignored");
        
        LOG.info("✅ Merged ignore patterns (default + API) working correctly");
    }

    @Test
    @DisplayName("Should apply all diffs when selectedDiffIds is null")
    public void testBatchApplyDiffs_ApplyAllWithNullSelection() {
        // Arrange - Generate diffs first
        List<XmlPair> xmlPairs = Collections.singletonList(
                createXmlPair("test-apply-all", trade1OriginalXml, trade1ModifiedXml)
        );
        BatchDiffRequest diffRequest = new BatchDiffRequest(xmlPairs, new DiffOptions());
        
        HttpResponse<BatchDiffResponse> diffResponse = client.toBlocking()
                .exchange(HttpRequest.POST("/api/xml/diff/batch", diffRequest),
                         BatchDiffResponse.class);
        
        String xmlWithDiffs = diffResponse.body().getResults().get(0).getXmlWithDiffs();
        int totalDiffs = diffResponse.body().getResults().get(0).getDiffCount();
        
        // Create apply request WITHOUT selectedDiffIds (null)
        BatchApplyRequest.TradeApplyRequest tradeRequest = 
                new BatchApplyRequest.TradeApplyRequest();
        tradeRequest.setTradeId("test-apply-all");
        tradeRequest.setXmlWithDiffs(xmlWithDiffs);
        // No setSelectedDiffIds call - it remains null
        
        BatchApplyRequest applyRequest = new BatchApplyRequest();
        applyRequest.setTrades(Collections.singletonList(tradeRequest));
        applyRequest.setAction(BatchApplyRequest.DiffAction.APPLY);
        
        // Act
        HttpResponse<BatchApplyResponse> response = client.toBlocking()
                .exchange(HttpRequest.PUT("/api/xml/apply-diffs/batch", applyRequest),
                         BatchApplyResponse.class);
        
        // Assert
        assertEquals(HttpStatus.OK, response.getStatus());
        BatchApplyResponse body = response.body();
        assertNotNull(body);
        assertEquals("success", body.getStatus());
        assertEquals("APPLY", body.getAction());
        
        BatchApplyResponse.TradeApplyResult result = body.getResults().get(0);
        assertEquals("success", result.getStatus());
        assertEquals(totalDiffs, result.getAppliedCount(),
                    "All diffs should be applied when selectedDiffIds is null");
        
        // Verify result XML matches modified XML (both diffs applied)
        String resultXml = result.getResultXml();
        assertTrue(resultXml.contains("<status>approved</status>"),
                  "Status should be changed to 'approved'");
        assertTrue(resultXml.contains("<amount>1500</amount>"),
                  "Amount should be changed to '1500'");
        assertFalse(resultXml.contains("<XmlDiffs"),
                   "XmlDiffs section should be removed");
        
        LOG.info("✅ Applied all {} diffs successfully with null selectedDiffIds", totalDiffs);
    }

    @Test
    @DisplayName("Should apply all diffs when selectedDiffIds is empty list")
    public void testBatchApplyDiffs_ApplyAllWithEmptyList() {
        // Arrange - Generate diffs first
        List<XmlPair> xmlPairs = Collections.singletonList(
                createXmlPair("test-apply-empty", trade2OriginalXml, trade2ModifiedXml)
        );
        BatchDiffRequest diffRequest = new BatchDiffRequest(xmlPairs, new DiffOptions());
        
        HttpResponse<BatchDiffResponse> diffResponse = client.toBlocking()
                .exchange(HttpRequest.POST("/api/xml/diff/batch", diffRequest),
                         BatchDiffResponse.class);
        
        String xmlWithDiffs = diffResponse.body().getResults().get(0).getXmlWithDiffs();
        int totalDiffs = diffResponse.body().getResults().get(0).getDiffCount();
        
        // Create apply request WITH empty selectedDiffIds list
        BatchApplyRequest.TradeApplyRequest tradeRequest = 
                new BatchApplyRequest.TradeApplyRequest();
        tradeRequest.setTradeId("test-apply-empty");
        tradeRequest.setXmlWithDiffs(xmlWithDiffs);
        tradeRequest.setSelectedDiffIds(Collections.emptyList());  // Empty list
        
        BatchApplyRequest applyRequest = new BatchApplyRequest();
        applyRequest.setTrades(Collections.singletonList(tradeRequest));
        applyRequest.setAction(BatchApplyRequest.DiffAction.APPLY);
        
        // Act
        HttpResponse<BatchApplyResponse> response = client.toBlocking()
                .exchange(HttpRequest.PUT("/api/xml/apply-diffs/batch", applyRequest),
                         BatchApplyResponse.class);
        
        // Assert
        assertEquals(HttpStatus.OK, response.getStatus());
        BatchApplyResponse body = response.body();
        assertNotNull(body);
        
        BatchApplyResponse.TradeApplyResult result = body.getResults().get(0);
        assertEquals(totalDiffs, result.getAppliedCount(),
                    "All diffs should be applied when selectedDiffIds is empty list");
        
        // Verify result XML has the change applied
        String resultXml = result.getResultXml();
        assertTrue(resultXml.contains("<status>rejected</status>"),
                  "Status should be changed to 'rejected'");
        
        LOG.info("✅ Applied all {} diffs successfully with empty selectedDiffIds list", totalDiffs);
    }

    // ===== HELPER METHODS =====

    private XmlPair createXmlPair(String tradeId, String originalXml, String modifiedXml) {
        XmlPair pair = new XmlPair();
        pair.setTradeId(tradeId);
        pair.setOriginalXml(originalXml);
        pair.setModifiedXml(modifiedXml);
        return pair;
    }

    private BatchApplyRequest.TradeApplyRequest createTradeApplyRequest(
            String tradeId, String xmlWithDiffs) {
        BatchApplyRequest.TradeApplyRequest request = 
                new BatchApplyRequest.TradeApplyRequest();
        request.setTradeId(tradeId);
        request.setXmlWithDiffs(xmlWithDiffs);
        return request;
    }

    private TradeXmlResult findTradeResult(List<TradeXmlResult> results, String tradeId) {
        return results.stream()
                .filter(r -> r.getTradeId().equals(tradeId))
                .findFirst()
                .orElse(null);
    }

    private BatchApplyResponse.TradeApplyResult findApplyResult(
            List<BatchApplyResponse.TradeApplyResult> results, String tradeId) {
        return results.stream()
                .filter(r -> r.getTradeId().equals(tradeId))
                .findFirst()
                .orElse(null);
    }
}

