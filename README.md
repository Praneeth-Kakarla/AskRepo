# AskRepo

Chat with your GitHub repositories. Sign in with GitHub, index a repository, and ask questions about its code. Answers stream in as they are written and cite the files and lines they came from.

## Features

- GitHub sign-in, with access to public and private repositories
- Background indexing with live progress
- Streaming answers based on the repository's own code
- Citations that link to the exact lines on GitHub
- Saved chat sessions, with follow-up questions that use recent messages

## Architecture

```mermaid
flowchart LR
    Browser["Next.js client :3000"] -->|"REST and SSE"| API["Spring Boot API :8080"]
    API -->|"OAuth, repos, files"| GitHub
    API -->|"embeddings, chat"| OpenAI
    API -->|"users, chats, vectors"| DB[("Postgres + pgvector :5433")]
```

**Indexing:** the backend lists the repository's files, skips lockfiles, dotfiles, build folders and files over 100 KB, then splits the rest into chunks of whole lines. Each chunk is embedded and stored in pgvector with its file path and line range.

**Chat:** the backend finds the 8 chunks closest to the question, sends them to the model with the last 10 messages, and streams the reply to the browser over server-sent events.

| Part | Technology |
|---|---|
| `client/` | Next.js 16, React 19, TanStack Query, Tailwind CSS, shadcn |
| `backend/` | Java 21, Spring Boot 4.1, Spring AI 2.0, Spring Security |
| Database | Postgres 16 with pgvector |

## Getting started

You need Java 21, Node.js 20.9 or later, Docker, an [OpenAI API key](https://platform.openai.com/api-keys), and a [GitHub OAuth app](https://github.com/settings/developers) with:

- Homepage URL: `http://localhost:3000`
- Authorization callback URL: `http://localhost:8080/login/oauth2/code/github`

### 1. Start the database

From the project root:

```bash
docker compose up -d
```

### 2. Start the backend

```bash
cd backend
cp src/main/resources/application.properties.example src/main/resources/application.properties
```

Set these environment variables in the same terminal:

| Variable | Value |
|---|---|
| `DB_PASSWORD` | The `POSTGRES_PASSWORD` value in `docker-compose.yml` |
| `OPENAI_API_KEY` | Your OpenAI API key |
| `GITHUB_CLIENT_ID` | From your GitHub OAuth app |
| `GITHUB_CLIENT_SECRET` | From your GitHub OAuth app |
| `TOKEN_PASSWORD` | A long random string, used to encrypt stored GitHub tokens |
| `TOKEN_SALT` | A hex string, for example from `openssl rand -hex 16` |

Keep `TOKEN_PASSWORD` and `TOKEN_SALT` the same between runs. If they change, users must sign in again.

```bash
./mvnw spring-boot:run
```

### 3. Start the client

In a second terminal, from the project root:

```bash
cd client
npm install
npm run dev
```

Open <http://localhost:3000>, sign in, and index a small repository first. Indexing and chat use your OpenAI credit.

### Optional settings

| Variable | Used by | Default |
|---|---|---|
| `DB_URL` | Backend | `jdbc:postgresql://localhost:5433/askrepo` |
| `DB_USERNAME` | Backend | `postgres` |
| `FRONTEND_URL` | Backend | `http://localhost:3000` |
| `CORS_ALLOWED_ORIGINS` | Backend | `http://localhost:3000` |
| `NEXT_PUBLIC_API_BASE_URL` | Client | `http://localhost:8080` |

## API

All endpoints except `login-url` require a signed-in session.

| Method | Path | Purpose |
|---|---|---|
| GET | `/api/auth/login-url` | Path that starts GitHub sign-in |
| GET | `/api/auth/me` | Current user |
| POST | `/api/auth/logout` | Sign out |
| GET | `/api/repos?refresh=true` | List repositories; `refresh=false` skips the GitHub sync |
| GET | `/api/repos/{id}` | One repository |
| POST | `/api/repos/{id}/index` | Start indexing |
| GET | `/api/repos/{id}/status` | Indexing progress |
| POST | `/api/chat/sessions` | Create a chat session |
| GET | `/api/chat/sessions?repositoryId={id}` | List a repository's chat sessions |
| GET | `/api/chat/sessions/{id}` | Messages in a session |
| POST | `/api/chat/sessions/{id}/messages` | Send a message and stream the reply |

## Tests

Unit tests, which need no database or keys (from `backend/`):

```bash
./mvnw test -Dtest='!BackendApplicationTests'
```

`./mvnw test` also starts the whole application, so it needs the backend configuration above and a running database.

Client checks (from `client/`):

```bash
npm run lint
npx tsc --noEmit
```

## Limitations

- Run a single backend instance. Indexing jobs run in memory, and a restart marks unfinished jobs as failed so they can be retried.
- Re-indexing processes the whole repository again, not just changed files.
- There are no per-user usage limits yet, so add them before making a deployment public.
