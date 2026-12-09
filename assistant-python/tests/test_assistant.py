from __future__ import annotations

import json

import httpx
import pytest
from fastapi.testclient import TestClient
from loan_assistant.app import AssistantSettings, create_app, redact_text

SERVICE_TOKEN = "test-service-token"
VALID_PRODUCT = {
    "name": "BankPilot Personal Loan",
    "category": "PERSONAL",
    "minAmount": 50000,
    "maxAmount": 2000000,
    "interestRateFrom": 10.5,
    "interestRateTo": 14.5,
    "processingFeePercent": 1.5,
    "prepaymentTerms": "No charges after 6 months",
    "collateralRequired": False,
    "minMonthlyIncome": 25000,
    "requiredDocuments": ["ID_PROOF", "ADDRESS_PROOF", "SALARY_SLIP", "BANK_STATEMENT"],
}


def create_client(
    handler: httpx.MockTransport | None = None,
    *,
    groq_api_key: str = "test-groq-key",
    service_token: str = SERVICE_TOKEN,
) -> TestClient:
    settings = AssistantSettings(
        groq_api_key=groq_api_key,
        groq_model="llama-test-model",
        service_token=service_token,
    )
    return TestClient(create_app(settings, groq_transport=handler))


def make_request(**overrides: object) -> dict[str, object]:
    request: dict[str, object] = {
        "message": "I want a 5 lakh renovation loan. My email is aisha@example.com.",
        "history": [{"role": "USER", "content": "My PAN is ABCDE1234F"}],
        "groqConsent": True,
        "products": [VALID_PRODUCT],
    }
    request.update(overrides)
    return request


def test_authenticated_chat_sends_redacted_grounded_prompt_to_groq() -> None:
    captured: list[httpx.Request] = []

    def groq_handler(request: httpx.Request) -> httpx.Response:
        captured.append(request)
        return httpx.Response(
            200,
            json={
                "choices": [
                    {"message": {"content": "A personal loan may fit this need."}}
                ]
            },
        )

    transport = httpx.MockTransport(groq_handler)
    with create_client(transport) as client:
        response = client.post(
            "/internal/chat",
            headers={"X-Assistant-Service-Token": SERVICE_TOKEN},
            json=make_request(),
        )

    assert response.status_code == 200
    assert response.json() == {
        "reply": "A personal loan may fit this need.",
        "model": "llama-test-model",
    }
    assert len(captured) == 1
    assert captured[0].url == httpx.URL(
        "https://api.groq.com/openai/v1/chat/completions"
    )
    assert captured[0].headers["Authorization"] == "Bearer test-groq-key"
    provider_body = json.loads(captured[0].content)
    assert provider_body["model"] == "llama-test-model"
    assert provider_body["max_completion_tokens"] == 700
    assert "BankPilot Personal Loan" in provider_body["messages"][0]["content"]
    assert "SALARY_SLIP" in provider_body["messages"][0]["content"]
    assert "aisha@example.com" not in provider_body["messages"][-1]["content"]
    assert "ABCDE1234F" not in provider_body["messages"][1]["content"]


def test_rejects_missing_or_incorrect_internal_service_token() -> None:
    captured: list[httpx.Request] = []

    def groq_handler(request: httpx.Request) -> httpx.Response:
        captured.append(request)
        return httpx.Response(
            200,
            json={"choices": [{"message": {"content": "should not be called"}}]},
        )

    with create_client(httpx.MockTransport(groq_handler)) as client:
        missing = client.post("/internal/chat", json=make_request())
        incorrect = client.post(
            "/internal/chat",
            headers={"X-Assistant-Service-Token": "incorrect"},
            json=make_request(),
        )

    assert missing.status_code == 401
    assert incorrect.status_code == 401
    assert captured == []


def test_returns_unavailable_when_service_token_is_unconfigured() -> None:
    with create_client(service_token="") as client:
        response = client.post(
            "/internal/chat",
            headers={"X-Assistant-Service-Token": SERVICE_TOKEN},
            json=make_request(),
        )

    assert response.status_code == 503
    assert response.json()["detail"] == "AI assistant is temporarily unavailable"


def test_returns_unavailable_when_groq_api_key_is_unconfigured() -> None:
    with create_client(groq_api_key="") as client:
        response = client.post(
            "/internal/chat",
            headers={"X-Assistant-Service-Token": SERVICE_TOKEN},
            json=make_request(),
        )

    assert response.status_code == 503
    assert response.json()["detail"] == "AI assistant is temporarily unavailable"


