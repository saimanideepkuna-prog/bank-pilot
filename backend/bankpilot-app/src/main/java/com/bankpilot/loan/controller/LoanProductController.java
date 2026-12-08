package com.bankpilot.loan.controller;

import com.bankpilot.config.OpenApiConfig;
import com.bankpilot.exception.ApiError;
import com.bankpilot.loan.dto.LoanProductResponse;
import com.bankpilot.loan.entity.LoanCategory;
import com.bankpilot.loan.service.LoanProductService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/loan-products")
public class LoanProductController {

    private final LoanProductService loanProductService;

    public LoanProductController(LoanProductService loanProductService) {
        this.loanProductService = loanProductService;
    }

    @GetMapping
    @Tag(name = "Loan Products")
    @Operation(operationId = "listLoanProducts", summary = "List loan products and policies",
            security = @SecurityRequirement(name = OpenApiConfig.API_KEY_SCHEME),
            description = "Product and policy database - eligibility, interest slabs, fees, prepayment and "
                    + "collateral.")
    @ApiResponse(responseCode = "200", description = "Loan products",
            content = @Content(array = @ArraySchema(schema = @Schema(implementation = LoanProductResponse.class))))
    @ApiResponse(responseCode = "401", description = "Missing or invalid API key",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    public List<LoanProductResponse> listLoanProducts(@RequestParam(required = false) LoanCategory category) {
        return loanProductService.listProducts(category);
    }
}
