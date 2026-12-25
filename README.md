# CineMatch

A web app for discovering, rating and listing movies, with content-based recommendations and AI-written explanations.
Group 12, CSCI 3509 Intro to Software Engineering, ADA University, Fall 2026.

## Features
- Browse and search movies by title, genre and year
- Register and log in (BCrypt password hashing, JWT)
- Rate movies from 1 to 5, with an optional comment
- Watched, Liked, Watch Later and custom lists, private by default
- Personalized recommendations based on your ratings, with Gemini explanations
- Similar movies on each movie page
- Monitoring with Telegram alerts and recovery messages

## Architecture

| Part | Folder | Technology | Port |
|---|---|---|---|
| Frontend | `frontend/` | React, React-Bootstrap, Vite | 5173 |
| Backend | `Rest_API/` | Java 17, Javalin, JDBI, Flyway | 8080 |
| AI service | `Fast_API/` | Python, FastAPI, scikit-learn, Gemini | 8000 |
| Database | | PostgreSQL | 5432 |

The frontend calls only the backend. The backend stores data in PostgreSQL and calls the AI service. The Gemini key stays in the AI service.

## Requirements
JDK 17+, Maven, Python 3.10+, Node.js 18+, PostgreSQL, Git, a Telegram bot with a chat ID, and optionally a Gemini API key (without it, recommendations have no explanations).

## Setup

```bash
git clone https://github.com/kabbasova20408/intro_to_software_enginering_group12.git
cd intro_to_software_enginering_group12
```

Start the parts **in this order**, each in its own terminal. PostgreSQL must already be running.

### 1. AI service

```bash
cd Fast_API
python -m venv .venv
source .venv/bin/activate        # Windows: .venv\Scripts\activate
pip install -r requirements.txt
cp .env.example .env             # Windows: copy .env.example .env
```

In `.env`, set `GEMINI_API_KEY` and add `AI_INTERNAL_API_KEY=<any long random string>`. Then run:

```bash
uvicorn app.main:app --port 8000
```

### 2. Backend

The backend reads **system environment variables**, not a `.env` file.

#MacOs
```bash
cd Rest_API
export DB_URL=jdbc:postgresql://localhost:5432/cinematch
export DB_USERNAME=postgres
export DB_PASSWORD=your_password
export JWT_SECRET=a_random_string_of_at_least_32_characters
export AI_INTERNAL_API_KEY=same_value_as_in_the_AI_service
export TELEGRAM_BOT_TOKEN=your_bot_token
export TELEGRAM_CHAT_ID=your_chat_id
mvn clean compile exec:java
```

#Windows
```bash
cd Rest_API
$env:DB_URL = "jdbc:postgresql://localhost:5432/cinematch"
$env:DB_USERNAME = "postgres"
$env:DB_PASSWORD = "YOUR_DATABASE_PASSWORD"
$env:JWT_SECRET = "YOUR_JWT_SECRET"
$env:AI_SERVICE_URL = "http://localhost:8000"
$env:AI_INTERNAL_API_KEY = "YOUR_AI_INTERNAL_API_KEY"
$env:TELEGRAM_CHAT_ID = "YOUR_TELEGRAM_CHAT_ID"
$env:TELEGRAM_BOT_TOKEN = "YOUR_TELEGRAM_BOT_TOKEN"
mvn clean compile exec:java
```

In PowerShell, use `$env:DB_URL="..."` instead of `export`.

On first start it creates the database (if the user has permission), runs migrations, imports the movies and sends the catalogue to the AI service.

The AI service keeps the catalogue in memory, so **restart the backend whenever you restart the AI service**.

### 3. Frontend

```bash
cd frontend
npm install
npm run dev
```

Open http://localhost:5173. The dev server forwards `/api` to `http://localhost:8080` (change with `VITE_PROXY_TARGET`).

### 4. Monitoring

In a new terminal, set `TELEGRAM_BOT_TOKEN` and `TELEGRAM_CHAT_ID`, then:

```bash
cd Rest_API
mvn compile exec:java@monitoring
```

Optional: `BACKEND_URL`, `AI_SERVICE_URL`, `CHECK_INTERVAL_SECONDS` (default 60).

## API (backend, prefix `/api/v1`)

| Method and path | Login |
|---|---|
| `POST /auth/register`, `POST /auth/login` | No |
| `GET /movies`, `GET /movies/{id}`, `GET /movies/{id}/similar` | No |
| `GET /recommendations` | Yes |
| `GET, POST /ratings`; `GET, PUT, DELETE /ratings/{id}` | Yes |
| `GET, POST /lists`; `PUT, DELETE /lists/{id}` | Yes |
| `POST /lists/{id}/movies`, `DELETE /lists/{id}/movies/{movieId}` | Yes |
| `GET /lists/public` | No |
| `GET /lists/{id}` | Only for private lists |

Send `Authorization: Bearer <token>`. Tokens expire after 15 minutes.
Health checks: `/health`, `/health/db`, `/monitoring/stats`.

## Alerts

| Condition | Threshold | Reason |
|---|---|---|
| Backend health check fails | 3 in a row | Ignores a single brief failure |
| Database health check fails | 2 in a row | Most features depend on the database |
| AI service health check fails | 3 in a row | Ignores a short restart |
| HTTP 5xx errors (backend or AI) | more than 10 in 5 min | Points to a repeating fault |
| Average response time (backend or AI recommendations) | over 3000 ms in 5 min | Users notice the delay |
| Gemini failure rate | over 10% in 10 min | Explanations are going missing |
| Failed login attempts | More than 10 attempts in 5 minutes | May indicate repeated unauthorized access attempts |
| Recommendation usage | Fewer than 5 requests in 24 hours | May indicate low usage or a problem with recommendation availability |

### Alert Response Procedure

When a Telegram alert arrives:

1. Read the alert message and identify the affected metric or service.
2. Check the corresponding service terminal logs for errors.
3. For database alerts, verify that PostgreSQL is running and accepting connections.
4. For Gemini alerts, verify the Gemini API key, service availability, and quota.
5. For failed login alerts, review the authentication logs for repeated unsuccessful attempts.
6. For low recommendation usage alerts, verify that the backend and AI recommendation service are running and that recommendation requests are being processed.
7. Restart the affected service if necessary.
8. Wait for the `[RECOVERY]` notification to confirm that the monitored condition has returned to normal.

## Tests

```bash
cd Fast_API
pytest
python eval.py    # recommendation quality and latency
```
```bash
cd Rest_API
mvn test   
```
```bash
cd frontend
npm install
npm test
```

## Team

| Member | Area |
|---|---|
| Konul Abbasova | AI recommendation service |
| Aytaj Mammadova | Backend, database, monitoring |
| Khadija Mirzayeva | Frontend |
