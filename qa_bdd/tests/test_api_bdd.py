from __future__ import annotations

from datetime import date, timedelta
from typing import Any
from uuid import uuid4

from conftest import ApiClient
from pytest_bdd import given, parsers, scenarios, then, when

scenarios("../features/account_access.feature")
scenarios("../features/loan_guidance_and_status.feature")
scenarios("../features/officer_consultation.feature")


@when("a customer signs up")
def customer_signs_up(
    customer_factory: Any,
    scenario_state: dict[str, Any],
) -> None:
    scenario_state["customer"] = customer_factory()


@then("a customer API key and profile are issued")
def customer_key_and_profile_are_issued(scenario_state: dict[str, Any]) -> None:
    customer = scenario_state["customer"]
    assert customer["api_key"]
    assert customer["profile_id"]


@when("the customer retrieves their profile")
def retrieve_customer_profile(
    api_client: ApiClient, scenario_state: dict[str, Any]
) -> None:
    customer = scenario_state["customer"]
    response = api_client.request(
        "GET",
        f"/profiles/{customer['profile_id']}",
        api_key=customer["api_key"],
    )
    scenario_state["profile_response"] = response


@then("the profile details are returned")
def profile_details_are_returned(scenario_state: dict[str, Any]) -> None:
    response = scenario_state["profile_response"]
    assert response.status_code == 200, response.text
    profile = response.json()
    assert profile["profileId"] == scenario_state["customer"]["profile_id"]
    assert profile["name"] == "BDD Customer"
    assert profile["profileType"] == "INDIVIDUAL"
    assert profile["tier"] == "STANDARD"


@given("a registered customer")
def registered_customer(
    customer_factory: Any,
    scenario_state: dict[str, Any],
) -> None:
    scenario_state["customer"] = customer_factory()


@when("the customer creates an additional small-business profile")
def create_small_business_profile(
    api_client: ApiClient, scenario_state: dict[str, Any]
) -> None:
    customer = scenario_state["customer"]
    response = api_client.request(
        "POST",
        "/profiles",
        api_key=customer["api_key"],
        json={
            "profileType": "SMALL_BUSINESS",
            "name": "BDD Test Company",
            "email": f"company-{uuid4().hex}@example.com",
            "phone": "+919876543211",
        },
    )
    scenario_state["additional_profile_response"] = response


@then("the additional profile is a small business")
def additional_profile_is_small_business(scenario_state: dict[str, Any]) -> None:
    response = scenario_state["additional_profile_response"]
    assert response.status_code == 201, response.text
    assert response.json()["profileType"] == "SMALL_BUSINESS"
    assert response.json()["name"] == "BDD Test Company"
    scenario_state["additional_profile"] = response.json()


@when("the customer creates an additional joint profile")
def create_joint_profile(api_client: ApiClient, scenario_state: dict[str, Any]) -> None:
    customer = scenario_state["customer"]
    response = api_client.request(
        "POST",
        "/profiles",
        api_key=customer["api_key"],
        json={
            "profileType": "JOINT",
            "name": "BDD Joint Profile",
            "email": f"joint-{uuid4().hex}@example.com",
            "phone": "+919876543212",
        },
    )
    scenario_state["joint_profile_response"] = response


@then("the additional profile is a joint account")
def additional_profile_is_joint(scenario_state: dict[str, Any]) -> None:
    response = scenario_state["joint_profile_response"]
    assert response.status_code == 201, response.text
    assert response.json()["profileType"] == "JOINT"


@when("the customer links an existing account to the additional profile")
def link_existing_account(
    api_client: ApiClient, scenario_state: dict[str, Any]
) -> None:
    customer = scenario_state["customer"]
    profile_id = scenario_state["additional_profile"]["profileId"]
    scenario_state["linked_account_response"] = api_client.request(
        "POST",
        f"/profiles/{profile_id}/linked-products",
        api_key=customer["api_key"],
        json={"productType": "ACCOUNT", "productNumber": "ACCT-BDD-0001"},
    )


