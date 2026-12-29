import json
import logging
from decimal import Decimal
from typing import Any

import httpx2
from fastmcp.exceptions import ToolError
from fastmcp.server.dependencies import get_access_token

from financial_mcp.config import Settings

logger = logging.getLogger(__name__)

NOT_FOUND = "NOT_FOUND: el recurso no existe o no es accesible."
ACCESS_DENIED = "ACCESS_DENIED: la sesión del analista no permite esta consulta."
UNAVAILABLE = (
    "SERVICE_UNAVAILABLE: no se pudo consultar el dato. Es un fallo técnico, no una falta de evidencia: "
    "no saques conclusiones de él."
)


class Backend:
    """Consulta la API de Java en nombre del analista que hizo la petición."""

    def __init__(self, settings: Settings, http: httpx2.AsyncClient) -> None:
        self._settings = settings
        self._http = http

    async def get(self, path: str, **params: str | int) -> dict[str, Any]:
        token = await self._exchange_token()
        response = await self._send(
            "GET",
            f"{self._settings.backend_url}/api/v1/{path}",
            params=params,
            headers={"Authorization": f"Bearer {token}"},
        )
        match response.status_code:
            case 200:
                # Decimal: los importes no pasan por float.
                return json.loads(response.content, parse_float=Decimal)
            case 404:
                raise ToolError(NOT_FOUND)
            case 401 | 403:
                raise ToolError(ACCESS_DENIED)
            case status:
                logger.error("El backend respondió %s", status)
                raise ToolError(UNAVAILABLE)

    async def _exchange_token(self) -> str:
        """Cambia el token recibido por otro para el backend, del mismo usuario y de solo lectura (RFC 8693).

        El token recibido nunca se reenvía: se emitió para este servidor, no para el backend.
        """
        access = get_access_token()
        if access is None:
            raise ToolError(ACCESS_DENIED)
        response = await self._send(
            "POST",
            self._settings.token_endpoint,
            data={
                "grant_type": "urn:ietf:params:oauth:grant-type:token-exchange",
                "client_id": self._settings.client_id,
                "client_secret": self._settings.client_secret,
                "subject_token": access.token,
                "subject_token_type": "urn:ietf:params:oauth:token-type:access_token",
                "audience": self._settings.backend_audience,
            },
        )
        if response.status_code == 200:
            return response.json()["access_token"]
        # 401 es un problema de las credenciales de este servidor; 400 y 403, del token del analista.
        logger.warning("Intercambio de token rechazado: %s", response.status_code)
        raise ToolError(ACCESS_DENIED if response.status_code in (400, 403) else UNAVAILABLE)

    async def _send(self, method: str, url: str, **kwargs: Any) -> httpx2.Response:
        try:
            return await self._http.request(method, url, **kwargs)
        except httpx2.HTTPError as error:
            logger.error("Sin respuesta de %s: %s", httpx2.URL(url).host, type(error).__name__)
            raise ToolError(UNAVAILABLE) from error
