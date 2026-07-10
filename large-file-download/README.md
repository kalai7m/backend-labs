# Streaming Large File Downloads in Spring Boot Demo

A Java meetup project comparing large file download strategies in Spring Boot 3.5 with Java 21.

## What is included
- Spring Boot backend implementing:
  - `ResponseEntity<byte[]>`
  - `StreamingResponseBody`
  - `Flux<DataBuffer>`
  - bonus examples: `InputStreamResource` and zero-copy-ready discussion material
- React + Vite dashboard for side-by-side comparison
- Meetup slide deck with speaker notes
- Live demo script
- Benchmark snapshot content and Mermaid diagrams

## Stack
- Java 21
- Spring Boot 3.5
- Maven
- React 18
- Vite 5
- Mermaid diagrams

## Project structure
- `backend/src/main/java` - backend application code
- `backend/src/test/java` - backend tests
- `frontend/` - React dashboard
- `docker-compose/` - Docker Compose and Nginx setup
- `docs/presentation/` - slide deck and live demo script

## Running the backend
Run the backend from the [`backend/`](backend) folder.

```bash
cd backend
./mvnw spring-boot:run
```

The backend starts on `http://localhost:8080`.

## Running with Docker Compose and Nginx
Build and start everything with:

```bash
docker compose -f docker-compose/docker-compose.yml up --build
```

This starts:
- [`backend`](backend/Dockerfile) - Spring Boot app image
- [`frontend`](frontend/Dockerfile) - built React app served by Nginx
- [`nginx`](docker-compose/docker-compose.yml) - reverse proxy entrypoint

Open the application at `http://localhost:8090`.
Nginx serves the frontend and proxies `/api` to the Spring Boot backend using [`nginx.conf`](docker-compose/nginx.conf).

To stop the stack:

```bash
docker compose -f docker-compose/docker-compose.yml down
```

## Running the frontend
```bash
cd frontend
npm install
npm run dev
```

The Vite dashboard starts on `http://localhost:5173` and proxies `/api` requests to the backend.

## Building the backend
```bash
cd backend
./mvnw test
./mvnw package
```

## Building the frontend
```bash
cd frontend
npm install
npm run build
```

## Available download endpoints
### Sample file download endpoints
- `GET /api/downloads/sample/byte-array?type=3mb-jpg`
- `GET /api/downloads/sample/streaming-response?type=3mb-jpg`
- `GET /api/downloads/sample/input-stream-resource?type=3mb-jpg`

### Available sample file sizes
- `3mb-jpg`
- `100mb-pdf`
- `1000mb-txt`

These sample endpoints serve the bundled files from [`backend/src/main/resources/files`](backend/src/main/resources/files):
- [`sample-3mb.jpg`](backend/src/main/resources/files/sample-3mb.jpg)
- [`sample-100mb.pdf`](backend/src/main/resources/files/sample-100mb.pdf)
- [`1000mb.txt`](backend/src/main/resources/files/1000mb.txt)

## Dashboard endpoints
- `GET /api/dashboard/metrics`
- `GET /api/dashboard/approaches`
- `GET /api/dashboard/diagrams`
- `GET /api/dashboard/benchmarks`
- `GET /api/dashboard/sample-sizes`

## Sample file sizes
The dashboard offers:
- 10 MB
- 100 MB
- 500 MB
- 1 GB

The `ResponseEntity<byte[]>` demo is intentionally capped at 128 MB to keep the JVM stable during live sessions.

## Running the meetup demo
1. Start the backend.
2. Start the frontend dashboard.
3. Open the dashboard in the browser.
4. Compare 10 MB and 100 MB downloads across all approaches.
5. Demonstrate why `byte[]` is capped.
6. Use `StreamingResponseBody` and `Flux<DataBuffer>` for 500 MB and 1 GB.
7. Discuss heap usage, GC activity, thread count, and throughput.

## Running benchmarks
This project ships with benchmark snapshot data for presentation purposes.
For a live benchmark session you can:
- use the dashboard repeatedly under different file sizes
- watch JVM memory and thread metrics on the dashboard
- run repeated requests with tools like `curl`, `hey`, or `wrk`

Example manual benchmark commands:
```bash
curl -L "http://localhost:8080/api/downloads/streaming-response?sizeBytes=104857600" -o /tmp/streaming-response-100mb.bin
curl -L "http://localhost:8080/api/downloads/flux?sizeBytes=104857600" -o /tmp/flux-100mb.bin
curl -L "http://localhost:8080/api/downloads/byte-array?sizeBytes=10485760" -o /tmp/byte-array-10mb.bin
```

## When to use each approach
### `ResponseEntity<byte[]>`
Use for very small files, tests, or quick prototypes. Avoid for large payloads because the full response is allocated in heap.

### `StreamingResponseBody`
Use in Spring MVC applications when the source is blocking or when you want a pragmatic streaming solution without moving to reactive architecture.

### `Flux<DataBuffer>`
Use in Spring WebFlux or reactive pipelines, especially when streaming from asynchronous sources, handling many concurrent downloads, or when backpressure-aware composition matters.

### `InputStreamResource`
Use when you already have a blocking `InputStream` and need a straightforward adapter pattern.

### DataBuffer guidance
Use `DataBuffer` or `Flux<DataBuffer>` when:
- data is produced incrementally
- the source is reactive or asynchronous
- you care about bounded memory and demand-driven flow
- you are integrating with WebFlux/Netty infrastructure

Avoid introducing `Flux<DataBuffer>` just for style if the entire application and data source are blocking MVC code. In that case, `StreamingResponseBody` is often simpler and more maintainable.

## Presentation materials
- Slide deck: `docs/presentation/Large-file-download.pptx`