@then("the linked account is returned for the additional profile")
def linked_account_is_returned(
    api_client: ApiClient, scenario_state: dict[str, Any]
) -> None:
    customer = scenario_state["customer"]
    profile_id = scenario_state["additional_profile"]["profileId"]
    response = scenario_state["linked_account_response"]
    assert response.status_code == 201, response.text
    assert response.json()["productType"] == "ACCOUNT"
    assert response.json()["productNumber"] == "ACCT-BDD-0001"

    listed = api_client.request(
        "GET",
        f"/profiles/{profile_id}/linked-products",
        api_key=customer["api_key"],
        params={"productType": "ACCOUNT"},
    )
    assert listed.status_code == 200, listed.text
    assert any(product["productNumber"] == "ACCT-BDD-0001" for product in listed.json())


@when("the customer logs in with an incorrect password")
def customer_logs_in_with_wrong_password(
    api_client: ApiClient,
    scenario_state: dict[str, Any],
) -> None:
    customer = scenario_state["customer"]
    response = api_client.request(
        "POST",
        "/auth/login",
        json={"username": customer["username"], "password": "NotThePassword@123"},
    )
    scenario_state["login_response"] = response


@then("login is rejected with invalid credentials")
def login_is_rejected(scenario_state: dict[str, Any]) -> None:
    response = scenario_state["login_response"]
    assert response.status_code == 401, response.text
    assert response.json()["code"] == "INVALID_CREDENTIALS"


@when("the customer requests their profile without an API key")
def request_profile_without_key(
    api_client: ApiClient, scenario_state: dict[str, Any]
) -> None:
    profile_id = scenario_state["customer"]["profile_id"]
    scenario_state["unauthorized_response"] = api_client.request(
        "GET", f"/profiles/{profile_id}"
    )


@then("profile access is rejected as unauthorized")
def profile_access_is_unauthorized(scenario_state: dict[str, Any]) -> None:
    response = scenario_state["unauthorized_response"]
    assert response.status_code == 401, response.text
    assert response.json()["code"] == "UNAUTHORIZED"


@when("the customer analyzes a home-renovation need")
def analyze_home_renovation(
    api_client: ApiClient, scenario_state: dict[str, Any]
) -> None:
    customer = scenario_state["customer"]
    response = api_client.request(
        "POST",
        "/loan-needs/analyze",
        api_key=customer["api_key"],
        json={
            "profileId": customer["profile_id"],
            "description": "I need funds for a home renovation",
            "monthlyIncome": 85000,
            "requestedAmount": 800000,
        },
    )
    scenario_state["analysis_response"] = response


@then("the recommendation includes a product, documents, and reasons")
def recommendation_is_explained(scenario_state: dict[str, Any]) -> None:
    response = scenario_state["analysis_response"]
    assert response.status_code == 200, response.text
    analysis = response.json()
    assert analysis["suggestedCategory"] == "PERSONAL"
    assert analysis["suggestedProduct"]["productId"] == "PL-001"
    assert analysis["requiredDocuments"] == [
        "ID_PROOF",
        "ADDRESS_PROOF",
        "SALARY_SLIP",
        "BANK_STATEMENT",
    ]
    assert analysis["eligibility"] == "LIKELY_ELIGIBLE"
    assert analysis["estimatedOffer"]["amount"] == 800000
    assert analysis["reasons"]
    scenario_state["analysis"] = analysis


@when("the customer creates an application from the recommendation")
def create_application_from_recommendation(
    api_client: ApiClient,
    scenario_state: dict[str, Any],
) -> None:
    customer = scenario_state["customer"]
    analysis = scenario_state["analysis"]
    response = api_client.request(
        "POST",
        "/loan-applications",
        api_key=customer["api_key"],
        json={
            "profileId": customer["profile_id"],
            "productId": analysis["suggestedProduct"]["productId"],
            "requestedAmount": 800000,
            "tenureMonths": 36,
            "purpose": "Home renovation",
        },
    )
    scenario_state["application_response"] = response


