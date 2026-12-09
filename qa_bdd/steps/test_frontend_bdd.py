from __future__ import annotations

import uuid
from typing import Any

from pytest_bdd import given, scenarios, then, when
from selenium.webdriver.common.by import By
from selenium.webdriver.support import expected_conditions as conditions
from selenium.webdriver.support.ui import WebDriverWait

scenarios("../features/frontend_signup.feature")


@given("the BankPilot web application is open")
def bankpilot_web_application_is_open(browser: Any) -> None:
    assert browser.find_element(By.ID, "login-title").is_displayed()


@when("the customer opens the signup form")
def customer_opens_signup_form(browser: Any) -> None:
    browser.find_element(By.LINK_TEXT, "Create an account").click()


@then("the signup form is displayed")
def signup_form_is_displayed(browser: Any) -> None:
    WebDriverWait(browser, 10).until(
        conditions.visibility_of_element_located((By.ID, "signup-title"))
    )


@when("the customer submits the empty signup form")
def submit_empty_signup_form(browser: Any) -> None:
    browser.find_element(By.CSS_SELECTOR, "form button[type='submit']").click()


@then("required signup fields are marked")
def required_signup_fields_are_marked(browser: Any) -> None:
    assert browser.find_element(By.ID, "name-error").is_displayed()
    assert browser.find_element(By.ID, "email-error").is_displayed()
    assert browser.find_element(By.ID, "phone-error").is_displayed()
    assert browser.find_element(By.ID, "username-error").is_displayed()
    assert browser.find_element(By.ID, "password-error").is_displayed()


@when("the customer signs up as a small business")
def customer_signs_up_as_small_business(
    browser: Any, scenario_state: dict[str, Any]
) -> None:
    unique_id = uuid.uuid4().hex
    scenario_state["browser_credentials"] = {
        "username": f"ui-{unique_id}",
        "password": "BankPilot@123",
    }
    browser.find_element(By.ID, "profile-business").click()
    browser.find_element(By.ID, "name").send_keys("BDD Browser Customer")
    browser.find_element(By.ID, "email").send_keys(f"ui-{unique_id}@example.com")
    browser.find_element(By.ID, "phone").send_keys("+919876543210")
    browser.find_element(By.ID, "username").send_keys(
        scenario_state["browser_credentials"]["username"]
    )
    browser.find_element(By.ID, "password").send_keys(
        scenario_state["browser_credentials"]["password"]
    )
    browser.find_element(By.CSS_SELECTOR, "form button[type='submit']").click()
    WebDriverWait(browser, 10).until(
        conditions.visibility_of_element_located((By.ID, "mfa-code"))
    )


@then("the demo verification form is displayed")
def demo_verification_form_is_displayed(browser: Any) -> None:
    assert browser.find_element(By.ID, "mfa-code").is_displayed()
    code = browser.find_element(By.CSS_SELECTOR, ".mfa-step .alert strong").text.strip()
    assert len(code) == 6 and code.isdigit()


@when("the customer enters the displayed verification code")
def customer_enters_demo_verification_code(browser: Any) -> None:
    code = browser.find_element(By.CSS_SELECTOR, ".mfa-step .alert strong").text.strip()
    browser.find_element(By.ID, "mfa-code").send_keys(code)
    browser.find_element(By.CSS_SELECTOR, ".mfa-step button[type='submit']").click()


@then("the small-business profile is shown on the home page")
def small_business_profile_is_shown(browser: Any) -> None:
    WebDriverWait(browser, 10).until(conditions.url_contains("/home"))
    assert (
        "Profile type: Small business" in browser.find_element(By.TAG_NAME, "body").text
    )


@when("the customer signs out")
def customer_signs_out(browser: Any) -> None:
    browser.find_element(By.XPATH, "//button[normalize-space()='Sign out']").click()


@then("the sign-in page is displayed")
def sign_in_page_is_displayed(browser: Any) -> None:
    WebDriverWait(browser, 10).until(conditions.url_contains("/login"))
    assert browser.find_element(By.ID, "login-title").is_displayed()


@when("the customer signs in with the new account")
def customer_signs_in_with_new_account(
    browser: Any, scenario_state: dict[str, Any]
) -> None:
    credentials = scenario_state["browser_credentials"]
    browser.find_element(By.ID, "username").send_keys(credentials["username"])
    browser.find_element(By.ID, "password").send_keys(credentials["password"])
    browser.find_element(By.CSS_SELECTOR, "form button[type='submit']").click()
    WebDriverWait(browser, 10).until(
        conditions.visibility_of_element_located((By.ID, "mfa-code"))
    )


@then("the signed-in home page is displayed")
def signed_in_home_page_is_displayed(browser: Any) -> None:
    WebDriverWait(browser, 10).until(conditions.url_contains("/home"))
    assert browser.find_element(By.XPATH, "//h1[contains(., 'Welcome')]").is_displayed()
