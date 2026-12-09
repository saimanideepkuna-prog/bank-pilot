@frontend
Feature: Customer signup and demo verification in the web app
  The Angular UI lets a customer choose a profile type, complete signup and
  demo MFA, and access the signed-in home page.

  Scenario: Customer signs up, verifies, signs in, and signs out
    Given the BankPilot web application is open
    When the customer opens the signup form
    Then the signup form is displayed
    When the customer submits the empty signup form
    Then required signup fields are marked
    When the customer signs up as a small business
    Then the demo verification form is displayed
    When the customer enters the displayed verification code
    Then the small-business profile is shown on the home page
    When the customer signs out
    Then the sign-in page is displayed
    When the customer signs in with the new account
    Then the demo verification form is displayed
    When the customer enters the displayed verification code
    Then the signed-in home page is displayed
