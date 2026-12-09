Feature: Officer consultation booking and feedback
  Customers can find nearby branches, discover product-specialized officers,
  book an available consultation slot, and submit feedback.

  Scenario: Customer finds a home-loan officer and books a video consultation
    Given a registered customer
    When the customer searches for branches near postal code "560001"
    Then nearby branches are returned with the closest branch first
    When the customer searches for home-loan officers at branch "BR-001"
    Then a home-loan specialist and available slots are returned
    When the customer books the first available video slot
    Then the booking is confirmed with a meeting link and the slot is consumed
    When the customer attempts to book that slot again
    Then the second booking is rejected because the slot is unavailable
    When the customer submits a five-star consultation rating
    Then consultation feedback is recorded
    When the customer submits an out-of-range consultation rating
    Then the feedback request is rejected as invalid

  Scenario: Customer books an in-person branch consultation
    Given a registered customer
    When the customer searches for home-loan officers at branch "BR-001"
    Then a home-loan specialist and available slots are returned
    When the customer books the first available branch-visit slot
    Then the branch visit is confirmed without a video meeting link
