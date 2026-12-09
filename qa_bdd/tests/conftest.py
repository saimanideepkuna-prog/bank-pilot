from __future__ import annotations

import os
import uuid
from collections.abc import Callable, Iterator
from dataclasses import dataclass
from typing import Any

import pytest
import requests
from selenium import webdriver
from selenium.webdriver.chrome.options import Options


@dataclass
class ApiClient:
    base_url: str
    session: requests.Session

    def request(
        self,
        method: str,
        path: str,
        *,
        api_key: str | None = None,
        **kwargs: Any,
    ) -> requests.Response:
        headers = dict(kwargs.pop("headers", {}))
        if api_key is not None:
            headers["x-api-key"] = api_key
        return self.session.request(
            method,
            f"{self.base_url}/{path.lstrip('/')}",
            headers=headers,
            timeout=float(os.environ.get("BANKPILOT_REQUEST_TIMEOUT", "10")),
            **kwargs,
        )


def pytest_addoption(parser: pytest.Parser) -> None:
    parser.addoption(
        "--api-base-url",
        default=os.environ.get("BANKPILOT_API_URL", "http://localhost:8080/api/v1"),
        help="BankPilot API base URL",
    )
    parser.addoption(
        "--frontend-url",
        default=os.environ.get("BANKPILOT_FRONTEND_URL"),
        help="BankPilot Angular frontend URL (enables browser scenarios)",
    )
    parser.addoption(
        "--headed",
        action="store_true",
        default=False,
        help="Run browser scenarios with a visible Chrome window",
    )


@pytest.fixture
def api_client(request: pytest.FixtureRequest) -> Iterator[ApiClient]:
    base_url = str(request.config.getoption("--api-base-url")).rstrip("/")
    with requests.Session() as session:
        yield ApiClient(base_url, session)


@pytest.fixture
def customer_factory(api_client: ApiClient) -> Callable[[], dict[str, str]]:
    def create_customer() -> dict[str, str]:
        unique_id = uuid.uuid4().hex
        response = api_client.request(
            "POST",
            "/auth/signup",
            json={
                "userType": "CUSTOMER",
                "name": "BDD Customer",
                "email": f"bdd-{unique_id}@example.com",
                "phone": "+919876543210",
                "username": f"bdd-{unique_id}",
                "password": "BankPilot@123",
            },
        )
        assert response.status_code == 201, response.text
        data = response.json()
        assert data.get("apiKey"), data
        assert data.get("profileId"), data
        return {
            "api_key": data["apiKey"],
            "profile_id": data["profileId"],
            "username": data["username"],
            "password": "BankPilot@123",
        }

    return create_customer


@pytest.fixture
def scenario_state() -> dict[str, Any]:
    return {}


@pytest.fixture
def browser(request: pytest.FixtureRequest) -> Any:
    frontend_url = request.config.getoption("--frontend-url")
    if not frontend_url:
        pytest.skip("Set BANKPILOT_FRONTEND_URL to run browser acceptance scenarios")

    options = Options()
    options.add_argument("--window-size=1440,1000")
    options.add_argument("--disable-dev-shm-usage")
    if not request.config.getoption("--headed"):
        options.add_argument("--headless=new")

    driver = webdriver.Chrome(options=options)
    try:
        driver.implicitly_wait(2)
        driver.set_window_size(1440, 1000)
        driver.get(str(frontend_url))
        yield driver
    finally:
        driver.quit()
