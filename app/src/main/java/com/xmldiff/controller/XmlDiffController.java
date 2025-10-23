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
package com.xmldiff.controller;

import com.xmldiff.model.BatchApplyRequest;
import com.xmldiff.model.BatchApplyResponse;
import com.xmldiff.model.BatchDiffRequest;
import com.xmldiff.model.BatchDiffResponse;
import com.xmldiff.service.XmlDiffService;
import io.micronaut.http.HttpResponse;
import io.micronaut.http.MediaType;
import io.micronaut.http.annotation.Body;
import io.micronaut.http.annotation.Consumes;
import io.micronaut.http.annotation.Controller;
import io.micronaut.http.annotation.Get;
import io.micronaut.http.annotation.Post;
import io.micronaut.http.annotation.Produces;
import io.micronaut.http.annotation.Put;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;

/**
 * REST Controller for XML Diff operations.
 * Supports both single and batch processing.
 * 
 * Endpoints:
 * - POST /api/xml/diff/batch - Generate XML diffs for multiple trades
 * - PUT /api/xml/apply-diffs/batch - Apply/reject diffs for multiple trades
 * - GET /api/xml/health - Health check
 */
@Controller("/api/xml")
@Tag(name = "XML Diff Service", description = "Batch processing API for XML diff generation and application")
public class XmlDiffController {

    private static final Logger LOG = LoggerFactory.getLogger(XmlDiffController.class);
    private final XmlDiffService xmlDiffService;

    public XmlDiffController(XmlDiffService xmlDiffService) {
        this.xmlDiffService = xmlDiffService;
    }

    /**
     * Generate XML diffs for multiple trades (BATCH).
     * 
     * POST /api/xml/diff/batch
     * Content-Type: application/json
     * 
     * Request body: BatchDiffRequest
     * Response: BatchDiffResponse
     */
    @Post("/diff/batch")
    @Produces(MediaType.APPLICATION_JSON)
    @Consumes(MediaType.APPLICATION_JSON)
    @Operation(
        summary = "Generate XML diffs for multiple trades",
        description = "Compares original and modified XML for multiple trades and generates detailed diff information. " +
                     "Supports both two-way and three-way diffs with conflict detection. " +
                     "Returns XML with embedded <XmlDiffs> section containing all changes.\n\n" +
                     "**XPath Ignore Patterns:**\n" +
                     "- Default patterns loaded from xpath-ignore-patterns.txt (e.g., version attributes, timestamps)\n" +
                     "- Override/extend via DiffOptions.ignoreXpaths field (List<String>)\n" +
                     "- Patterns are merged (union of default + API patterns)\n" +
                     "- Example: ignoreXpaths: [\"/trade[1]/@version\", \"//lastModified[1]/text()\"]\n\n" +
                     "**Example Request:**\n" +
                     "```json\n" +
                     "{\n" +
                     "  \"xmlPairs\": [{\"tradeId\": \"T1\", \"originalXml\": \"...\", \"modifiedXml\": \"...\"}],\n" +
                     "  \"options\": {\n" +
                     "    \"ignoreWhitespace\": true,\n" +
                     "    \"ignoreXpaths\": [\"/trade[1]/@version\"]\n" +
                     "  }\n" +
                     "}\n" +
                     "```",
        responses = {
            @ApiResponse(
                responseCode = "200",
                description = "Diffs generated successfully",
                content = @Content(schema = @Schema(implementation = BatchDiffResponse.class))
            ),
            @ApiResponse(
                responseCode = "400",
                description = "Invalid request (validation errors or malformed XML)"
            ),
            @ApiResponse(
                responseCode = "500",
                description = "Internal server error"
            )
        }
    )
    public HttpResponse<BatchDiffResponse> generateDiffBatch(
            @Valid @Body BatchDiffRequest request) {
        
        LOG.info("Received batch generateDiff request for {} trades", 
                 request.getXmlPairs().size());

        try {
            BatchDiffResponse response = xmlDiffService.generateDiffBatch(
                    request.getXmlPairs(),
                    request.getOptions()
            );

            LOG.info("Batch diff completed: {} successful, {} failed out of {} trades",
                     response.getSuccessfulTrades(), 
                     response.getFailedTrades(),
                     response.getTotalTrades());

            return HttpResponse.ok(response);
        } catch (Exception e) {
            LOG.error("Error generating batch diff", e);
            throw e;
        }
    }