@pytest.mark.parametrize(
    "override",
    [
        {"groqConsent": False},
        {"message": ""},
        {"message": "x" * 2001},
        {"history": [{"role": "USER", "content": "Earlier"}] * 13},
    ],
)
def test_rejects_invalid_consent_and_chat_boundaries(
    override: dict[str, object],
) -> None:
    with create_client() as client:
        response = client.post(
            "/internal/chat",
            headers={"X-Assistant-Service-Token": SERVICE_TOKEN},
            json=make_request(**override),
        )

    assert response.status_code == 422


def test_maps_provider_errors_to_safe_unavailable_response() -> None:
    def failing_groq_handler(_: httpx.Request) -> httpx.Response:
        return httpx.Response(429, text="provider-secret-detail")

    with create_client(httpx.MockTransport(failing_groq_handler)) as client:
        response = client.post(
            "/internal/chat",
            headers={"X-Assistant-Service-Token": SERVICE_TOKEN},
            json=make_request(),
        )

    assert response.status_code == 503
    assert "provider-secret-detail" not in response.text


def test_maps_network_errors_to_safe_unavailable_response() -> None:
    def offline_handler(request: httpx.Request) -> httpx.Response:
        raise httpx.ConnectError("provider offline", request=request)

    with create_client(httpx.MockTransport(offline_handler)) as client:
        response = client.post(
            "/internal/chat",
            headers={"X-Assistant-Service-Token": SERVICE_TOKEN},
            json=make_request(),
        )

    assert response.status_code == 503


def test_maps_malformed_provider_json_to_safe_unavailable_response() -> None:
    def malformed_handler(_: httpx.Request) -> httpx.Response:
        return httpx.Response(200, text="not-json")

    with create_client(httpx.MockTransport(malformed_handler)) as client:
        response = client.post(
            "/internal/chat",
            headers={"X-Assistant-Service-Token": SERVICE_TOKEN},
            json=make_request(),
        )

    assert response.status_code == 503


@pytest.mark.parametrize(
    "provider_payload",
    [
        {},
        [],
        {"choices": "invalid"},
        {"choices": []},
        {"choices": [None]},
        {"choices": [{"message": "invalid"}]},
        {"choices": [{"message": {"content": ""}}]},
        {"choices": [{"message": {"content": 7}}]},
    ],
)
def test_maps_missing_or_invalid_provider_reply_to_unavailable(
    provider_payload: object,
) -> None:
    def invalid_groq_handler(_: httpx.Request) -> httpx.Response:
        return httpx.Response(200, json=provider_payload)

    with create_client(httpx.MockTransport(invalid_groq_handler)) as client:
        response = client.post(
            "/internal/chat",
            headers={"X-Assistant-Service-Token": SERVICE_TOKEN},
            json=make_request(),
        )

    assert response.status_code == 503


def test_redacts_sensitive_values_but_keeps_loan_amounts() -> None:
    text = "Call +91 9876543210; PAN ABCDE1234F; OTP: 123456; request ₹500000"

    redacted = redact_text(text)

    assert "9876543210" not in redacted
    assert "ABCDE1234F" not in redacted
    assert "123456" not in redacted
    assert "₹500000" in redacted


def test_builds_safe_prompt_when_product_catalogue_is_empty() -> None:
    captured: list[httpx.Request] = []

    def groq_handler(request: httpx.Request) -> httpx.Response:
        captured.append(request)
        return httpx.Response(
            200,
            json={
                "choices": [
                    {
                        "message": {
                            "content": "Please contact the bank for current products."
                        }
                    }
                ]
            },
        )

    with create_client(httpx.MockTransport(groq_handler)) as client:
        response = client.post(
            "/internal/chat",
            headers={"X-Assistant-Service-Token": SERVICE_TOKEN},
            json=make_request(products=[]),
        )

    assert response.status_code == 200
    provider_body = json.loads(captured[0].content)
    assert (
        "No current products are available" in provider_body["messages"][0]["content"]
    )


def test_health_endpoint_does_not_require_a_service_token() -> None:
    with create_client() as client:
        response = client.get("/health")

    assert response.status_code == 200
    assert response.json() == {"status": "ok"}
