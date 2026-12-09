Feature: Customer account and profile access
  Customers can register, use their API key to retrieve profile data, and
  create additional customer profiles. Protected profile data requires a key.

  Scenario: Customer registers and retrieves their profile
    When a customer signs up
    Then a customer API key and profile are issued
    When the customer retrieves their profile
    Then the profile details are returned

  Scenario: Customer creates a small-business profile and links an account
    Given a registered customer
    When the customer creates an additional small-business profile
    Then the additional profile is a small business
    When the customer links an existing account to the additional profile
    Then the linked account is returned for the additional profile

  Scenario: Customer creates a joint profile
    Given a registered customer
    When the customer creates an additional joint profile
    Then the additional profile is a joint account

  Scenario: Incorrect credentials cannot create a session
    Given a registered customer
    When the customer logs in with an incorrect password
    Then login is rejected with invalid credentials

  Scenario: A profile cannot be retrieved without an API key
    Given a registered customer
    When the customer requests their profile without an API key
    Then profile access is rejected as unauthorized