@then("the draft lists its required documents and cannot be submitted yet")
def draft_requires_documents(
    api_client: ApiClient, scenario_state: dict[str, Any]
) -> None:
    response = scenario_state["application_response"]
    assert response.status_code == 201, response.text
    application = response.json()
    assert application["status"] == "DRAFT"
    assert (
        application["requiredDocuments"]
        == scenario_state["analysis"]["requiredDocuments"]
    )
    scenario_state["application"] = application

    customer = scenario_state["customer"]
    application_id = application["applicationId"]
    status_response = api_client.request(
        "GET",
        f"/loan-applications/{application_id}/status",
        api_key=customer["api_key"],
    )
    assert status_response.status_code == 200, status_response.text
    status_data = status_response.json()
    assert status_data["status"] == "DRAFT"
    assert status_data["pendingItems"] == [
        f"Upload {document}" for document in application["requiredDocuments"]
    ]

    submit_response = api_client.request(
        "POST",
        f"/loan-applications/{application_id}/submit",
        api_key=customer["api_key"],
    )
    assert submit_response.status_code == 409, submit_response.text
    assert submit_response.json()["code"] == "DOCUMENTS_MISSING"


@when("the customer uploads a salary slip that needs review")
def upload_salary_slip_for_review(
    api_client: ApiClient,
    scenario_state: dict[str, Any],
) -> None:
    customer = scenario_state["customer"]
    application_id = scenario_state["application"]["applicationId"]
    scenario_state["salary_slip_response"] = api_client.request(
        "POST",
        f"/loan-applications/{application_id}/documents",
        api_key=customer["api_key"],
        data={"documentType": "SALARY_SLIP"},
        files={
            "file": (
                "salary-mismatch.pdf",
                b"pytest-bdd salary slip fixture",
                "application/pdf",
            )
        },
    )


@then("the document validation explains the mismatch")
def salary_slip_mismatch_is_explained(
    api_client: ApiClient,
    scenario_state: dict[str, Any],
) -> None:
    upload_response = scenario_state["salary_slip_response"]
    assert upload_response.status_code == 201, upload_response.text
    assert upload_response.json()["documentType"] == "SALARY_SLIP"

    customer = scenario_state["customer"]
    application_id = scenario_state["application"]["applicationId"]
    status_response = api_client.request(
        "GET",
        f"/loan-applications/{application_id}/status",
        api_key=customer["api_key"],
    )
    assert status_response.status_code == 200, status_response.text
    salary_slip = next(
        item
        for item in status_response.json()["documents"]
        if item["documentType"] == "SALARY_SLIP"
    )
    assert salary_slip["validationStatus"] == "NEEDS_REVIEW"
    assert any("does not match" in issue for issue in salary_slip["issues"])


@when("the customer submits feedback on the AI guidance for the draft")
def submit_ai_guidance_feedback(
    api_client: ApiClient,
    scenario_state: dict[str, Any],
) -> None:
    customer = scenario_state["customer"]
    scenario_state["ai_feedback_response"] = api_client.request(
        "POST",
        "/feedback",
        api_key=customer["api_key"],
        json={
            "profileId": customer["profile_id"],
            "targetType": "AI_GUIDANCE",
            "targetId": scenario_state["application"]["applicationId"],
            "rating": 4,
            "comment": "The product explanation was useful",
        },
    )


@then("AI guidance feedback is recorded")
def ai_guidance_feedback_is_recorded(scenario_state: dict[str, Any]) -> None:
    response = scenario_state["ai_feedback_response"]
    assert response.status_code == 201, response.text
    assert response.json()["targetType"] == "AI_GUIDANCE"
    assert response.json()["rating"] == 4


