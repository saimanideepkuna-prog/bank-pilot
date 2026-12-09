Feature: Loan guidance and application status
  Customers receive explainable loan guidance, can create a draft, upload
  required documents, submit it, and track status and urgency.

  Scenario: Customer follows loan guidance through urgent application tracking
    Given a registered customer
    When the customer analyzes a home-renovation need
    Then the recommendation includes a product, documents, and reasons
    When the customer creates an application from the recommendation
    Then the draft lists its required documents and cannot be submitted yet
    When the customer uploads a salary slip that needs review
    Then the document validation explains the mismatch
    When the customer submits feedback on the AI guidance for the draft
    Then AI guidance feedback is recorded
    When the customer uploads the remaining required documents and submits the application
    Then the application is submitted
    When the customer requests urgency with a past deadline
    Then the urgency request is rejected
    When the customer flags the application urgent with a future deadline
    Then urgent status and an unread alert are returned

  Scenario: Loan guidance requires a description
    Given a registered customer
    When the customer analyzes a need without a description
    Then the analysis request is rejected as invalid
