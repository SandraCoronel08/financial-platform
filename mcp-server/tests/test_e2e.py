"""Recorrido real: Keycloak, backend y servidor MCP. Requiere los dos primeros en marcha (ver CLAUDE.md)."""

from uuid import uuid4

import httpx2
import pytest
from fastmcp.exceptions import ToolError
from fastmcp.utilities.tests import asgi_server

from financial_mcp.config import Settings
from financial_mcp.server import create_server, create_verifier

pytestmark = pytest.mark.e2e

# Secretos y contraseñas de prueba de keycloak/realm.json.
SETTINGS = Settings.from_env(
    {
        "BACKEND_URL": "http://localhost:8080",
        "OIDC_ISSUER": "http://localhost:8180/realms/financial-platform",
        "MCP_CLIENT_SECRET": "local-only-mcp-server",
    }
)
API = f"{SETTINGS.backend_url}/api/v1"


@pytest.fixture
async def http():
    async with httpx2.AsyncClient(timeout=15) as client:
        yield client


@pytest.fixture
async def server(http):
    async with asgi_server(create_server(SETTINGS, http, create_verifier(SETTINGS)), stateless_http=True) as running:
        yield running


async def login(http, user, client="local-app", **secret):
    form = {
        "grant_type": "password",
        "client_id": client,
        "username": user,
        "password": "local-only",
        **secret,
    }
    response = await http.post(SETTINGS.token_endpoint, data=form)
    response.raise_for_status()
    return response.json()["access_token"]


async def agent_login(http, user):
    return await login(http, user, "agent-service", client_secret="local-only-agent-service")


async def create_alert(http):
    """Vacía una cuenta como operador de la entidad A y devuelve la alerta resultante."""
    headers = {"Authorization": f"Bearer {await login(http, 'operator-a')}"}

    async def post(path, body, **extra):
        response = await http.post(f"{API}/{path}", json=body, headers=headers | extra)
        response.raise_for_status()
        return response.json()

    customer = await post("customers", {"externalRef": f"e2e-{uuid4()}", "fullName": "Cliente Sintético"})
    account = await post(
        "accounts", {"customerId": customer["id"], "number": f"E2E{uuid4().hex[:20]}", "currency": "EUR"}
    )
    for hour, direction, amount in [(10, "CREDIT", 5000), (11, "DEBIT", 4900), (12, "CREDIT", 1)]:
        body = {"direction": direction, "amount": amount, "currency": "EUR", "channel": "ONLINE", "country": "ES",
                "counterparty": "Comercio de prueba", "occurredAt": f"2026-01-15T{hour}:00:00Z"}  # fmt: skip
        movement = await post(f"accounts/{account['id']}/transactions", body, **{"Idempotency-Key": str(uuid4())})
        if direction == "DEBIT":
            suspicious = movement["id"]
    alerts = (await http.get(f"{API}/fraud-alerts?size=100", headers=headers)).json()["items"]
    return next(alert["id"] for alert in alerts if alert["transactionId"] == suspicious)


async def test_an_analyst_agent_investigates_an_alert(server, http):
    alert_id = await create_alert(http)

    async with server.client(auth=await agent_login(http, "analyst-a")) as client:

        async def call(tool, **arguments):
            return (await client.call_tool(tool, arguments)).structured_content

        alert = await call("get_fraud_alert", alert_id=alert_id)
        transaction = await call("get_transaction", transaction_id=alert["transaction_id"])
        history = await call(
            "get_transaction_history", account_id=alert["account_id"], until=transaction["occurred_at"]
        )
        account = await call("get_account_information", account_id=alert["account_id"])
        customer = await call("get_customer_profile", customer_id=account["customer_id"])

    assert "ACCOUNT_DRAIN" in [signal["rule"] for signal in alert["signals"]]
    assert [movement["direction"] for movement in history["transactions"]] == ["DEBIT", "CREDIT"]
    assert history["total_matching"] == 2  # sin el movimiento posterior a la alerta
    assert customer["masked_name"] == "C*** S***"


async def test_another_tenant_cannot_see_the_alert(server, http):
    alert_id = await create_alert(http)

    async with server.client(auth=await agent_login(http, "analyst-b")) as client:
        with pytest.raises(ToolError, match="NOT_FOUND"):
            await client.call_tool("get_fraud_alert", {"alert_id": alert_id})


async def test_tokens_only_work_where_they_were_issued_for(server, http):
    agent = {"Authorization": f"Bearer {await agent_login(http, 'admin-a')}"}
    person = {"Authorization": f"Bearer {await login(http, 'admin-a')}"}

    assert (await http.get(f"{API}/customers", headers=agent)).status_code == 401
    async with server.http_client(headers=person) as mcp:
        response = await mcp.post("/mcp", json={"jsonrpc": "2.0", "id": 1, "method": "tools/list"})
    assert response.status_code == 401


async def test_the_exchanged_token_cannot_write_even_for_an_admin(http):
    form = {
        "grant_type": "urn:ietf:params:oauth:grant-type:token-exchange",
        "client_id": SETTINGS.client_id,
        "client_secret": SETTINGS.client_secret,
        "subject_token": await agent_login(http, "admin-a"),
        "subject_token_type": "urn:ietf:params:oauth:token-type:access_token",
        "audience": SETTINGS.backend_audience,
    }
    exchanged = (await http.post(SETTINGS.token_endpoint, data=form)).json()["access_token"]
    escalation = await http.post(SETTINGS.token_endpoint, data=form | {"scope": "bank:write"})
    write = await http.post(
        f"{API}/customers",
        json={"externalRef": f"e2e-{uuid4()}", "fullName": "Cliente Sintético"},
        headers={"Authorization": f"Bearer {exchanged}"},
    )

    assert escalation.status_code == 400
    assert write.status_code == 403
