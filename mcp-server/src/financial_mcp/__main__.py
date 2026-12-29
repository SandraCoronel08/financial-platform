import asyncio

import httpx2

from financial_mcp.config import Settings
from financial_mcp.server import create_server, create_verifier


async def main() -> None:
    settings = Settings.from_env()
    async with httpx2.AsyncClient(timeout=10) as http:
        server = create_server(settings, http, create_verifier(settings))
        # Sin sesiones: cada petición trae su token y no comparte estado con otra.
        await server.run_async(transport="http", host=settings.host, port=settings.port, stateless_http=True)


if __name__ == "__main__":
    asyncio.run(main())
