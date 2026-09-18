# Graph Report - daechan_ver02  (2026-09-18)

## Corpus Check
- Corpus is ~19,062 words - fits in a single context window. You may not need a graph.

## Summary
- 639 nodes · 1813 edges · 39 communities (30 shown, 9 thin omitted)
- Extraction: 88% EXTRACTED · 12% INFERRED · 0% AMBIGUOUS · INFERRED: 218 edges (avg confidence: 0.8)
- Token cost: 95,454 input · 0 output

## Community Hubs (Navigation)
- Admin Classroom Management
- JWT Auth & Security Filters
- Lecture & Seat Reservation Logic
- Global Exception Handling
- Classroom CRUD & Repository
- Instructor Management API
- Docker Compose Infrastructure
- User Signup & Attendance API
- Blocked Seat DTO/Entity
- Refresh Token Scheduler
- Blocked Seat Response Mapping
- Paging & Admin User Query
- OAuth2 User Detail Service
- Find Username & Verify User
- Lecture Deletion & Transactions
- Reservation Query Response
- User Controller Routes
- My Reservation Query
- Password Reset Flow
- Social Signup Completion
- Instructor Response Mapping
- MVC & JPA Auditing Config
- Custom OAuth2 User Adapter
- Lecture Seat Statistics
- Existing User Migration Completion
- Subject & Lecture Entities
- Seat Reservation Request
- Application Context Test
- Main Application Entrypoint
- Gradle Wrapper Script
- Dev Hikari Pool Config
- Docker Flyway Config
- Env File Import
- Local Flyway Config
- Prod SQL Debug Logging
- Prod Hikari Pool Config
- Tomcat Thread Pool Config

## God Nodes (most connected - your core abstractions)
1. `UserEntity` - 55 edges
2. `UserService` - 40 edges
3. `Lecture` - 33 edges
4. `Seat` - 29 edges
5. `Reservation` - 28 edges
6. `ReservationRepository` - 28 edges
7. `UserRepository` - 28 edges
8. `JwtService` - 27 edges
9. `AdminController` - 23 edges
10. `Classroom` - 22 edges

## Surprising Connections (you probably didn't know these)
- `backend service (docker-compose.docker.yml, prebuilt image)` --semantically_similar_to--> `backend service (docker-compose.yml, built from Dockerfile)`  [INFERRED] [semantically similar]
  docker-compose.docker.yml → docker-compose.yml
- `신규 RDS 인프라` --references--> `dev profile datasource (DEV_DB_URL/USERNAME/PASSWORD)`  [INFERRED]
  docs/adr/0001-dev-prod-env-config.md → src/main/resources/application-dev.yml
- `신규 RDS 인프라` --references--> `prod profile datasource (PROD_DB_URL/USERNAME/PASSWORD)`  [INFERRED]
  docs/adr/0001-dev-prod-env-config.md → src/main/resources/application-prod.yml
- `환경변수 플레이스홀더 전환 결정` --rationale_for--> `dev profile datasource (DEV_DB_URL/USERNAME/PASSWORD)`  [EXTRACTED]
  docs/adr/0001-dev-prod-env-config.md → src/main/resources/application-dev.yml
- `환경변수 플레이스홀더 전환 결정` --rationale_for--> `dev naver oauth2 redirect-uri (DEV_NAVER_REDIRECT_URI)`  [EXTRACTED]
  docs/adr/0001-dev-prod-env-config.md → src/main/resources/application-dev.yml

## Import Cycles
- None detected.

## Hyperedges (group relationships)
- **Multi-Environment Spring Profile Configuration** — src_main_resources_application_profile_active_local, src_main_resources_application_dev_datasource, src_main_resources_application_docker_datasource, src_main_resources_application_local_datasource, src_main_resources_application_prod_datasource [INFERRED 0.85]
- **ADR-0001 Env Placeholder Migration Decision** — docs_adr_0001_dev_prod_env_config_adr0001, docs_adr_0001_dev_prod_env_config_env_placeholder_pattern, src_main_resources_application_dev_datasource, src_main_resources_application_prod_datasource [EXTRACTED 1.00]
- **Docker Compose Backend Deployment Pattern** — docker_compose_docker_backend_service, docker_compose_backend_service, src_main_resources_application_docker_datasource [EXTRACTED 1.00]

## Communities (39 total, 9 thin omitted)

### Community 0 - "Admin Classroom Management"
Cohesion: 0.06
Nodes (45): lombok.extern.slf4j.Slf4j, lombok.RequiredArgsConstructor, org.springframework.security.access.AccessDeniedException, org.springframework.stereotype.Service, org.springframework.web.bind.annotation.RequestMapping, AdminClassroomController, PostMapping, PutMapping (+37 more)

