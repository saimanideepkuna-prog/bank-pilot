package com.bankpilot.booking.controller;

import com.bankpilot.booking.dto.OfficerResponse;
import com.bankpilot.booking.entity.ProductCategory;
import com.bankpilot.booking.service.OfficerService;
import com.bankpilot.config.OpenApiConfig;
import com.bankpilot.exception.ApiError;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class OfficerController {

    private final OfficerService officerService;

    public OfficerController(OfficerService officerService) {
        this.officerService = officerService;
    }

    @GetMapping("/officers")
    @Tag(name = "Officers")
    @Operation(operationId = "listOfficers", summary = "List relationship managers and loan officers",
            security = @SecurityRequirement(name = OpenApiConfig.API_KEY_SCHEME),
            description = "Filter by product category and/or branch. Includes contact details and available "
                    + "slots (future, not yet booked).")
    @ApiResponse(responseCode = "200", description = "Matching officers",
            content = @Content(array = @ArraySchema(schema = @Schema(implementation = OfficerResponse.class))))
    @ApiResponse(responseCode = "400", description = "Invalid query parameter",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "401", description = "Missing or invalid API key",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    public List<OfficerResponse> listOfficers(@RequestParam(required = false) ProductCategory productCategory,
            @RequestParam(required = false) String branchId) {
        return officerService.list(productCategory, branchId);
    }
}
