package com.bankpilot.booking.service;

import com.bankpilot.booking.dto.OfficerResponse;
import com.bankpilot.booking.entity.ProductCategory;
import java.util.List;

public interface OfficerService {

    /** Lists officers ordered by id; both filters are optional (null means no filter) and combine with AND. */
    List<OfficerResponse> list(ProductCategory productCategory, String branchId);
}
