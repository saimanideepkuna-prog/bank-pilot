package com.bankpilot.booking.controller;

import com.bankpilot.booking.dto.BranchResponse;
import com.bankpilot.booking.entity.LocationType;
import com.bankpilot.booking.service.BranchService;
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
public class BranchController {

    private final BranchService branchService;

    public BranchController(BranchService branchService) {
        this.branchService = branchService;
    }

    @GetMapping("/branches")
    @Tag(name = "Branches")
    @Operation(operationId = "listBranches", summary = "Find nearby branches, ATMs or partner offices",
            security = @SecurityRequirement(name = OpenApiConfig.API_KEY_SCHEME),
            description = "Provide either pinCode, or latitude and longitude (coordinates win when both are "
                    + "given). Results within radiusKm are sorted by distance.")
    @ApiResponse(responseCode = "200", description = "Branches sorted by distance",
            content = @Content(array = @ArraySchema(schema = @Schema(implementation = BranchResponse.class))))
    @ApiResponse(responseCode = "400", description = "Invalid request",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @ApiResponse(responseCode = "401", description = "Missing or invalid API key",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    public List<BranchResponse> listBranches(@RequestParam(required = false) String pinCode,
            @RequestParam(required = false) Double latitude, @RequestParam(required = false) Double longitude,
            @RequestParam(defaultValue = "10") double radiusKm,
            @RequestParam(required = false) LocationType locationType) {
        return branchService.search(pinCode, latitude, longitude, radiusKm, locationType);
    }
}
