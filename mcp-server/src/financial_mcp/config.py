import os
from collections.abc import Mapping
from dataclasses import dataclass, field


@dataclass(frozen=True)
class Settings:
    """Configuración por variables de entorno. Las obligatorias no tienen valor por defecto."""

    backend_url: str
    oidc_issuer: str
    client_id: str
    client_secret: str = field(repr=False)
    backend_audience: str
    host: str
    port: int

    @classmethod
    def from_env(cls, env: Mapping[str, str] = os.environ) -> Settings:
        return cls(
            backend_url=env["BACKEND_URL"].rstrip("/"),
            oidc_issuer=env["OIDC_ISSUER"].rstrip("/"),
            client_id=env.get("MCP_CLIENT_ID", "mcp-server"),
            client_secret=env["MCP_CLIENT_SECRET"],
            backend_audience=env.get("BACKEND_AUDIENCE", "financial-backend"),
            host=env.get("MCP_HOST", "127.0.0.1"),
            port=int(env.get("MCP_PORT", "8090")),
        )

    @property
    def jwks_uri(self) -> str:
        return f"{self.oidc_issuer}/protocol/openid-connect/certs"

    @property
    def token_endpoint(self) -> str:
        return f"{self.oidc_issuer}/protocol/openid-connect/token"