@when(
    "the customer uploads the remaining required documents and submits the application"
)
def upload_remaining_documents_and_submit(
    api_client: ApiClient,
    scenario_state: dict[str, Any],
) -> None:
    customer = scenario_state["customer"]
    application_id = scenario_state["application"]["applicationId"]
    for document_type in scenario_state["application"]["requiredDocuments"]:
        if document_type == "SALARY_SLIP":
            continue
        response = api_client.request(
            "POST",
            f"/loan-applications/{application_id}/documents",
            api_key=customer["api_key"],
            data={"documentType": document_type},
            files={
                "file": (
                    f"{document_type.lower()}.pdf",
                    b"pytest-bdd document fixture",
                    "application/pdf",
                )
            },
        )
        assert response.status_code == 201, response.text
        assert response.json()["documentType"] == document_type

    scenario_state["submit_response"] = api_client.request(
        "POST",
        f"/loan-applications/{application_id}/submit",
        api_key=customer["api_key"],
    )


@then("the application is submitted")
def application_is_submitted(
    api_client: ApiClient,
    scenario_state: dict[str, Any],
) -> None:
    response = scenario_state["submit_response"]
    assert response.status_code == 200, response.text
    assert response.json()["status"] == "SUBMITTED"
    customer = scenario_state["customer"]
    notifications = api_client.request(
        "GET",
        f"/profiles/{customer['profile_id']}/notifications",
        api_key=customer["api_key"],
        params={"type": "STATUS_UPDATE", "unreadOnly": "true"},
    )
    assert notifications.status_code == 200, notifications.text
    assert any(
        item["applicationId"] == scenario_state["application"]["applicationId"]
        for item in notifications.json()
    )


@when("the customer requests urgency with a past deadline")
def request_urgency_with_past_deadline(
    api_client: ApiClient, scenario_state: dict[str, Any]
) -> None:
    customer = scenario_state["customer"]
    application_id = scenario_state["application"]["applicationId"]
    scenario_state["past_deadline_response"] = api_client.request(
        "PUT",
        f"/loan-applications/{application_id}/priority",
        api_key=customer["api_key"],
        json={
            "priority": "URGENT",
            "deadline": (date.today() - timedelta(days=1)).isoformat(),
        },
    )


@then("the urgency request is rejected")
def past_deadline_is_rejected(scenario_state: dict[str, Any]) -> None:
    response = scenario_state["past_deadline_response"]
    assert response.status_code == 400, response.text
    assert response.json()["code"] == "BAD_REQUEST"
    assert response.json()["message"] == "deadline must be a future date"


@when("the customer flags the application urgent with a future deadline")
def flag_application_urgent(
    api_client: ApiClient, scenario_state: dict[str, Any]
) -> None:
    customer = scenario_state["customer"]
    application_id = scenario_state["application"]["applicationId"]
    deadline = (date.today() + timedelta(days=5)).isoformat()
    scenario_state["priority_response"] = api_client.request(
        "PUT",
        f"/loan-applications/{application_id}/priority",
        api_key=customer["api_key"],
        json={
            "priority": "URGENT",
            "reason": "Time-sensitive need",
            "deadline": deadline,
        },
    )


@then("urgent status and an unread alert are returned")
def urgent_status_and_alert_returned(
    api_client: ApiClient, scenario_state: dict[str, Any]
) -> None:
    response = scenario_state["priority_response"]
    assert response.status_code == 200, response.text
    assert response.json()["priority"] == "URGENT"
    assert response.json()["deadline"]

    customer = scenario_state["customer"]
    application_id = scenario_state["application"]["applicationId"]
    status_response = api_client.request(
        "GET",
        f"/loan-applications/{application_id}/status",
        api_key=customer["api_key"],
    )
    assert status_response.status_code == 200, status_response.text
    assert status_response.json()["priority"] == "URGENT"

    notifications_response = api_client.request(
        "GET",
        f"/profiles/{customer['profile_id']}/notifications",
        api_key=customer["api_key"],
        params={"type": "URGENT_ALERT", "unreadOnly": "true"},
    )
    assert notifications_response.status_code == 200, notifications_response.text
    notifications = notifications_response.json()
    assert any(item["applicationId"] == application_id for item in notifications)