### Community 1 - "JWT Auth & Security Filters"
Cohesion: 0.07
Nodes (43): jakarta.annotation.PostConstruct, jakarta.servlet.FilterChain, jakarta.servlet.http.HttpServletRequest, jakarta.servlet.http.HttpServletResponse, javax.crypto.SecretKey, org.springframework.beans.factory.annotation.Qualifier, org.springframework.context.annotation.Bean, org.springframework.data.web.config.EnableSpringDataWebSupport (+35 more)

### Community 2 - "Lecture & Seat Reservation Logic"
Cohesion: 0.09
Nodes (12): org.springframework.data.jpa.repository.Query, PostMapping, PutMapping, PutMapping, BlockSeatRequest, LectureCreateRequest, LectureUpdateRequest, ReservationUpdateRequest (+4 more)

### Community 3 - "Global Exception Handling"
Cohesion: 0.10
Nodes (15): com.fasterxml.jackson.annotation.JsonInclude, org.springframework.http.ResponseEntity, org.springframework.web.bind.annotation.ExceptionHandler, org.springframework.web.bind.annotation.RestControllerAdvice, org.springframework.web.servlet.resource.NoResourceFoundException, AdminController, DeleteMapping, GetMapping (+7 more)

### Community 4 - "Classroom CRUD & Repository"
Cohesion: 0.11
Nodes (11): org.springframework.data.jpa.repository.JpaRepository, org.springframework.data.jpa.repository.Lock, DeleteMapping, GetMapping, ClassroomDeleteResponse, ClassroomResponse, Classroom, Entity (+3 more)

### Community 5 - "Instructor Management API"
Cohesion: 0.13
Nodes (6): DeleteMapping, GetMapping, PostMapping, InstructorDeleteResponse, InstructorResponse, LectureDetailResponse

### Community 6 - "Docker Compose Infrastructure"
Cohesion: 0.10
Nodes (26): backend service (docker-compose.yml, built from Dockerfile), backend service (docker-compose.docker.yml, prebuilt image), mysql service (docker-compose.docker.yml), seatops-mysql-data volume (docker-compose.docker.yml), mysql service (docker-compose.yml), seatops-mysql-data volume (docker-compose.yml), ADR-0001: dev/prod 환경설정 전환 결정, 자격증명 유출 방지 장치 (+18 more)

### Community 7 - "User Signup & Attendance API"
Cohesion: 0.13
Nodes (10): PostMapping, PutMapping, addGroup, attendanceExistGroup, deleteGroup, passwordGroup, updateGroup, usernameExistGroup (+2 more)

### Community 8 - "Blocked Seat DTO/Entity"
Cohesion: 0.15
Nodes (8): lombok.Getter, lombok.NoArgsConstructor, lombok.Setter, PasswordCheckRequest, ReservationTimeException, SocialProviderType, GOOGLE, NAVER

### Community 9 - "Refresh Token Scheduler"
Cohesion: 0.16
Nodes (9): lombok.AllArgsConstructor, org.springframework.data.jpa.domain.support.AuditingEntityListener, org.springframework.scheduling.annotation.Scheduled, ScheduleConfig, Entity, EntityListeners, Table, RefreshEntity (+1 more)

### Community 10 - "Blocked Seat Response Mapping"
Cohesion: 0.17
Nodes (7): BlockedSeat, Entity, Table, Entity, Table, Seat, BlockedSeatRepository

### Community 11 - "Paging & Admin User Query"
Cohesion: 0.21
Nodes (8): org.springframework.data.domain.Page, org.springframework.data.domain.Pageable, org.springframework.data.domain.Sort, org.springframework.data.jpa.repository.Modifying, Entity, EntityListeners, Table, UserEntity

### Community 12 - "OAuth2 User Detail Service"
Cohesion: 0.23
Nodes (4): org.springframework.security.core.userdetails.UserDetailsService, org.springframework.security.oauth2.client.userinfo.DefaultOAuth2UserService, AdminUserResponse, UserService

### Community 13 - "Find Username & Verify User"
Cohesion: 0.18
Nodes (4): FindUsernameRequest, VerifyExistingUserRequest, FindUsernameResponse, VerifyExistingUserResponse

### Community 14 - "Lecture Deletion & Transactions"
Cohesion: 0.17
Nodes (4): org.springframework.security.core.userdetails.UserDetails, org.springframework.transaction.annotation.Transactional, LectureDeleteResponse, Override

### Community 15 - "Reservation Query Response"
Cohesion: 0.22
Nodes (5): lombok.Builder, org.springframework.web.bind.annotation.GetMapping, ReservationResponse, LectureWithSeatResponse, SeatStatusResponse