    /**
     * Apply or reject diffs for multiple trades (BATCH).
     * 
     * PUT /api/xml/apply-diffs/batch
     * Content-Type: application/json
     * 
     * Request body: BatchApplyRequest
     * Response: BatchApplyResponse
     */
    @Put("/apply-diffs/batch")
    @Produces(MediaType.APPLICATION_JSON)
    @Consumes(MediaType.APPLICATION_JSON)
    @Operation(
        summary = "Apply or reject XML diffs for multiple trades",
        description = "Processes XML documents with embedded <XmlDiffs> sections. " +
                     "Can either APPLY the changes (modifying the XML) or REJECT them (keeping original values). " +
                     "Returns clean XML without the <XmlDiffs> section.\n\n" +
                     "**Apply All Diffs:**\n" +
                     "- To apply ALL diffs for a trade, omit the 'selectedDiffIds' field or set to null/empty\n" +
                     "- To apply specific diffs only, provide a list of diff IDs\n\n" +
                     "**Example - Apply All Diffs:**\n" +
                     "```json\n" +
                     "{\n" +
                     "  \"action\": \"APPLY\",\n" +
                     "  \"trades\": [\n" +
                     "    {\n" +
                     "      \"tradeId\": \"T1\",\n" +
                     "      \"xmlWithDiffs\": \"...\"\n" +
                     "      // No selectedDiffIds = apply ALL diffs\n" +
                     "    }\n" +
                     "  ]\n" +
                     "}\n" +
                     "```\n\n" +
                     "**Example - Apply Specific Diffs:**\n" +
                     "```json\n" +
                     "{\n" +
                     "  \"action\": \"APPLY\",\n" +
                     "  \"trades\": [\n" +
                     "    {\n" +
                     "      \"tradeId\": \"T1\",\n" +
                     "      \"xmlWithDiffs\": \"...\",\n" +
                     "      \"selectedDiffIds\": [\"diff-uuid-1\", \"diff-uuid-2\"]\n" +
                     "    }\n" +
                     "  ]\n" +
                     "}\n" +
                     "```",
        responses = {
            @ApiResponse(
                responseCode = "200",
                description = "Diffs applied/rejected successfully",
                content = @Content(schema = @Schema(implementation = BatchApplyResponse.class))
            ),
            @ApiResponse(
                responseCode = "400",
                description = "Invalid request (validation errors or malformed XML)"
            ),
            @ApiResponse(
                responseCode = "500",
                description = "Internal server error"
            )
        }
    )
    public HttpResponse<BatchApplyResponse> applyDiffsBatch(
            @Valid @Body BatchApplyRequest request) {
        
        LOG.info("Received batch applyDiffs request with action: {} for {} trades",
                 request.getAction(), request.getTrades().size());

        try {
            BatchApplyResponse response = xmlDiffService.applyDiffsBatch(
                    request.getTrades(),
                    request.getAction()
            );

            LOG.info("Batch apply completed: {} successful, {} failed out of {} trades",
                     response.getSuccessfulTrades(),
                     response.getFailedTrades(),
                     response.getTotalTrades());

            return HttpResponse.ok(response);
        } catch (Exception e) {
            LOG.error("Error applying/rejecting batch diffs", e);
            throw e;
        }
    }

    /**
     * Health check endpoint.
     * 
     * GET /api/xml/health
     */
    @Get("/health")
    @Produces(MediaType.APPLICATION_JSON)
    @Operation(
        summary = "Health check",
        description = "Returns the health status of the XML Diff Service",
        responses = {
            @ApiResponse(
                responseCode = "200",
                description = "Service is healthy and running"
            )
        }
    )
    public HttpResponse<Map<String, String>> health() {
        return HttpResponse.ok(Map.of(
                "status", "UP",
                "service", "XML Diff Service (Batch Enabled)",
                "version", "1.0.0"
        ));
    }
}