@when("the customer analyzes a need without a description")
def analyze_need_without_description(
    api_client: ApiClient, scenario_state: dict[str, Any]
) -> None:
    customer = scenario_state["customer"]
    scenario_state["invalid_analysis_response"] = api_client.request(
        "POST",
        "/loan-needs/analyze",
        api_key=customer["api_key"],
        json={"profileId": customer["profile_id"], "description": " "},
    )


@then("the analysis request is rejected as invalid")
def invalid_analysis_is_rejected(scenario_state: dict[str, Any]) -> None:
    response = scenario_state["invalid_analysis_response"]
    assert response.status_code == 400, response.text
    assert response.json()["code"] == "BAD_REQUEST"


@when(
    parsers.parse('the customer searches for branches near postal code "{postal_code}"')
)
def search_nearby_branches(
    api_client: ApiClient,
    scenario_state: dict[str, Any],
    postal_code: str,
) -> None:
    customer = scenario_state["customer"]
    scenario_state["branches_response"] = api_client.request(
        "GET",
        "/branches",
        api_key=customer["api_key"],
        params={"pinCode": postal_code},
    )


@then("nearby branches are returned with the closest branch first")
def nearby_branches_are_sorted(scenario_state: dict[str, Any]) -> None:
    response = scenario_state["branches_response"]
    assert response.status_code == 200, response.text
    branches = response.json()
    assert branches
    assert branches[0]["branchId"] == "BR-001"
    assert branches[0]["distanceKm"] == 0
    distances = [branch["distanceKm"] for branch in branches]
    assert distances == sorted(distances)


@when(
    parsers.parse(
        'the customer searches for home-loan officers at branch "{branch_id}"'
    )
)
def search_home_loan_officers(
    api_client: ApiClient,
    scenario_state: dict[str, Any],
    branch_id: str,
) -> None:
    customer = scenario_state["customer"]
    response = api_client.request(
        "GET",
        "/officers",
        api_key=customer["api_key"],
        params={"productCategory": "HOME", "branchId": branch_id},
    )
    scenario_state["officers_response"] = response


@then("a home-loan specialist and available slots are returned")
def home_loan_specialist_is_available(scenario_state: dict[str, Any]) -> None:
    response = scenario_state["officers_response"]
    assert response.status_code == 200, response.text
    officers = response.json()
    assert any(
        "HOME" in officer["specializations"] and officer["availableSlots"]
        for officer in officers
    )
    scenario_state["officer"] = next(
        officer
        for officer in officers
        if "HOME" in officer["specializations"] and officer["availableSlots"]
    )


@when("the customer books the first available video slot")
def book_first_available_slot(
    api_client: ApiClient, scenario_state: dict[str, Any]
) -> None:
    customer = scenario_state["customer"]
    officer = scenario_state["officer"]
    slot_start = officer["availableSlots"][0]
    scenario_state["booking_payload"] = {
        "profileId": customer["profile_id"],
        "officerId": officer["officerId"],
        "mode": "VIDEO",
        "slotStart": slot_start,
        "topic": "Home loan consultation",
    }
    scenario_state["booking_response"] = api_client.request(
        "POST",
        "/bookings",
        api_key=customer["api_key"],
        json=scenario_state["booking_payload"],
    )


@when("the customer books the first available branch-visit slot")
def book_first_available_branch_slot(
    api_client: ApiClient,
    scenario_state: dict[str, Any],
) -> None:
    customer = scenario_state["customer"]
    officer = scenario_state["officer"]
    slot_start = officer["availableSlots"][0]
    scenario_state["branch_booking_response"] = api_client.request(
        "POST",
        "/bookings",
        api_key=customer["api_key"],
        json={
            "profileId": customer["profile_id"],
            "officerId": officer["officerId"],
            "mode": "BRANCH_VISIT",
            "slotStart": slot_start,
            "topic": "Home loan consultation",
        },
    )