### Community 16 - "User Controller Routes"
Cohesion: 0.15
Nodes (7): DeleteMapping, GetMapping, PatchMapping, RequestMapping, RestController, UserController, UserResponseDTO

### Community 17 - "My Reservation Query"
Cohesion: 0.21
Nodes (5): GetMapping, MyReservationResponse, Entity, Table, Reservation

### Community 18 - "Password Reset Flow"
Cohesion: 0.22
Nodes (3): PasswordResetRequest, PasswordVerifyRequest, PasswordResetResponse

### Community 19 - "Social Signup Completion"
Cohesion: 0.24
Nodes (3): org.springframework.security.oauth2.client.userinfo.OAuth2UserRequest, SocialSignupInfoRequest, SocialSignupResponse

### Community 20 - "Instructor Response Mapping"
Cohesion: 0.22
Nodes (5): InstructorUpdateResponse, Instructor, Entity, Table, InstructorRepository

### Community 21 - "MVC & JPA Auditing Config"
Cohesion: 0.31
Nodes (7): org.springframework.context.annotation.Configuration, org.springframework.data.jpa.repository.config.EnableJpaAuditing, org.springframework.web.servlet.config.annotation.CorsRegistry, org.springframework.web.servlet.config.annotation.WebMvcConfigurer, JpaAuditingConfig, Override, MvcConfig

### Community 22 - "Custom OAuth2 User Adapter"
Cohesion: 0.39
Nodes (4): org.springframework.security.core.GrantedAuthority, org.springframework.security.oauth2.core.user.OAuth2User, CustomOAuth2User, Override

### Community 23 - "Lecture Seat Statistics"
Cohesion: 0.25
Nodes (4): LectureSeatStatsResponse, Entity, Table, Lecture

### Community 25 - "Subject & Lecture Entities"
Cohesion: 0.29
Nodes (4): Entity, Table, Subject, SubjectRepository

### Community 27 - "Application Context Test"
Cohesion: 0.60
Nodes (3): org.junit.jupiter.api.Test, org.springframework.boot.test.context.SpringBootTest, DeachanApplicationTests

### Community 28 - "Main Application Entrypoint"
Cohesion: 0.60
Nodes (3): org.springframework.boot.autoconfigure.SpringBootApplication, org.springframework.scheduling.annotation.EnableScheduling, DeachanApplication

### Community 29 - "Gradle Wrapper Script"
Cohesion: 0.83
Nodes (3): gradlew script, die(), warn()

## Knowledge Gaps
- **25 isolated node(s):** `usernameExistGroup`, `attendanceExistGroup`, `addGroup`, `passwordGroup`, `updateGroup` (+20 more)
  These have ≤1 connection - possible missing edges or undocumented components.
- **9 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `UserEntity` connect `Paging & Admin User Query` to `Admin Classroom Management`, `Lecture & Seat Reservation Logic`, `User Signup & Attendance API`, `Blocked Seat DTO/Entity`, `Refresh Token Scheduler`, `Blocked Seat Response Mapping`, `OAuth2 User Detail Service`, `Find Username & Verify User`, `Lecture Deletion & Transactions`, `Reservation Query Response`, `User Controller Routes`, `My Reservation Query`, `Password Reset Flow`, `Social Signup Completion`, `Existing User Migration Completion`?**
  _High betweenness centrality (0.081) - this node is a cross-community bridge._
- **Why does `JwtService` connect `JWT Auth & Security Filters` to `Admin Classroom Management`, `Refresh Token Scheduler`, `OAuth2 User Detail Service`?**
  _High betweenness centrality (0.058) - this node is a cross-community bridge._
- **Why does `UserService` connect `OAuth2 User Detail Service` to `Admin Classroom Management`, `JWT Auth & Security Filters`, `Global Exception Handling`, `User Signup & Attendance API`, `Find Username & Verify User`, `Lecture Deletion & Transactions`, `User Controller Routes`, `Password Reset Flow`, `Social Signup Completion`, `Existing User Migration Completion`?**
  _High betweenness centrality (0.055) - this node is a cross-community bridge._
- **What connects `usernameExistGroup`, `attendanceExistGroup`, `addGroup` to the rest of the system?**
  _25 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `Admin Classroom Management` be split into smaller, more focused modules?**
  _Cohesion score 0.05929989550679206 - nodes in this community are weakly interconnected._
- **Should `JWT Auth & Security Filters` be split into smaller, more focused modules?**
  _Cohesion score 0.06597819850831899 - nodes in this community are weakly interconnected._
- **Should `Lecture & Seat Reservation Logic` be split into smaller, more focused modules?**
  _Cohesion score 0.08970099667774087 - nodes in this community are weakly interconnected._