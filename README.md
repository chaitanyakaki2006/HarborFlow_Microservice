# HarborFlow Operations — Automated Port Logistics & Container Yard Management System

PS049 — 24SDCS03A SOA Programming and Microservices | Team PS49-S-56-02

## Modules

| Module | Port | Purpose |
|---|---|---|
| `eureka-server` | 8761 | Service registry (Netflix Eureka) |
| `api-gateway` | 8080 | Single entry point, JWT validation, dynamic routing, load balancing |
| `auth-service` | 8081 | User registration/login, issues JWT tokens |
| `carrier-service` | 8082 | CRUD for carriers/vessels |
| `container-service` | 8084 | Container registry CRUD + check-in workflow (calls yard-service) |
| `yard-service` | 8083 | Yard slot allocation/release |
| `gate-service` | 8085 | Gate entry/exit logging (calls container-service) |

Each service that owns data uses its **own local PostgreSQL database** (database-per-service pattern), configured in that service's `application.properties`. Create these empty databases in your local PostgreSQL (port 5432) before starting the services — Hibernate (`ddl-auto=update`) creates the tables automatically:

| Service | Database name |
|---|---|
| `auth-service` | `authservice-port` |
| `carrier-service` | `carrierservice-port` |
| `container-service` | `containerservice-port` |
| `gate-service` | `gateservice-port` |
| `yard-service` | `yard-service-port` |

Default credentials in each `application.properties` are `postgres` / `postgres` — change `spring.datasource.username` / `spring.datasource.password` to match your local PostgreSQL. `eureka-server` and `api-gateway` are stateless and have no database.

## Prerequisites

- JDK 17+
- Maven 3.9+
- Internet access (first build downloads Spring Boot / Spring Cloud dependencies from Maven Central)

## Build

From each module folder (or set up a parent `pom.xml` with `<modules>` if you want a single-command build):

```bash
cd eureka-server && mvn clean install -DskipTests && cd ..
cd auth-service && mvn clean install -DskipTests && cd ..
cd carrier-service && mvn clean install -DskipTests && cd ..
cd yard-service && mvn clean install -DskipTests && cd ..
cd container-service && mvn clean install -DskipTests && cd ..
cd gate-service && mvn clean install -DskipTests && cd ..
cd api-gateway && mvn clean install -DskipTests && cd ..
```

## Run order (important)

1. **eureka-server** — `cd eureka-server && mvn spring-boot:run` → dashboard at http://localhost:8761
2. **auth-service**, **carrier-service**, **yard-service**, **container-service**, **gate-service** (any order, each in its own terminal) — `mvn spring-boot:run`
3. **api-gateway** — `cd api-gateway && mvn spring-boot:run`

Wait ~30s after starting each service for it to register with Eureka before hitting it through the gateway.

## Running tests

```bash
cd carrier-service && mvn test
cd yard-service && mvn test
```

Includes Mockito-based unit tests (service layer) and a Spring Boot `@SpringBootTest` + MockMvc integration test (full CRUD flow against the local PostgreSQL database).

## End-to-end demo flow (via API Gateway, port 8080)

```bash
# 1. Register a user
curl -X POST http://localhost:8080/api/auth/register \
  -H "Content-Type: application/json" \
  -d '{"username":"gateops1","password":"Pass@123","role":"GATE_STAFF"}'

# Response includes a JWT "token" — export it:
export TOKEN="<paste token here>"

# 2. Create a carrier
curl -X POST http://localhost:8080/api/carriers \
  -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  -d '{"carrierName":"Maersk","carrierCode":"MAEU","vesselName":"Maersk Edinburgh"}'

# 3. Register a container against that carrier (use returned carrier id)
curl -X POST http://localhost:8080/api/containers \
  -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  -d '{"containerCode":"MSCU1234567","containerType":"40FT","carrierId":1}'

# 4. Create a yard slot
curl -X POST http://localhost:8080/api/yard/slots \
  -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  -d '{"slotCode":"BLOCK-A-01","block":"A"}'

# 5. Simulate gate entry -> triggers container check-in -> triggers yard allocation
curl -X POST "http://localhost:8080/api/gate/entry?vehicleNumber=AP39TR1234&containerCode=MSCU1234567" \
  -H "Authorization: Bearer $TOKEN"

# 6. Verify container now shows an assigned yard slot
curl http://localhost:8080/api/containers -H "Authorization: Bearer $TOKEN"
```

Requests without a valid `Authorization: Bearer <token>` header are rejected with `401 Unauthorized` by the API Gateway's `JwtAuthenticationFilter` before ever reaching a backend service.

## What's implemented vs. planned (per rubric tasks)

Done in this skeleton:
- ✅ Microservices for carrier, container, yard, gate (+ auth) — separate Spring Boot apps, own DBs
- ✅ JWT-based authentication (auth-service issues, api-gateway validates)
- ✅ CRUD APIs for container registry
- ✅ Container check-in and yard placement workflow (Gate → Container → Yard, via Feign + Eureka)
- ✅ Yard slot updates (allocate/release)
- ✅ API Gateway routing (Spring Cloud Gateway, `lb://` service ids)
- ✅ Service discovery (Eureka)
- ✅ Client-side load balancing (Spring Cloud LoadBalancer, used automatically by Feign/`lb://` routes)
- ✅ Sample unit tests (Mockito) and integration tests (MockMvc + Spring context)

Planned for later reviews:
- ⏳ Docker Compose for PostgreSQL + services
- ⏳ Config Server for externalized configuration
- ⏳ Circuit breaker (Resilience4j) around inter-service calls
- ⏳ Event-driven updates (Kafka/RabbitMQ) between gate/container/yard
- ⏳ Full CI test suite + Dockerized deployment + end-to-end validation