@then("the branch visit is confirmed without a video meeting link")
def branch_visit_is_confirmed(scenario_state: dict[str, Any]) -> None:
    response = scenario_state["branch_booking_response"]
    assert response.status_code == 201, response.text
    booking = response.json()
    assert booking["status"] == "CONFIRMED"
    assert booking["mode"] == "BRANCH_VISIT"
    assert booking["branchId"] == "BR-001"
    assert "meetingLink" not in booking


@then("the booking is confirmed with a meeting link and the slot is consumed")
def booking_is_confirmed(api_client: ApiClient, scenario_state: dict[str, Any]) -> None:
    response = scenario_state["booking_response"]
    assert response.status_code == 201, response.text
    booking = response.json()
    assert booking["status"] == "CONFIRMED"
    assert booking["mode"] == "VIDEO"
    assert booking["meetingLink"].startswith("https://")
    scenario_state["booking"] = booking

    customer = scenario_state["customer"]
    officer = scenario_state["officer"]
    refreshed = api_client.request(
        "GET",
        "/officers",
        api_key=customer["api_key"],
        params={"productCategory": "HOME", "branchId": officer["branchId"]},
    )
    assert refreshed.status_code == 200, refreshed.text
    current_officer = next(
        item for item in refreshed.json() if item["officerId"] == officer["officerId"]
    )
    assert (
        scenario_state["booking_payload"]["slotStart"]
        not in current_officer["availableSlots"]
    )


@when("the customer attempts to book that slot again")
def retry_booking_slot(api_client: ApiClient, scenario_state: dict[str, Any]) -> None:
    customer = scenario_state["customer"]
    scenario_state["duplicate_booking_response"] = api_client.request(
        "POST",
        "/bookings",
        api_key=customer["api_key"],
        json=scenario_state["booking_payload"],
    )


@then("the second booking is rejected because the slot is unavailable")
def duplicate_booking_is_rejected(scenario_state: dict[str, Any]) -> None:
    response = scenario_state["duplicate_booking_response"]
    assert response.status_code == 409, response.text
    assert response.json()["code"] == "SLOT_UNAVAILABLE"


@when("the customer submits a five-star consultation rating")
def submit_five_star_feedback(
    api_client: ApiClient, scenario_state: dict[str, Any]
) -> None:
    customer = scenario_state["customer"]
    scenario_state["feedback_response"] = api_client.request(
        "POST",
        "/feedback",
        api_key=customer["api_key"],
        json={
            "profileId": customer["profile_id"],
            "targetType": "CONSULTATION",
            "targetId": scenario_state["booking"]["bookingId"],
            "rating": 5,
            "comment": "Helpful consultation",
        },
    )


@then("consultation feedback is recorded")
def consultation_feedback_is_recorded(scenario_state: dict[str, Any]) -> None:
    response = scenario_state["feedback_response"]
    assert response.status_code == 201, response.text
    assert response.json()["rating"] == 5
    assert response.json()["targetId"] == scenario_state["booking"]["bookingId"]


@when("the customer submits an out-of-range consultation rating")
def submit_out_of_range_feedback(
    api_client: ApiClient, scenario_state: dict[str, Any]
) -> None:
    customer = scenario_state["customer"]
    scenario_state["invalid_feedback_response"] = api_client.request(
        "POST",
        "/feedback",
        api_key=customer["api_key"],
        json={
            "profileId": customer["profile_id"],
            "targetType": "CONSULTATION",
            "targetId": scenario_state["booking"]["bookingId"],
            "rating": 6,
        },
    )


@then("the feedback request is rejected as invalid")
def invalid_feedback_is_rejected(scenario_state: dict[str, Any]) -> None:
    response = scenario_state["invalid_feedback_response"]
    assert response.status_code == 400, response.text
    assert response.json()["code"] == "BAD_REQUEST"
