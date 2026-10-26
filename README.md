# Nutelyt Backend

## Run with Docker Compose

Requirements: Docker Engine or Docker Desktop with Docker Compose.

1. Create the local environment file:

   ```bash
   cp .env.example .env
   ```

   On PowerShell, use `Copy-Item .env.example .env`.

2. Replace `DB_PASSWORD` and `JWT_SECRET` in `.env`. Configure optional
   providers only when their corresponding `*_ENABLED` flag is `true`.

3. Build and start the backend, MySQL, and Redis:

   ```bash
   docker compose up --build -d
   ```

4. Follow backend logs:

   ```bash
   docker compose logs -f backend
   ```

The API is available at `http://localhost:8080` by default and Swagger UI at
`http://localhost:8080/swagger-ui.html`.

MySQL and Redis are intentionally available only inside the Compose network;
they are not published on host ports.

Stop the stack without deleting database data:

```bash
docker compose down
```

To also remove the MySQL and Redis volumes, explicitly run
`docker compose down -v`. This permanently deletes local container data.

## Build only the backend image

```bash
docker build -t nutelyt-backend:local .
```

The standalone image expects MySQL, Redis, and required secrets to be supplied
through environment variables. The Compose stack provides those connections
automatically and mounts `./data` read-only at `/app/data` for dataset imports.
