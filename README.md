# GitPulse — Spring Boot Edition

A GitHub analytics dashboard for a single account — **followers, following,
repositories, traffic, stars, and contribution history** — rebuilt from the
original FastAPI/Python backend as a **Spring Boot** service. It ships
pre-configured for **[Saurav7417](https://github.com/Saurav7417)**.

The frontend (Next.js, in `frontend/`) is unchanged and talks to this new
backend over the exact same REST API, so nothing on the UI side had to move.

## What changed vs the original

| | Original | This rewrite |
|---|---|---|
| Language/framework | Python 3 / FastAPI | Java 17 / Spring Boot 3 |
| DB access | PyMongo | Spring Data MongoDB + `MongoTemplate` |
| GitHub REST calls | `requests` | Spring `WebClient` |
| GitHub GraphQL calls | `requests` (raw POST) | `WebClient` (raw POST) |
| Background sync | APScheduler | `@Scheduled` |
| Database | MongoDB (same) | MongoDB (same) |
| Frontend | Next.js | **unchanged** |

Every route, response shape, and piece of business logic (follower identity
tracked by immutable GitHub id so renames don't look like unfollow+refollow,
traffic history accumulated day-by-day past GitHub's 14-day window, lifetime
vs last-year commit counts, etc.) was ported 1:1 from the Python services.

## Project layout

```
gitpulse-springboot/
├── pom.xml
├── src/main/java/com/gitpulse/
│   ├── GitpulseApplication.java     # entry point
│   ├── config/                      # CORS, GitHub token/props, WebClient bean
│   ├── client/                      # GithubClient (REST), GithubGraphQLClient
│   ├── document/                    # MongoDB documents (7 collections)
│   ├── repository/                  # Spring Data repositories
│   ├── service/                     # FollowerService, RepoService, etc — the actual logic
│   ├── scheduler/                   # periodic follower sync
│   └── controller/                  # REST endpoints, same paths as before
├── src/main/resources/application.yml
├── Dockerfile
├── docker-compose.yml
└── frontend/                        # original Next.js app, untouched
```

## Setup

### 1. GitHub token

This dashboard is about **one** GitHub account and needs a **personal access
token for that account** — GitHub's `/user`, `/user/following`, and the
traffic endpoints only return data for whoever the token belongs to.

Create a classic PAT at <https://github.com/settings/tokens> with at least:
- `read:user`
- `public_repo` (add `repo` if you want private repos + their traffic stats)

### 2. Configure

```bash
cp .env.example .env
```

```env
GITHUB_TOKEN=ghp_xxxxxxxxxxxxxxxxxxxx
GITHUB_USERNAME=Saurav7417
MONGODB_URI=mongodb://localhost:27017
```

### 3. Run with Docker (backend + MongoDB)

```bash
docker compose up --build
```

The API comes up on `http://localhost:8000`. Check it with:

```bash
curl http://localhost:8000/health
```

### 4. Or run locally with Maven

```bash
export GITHUB_TOKEN=ghp_xxxxxxxxxxxxxxxxxxxx
export GITHUB_USERNAME=Saurav7417
export MONGODB_URI=mongodb://localhost:27017
mvn spring-boot:run
```

(needs a MongoDB instance reachable at `MONGODB_URI` — `docker run -p 27017:27017 mongo:7` is the quickest way to get one)

### 5. First sync

Nothing shows up until you sync at least once — this pulls followers,
following, repos, traffic, and contributions from GitHub and stores them:

```bash
curl -X POST http://localhost:8000/api/sync
```

After that, a background job re-syncs followers automatically every
`SYNC_INTERVAL_MINUTES` (default 60). Repos/contributions only sync via that
`/api/sync` call or your own cron hitting `/api/repos/sync` and
`/api/contributions/sync`.

### 6. Run the frontend

```bash
cd frontend
cp .env.example .env.local
# uncomment/set: NEXT_PUBLIC_API_BASE=http://localhost:8000
npm install
npm run dev
```

## API reference

Identical to the original — same paths, same JSON shapes:

```
GET  /health
GET  /api/profile
POST /api/sync

GET  /api/followers?page=&per_page=&search=
GET  /api/followers/stats
GET  /api/followers/unfollowed?page=&per_page=&search=
GET  /api/followers/{login}/history
GET  /api/following?page=&per_page=&search=

POST /api/repos/sync
GET  /api/repos/overview
GET  /api/repos?page=&per_page=&search=&sort=&order=&visibility=
GET  /api/repos/{name}
GET  /api/repos/{name}/traffic
GET  /api/repos/{name}/star-history

POST /api/contributions/sync
GET  /api/contributions
GET  /api/contributions/{year}
```

## Notes

- This was built and reviewed in a sandbox without access to Maven Central,
  so `mvn package` could not be run end-to-end here — run it locally the
  first time and open an issue/ping me with any compile error, it'll be a
  quick fix.
- MongoDB collections are the same seven as the original
  (`follower_snapshots`, `follower_events`, `following_snapshots`,
  `repo_snapshots`, `star_snapshots`, `traffic_daily`, `contributions`), so
  you can point this at an existing database from the Python version and it
  will read/write compatible data.
