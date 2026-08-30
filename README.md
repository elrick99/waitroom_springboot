# Salle d'attente — Backend

Backend SaaS multi-tenant de gestion de salle d'attente et de files d'attente, destiné à des
établissements de nature variée (banques, cliniques, administrations, centres de services...).
Un établissement peut définir plusieurs services, guichets, agents et écrans d'affichage ; les
données de chaque établissement sont strictement isolées de celles des autres.

## Sommaire

- [Présentation](#présentation)
- [Architecture](#architecture)
- [Stack technique](#stack-technique)
- [Prérequis](#prérequis)
- [Installation](#installation)
- [Configuration](#configuration)
- [Lancement](#lancement)
- [Docker / Docker Compose](#docker--docker-compose)
- [Migrations (Flyway)](#migrations-flyway)
- [Tests](#tests)
- [Swagger / OpenAPI](#swagger--openapi)
- [WebSocket](#websocket)
- [Structure du projet](#structure-du-projet)
- [État du projet et limitations connues](#état-du-projet-et-limitations-connues)

> **Vous voulez déboguer le projet vous-même, étape par étape ?** Voir
> [`GUIDE_ETAPES_DEBUG.md`](./GUIDE_ETAPES_DEBUG.md) : chaque brique (schéma, sécurité, tickets,
> concurrence, erreurs, isolation multi-tenant, tests...) y est expliquée avec les fichiers
> concernés et des commandes concrètes (curl, psql, mvn) pour l'isoler et la vérifier.

## Présentation

Le backend expose une API REST (JWT) et un flux temps réel (STOMP/WebSocket) consommables par
une application web, une application mobile/tablette et des écrans d'affichage en salle d'attente.
Fonctionnalités principales :

- Gestion multi-tenant des établissements, services, guichets et files d'attente.
- Génération thread-safe des numéros de ticket (préfixe par service, remise à zéro
  quotidienne/mensuelle/jamais, configurable).
- Sélection automatique et verrouillée du prochain ticket (priorité URGENT > PRIORITY dû
  (ratio configurable) > FIFO), sûre sous forte concurrence (plusieurs guichets simultanés).
- Machine à états du ticket (WAITING → CALLED → IN_SERVICE → COMPLETED, avec NO_SHOW,
  CANCELLED et transfert entre services en conservant l'identité et l'historique du ticket).
- Rendez-vous avec conversion en ticket à l'arrivée du client.
- RBAC dynamique : 6 rôles fixes (SUPER_ADMIN, ADMIN, MANAGER, AGENT, RECEPTIONIST, DISPLAY)
  dont les permissions par défaut sont surchargeables par organisation.
- Diffusion temps réel des événements (ticket appelé, file mise à jour, statut de guichet...)
  via STOMP/WebSocket, authentifié et isolé par organisation.
- Statistiques globales / par service / par agent, filtrables par période.
- Audit des actions importantes.

## Architecture

Monolithe modulaire, stateless, multi-tenant à isolation logique (chaque table métier porte un
`organization_id`, filtré côté service — jamais fourni tel quel par le client). Communication
interne découplée via une abstraction de notification multi-canal et un publisher d'événements
temps réel dédié. Voir [Structure du projet](#structure-du-projet) pour le détail des modules.

Choix techniques notables (voir le code pour le détail) :

- **Génération des tickets** : compteur par service/période verrouillé (`SELECT ... FOR UPDATE`),
  jamais de séquence PostgreSQL native (incompatible avec la remise à zéro par service en
  multi-tenant).
- **Appel du prochain ticket** : `SELECT ... FOR UPDATE SKIP LOCKED` sur le ticket sélectionné —
  deux guichets qui appellent "suivant" en même temps n'obtiennent jamais le même ticket.
- **Recalcul de la position dans la file** : une seule requête `UPDATE` atomique (CTE +
  `ROW_NUMBER()` + `FOR UPDATE SKIP LOCKED`), plutôt qu'un cycle lire/modifier/écrire par entité
  JPA — ce dernier pattern a été testé et provoque des conflits de verrouillage puis des
  deadlocks Postgres sous forte concurrence (voir les tests d'intégration).
- **Multi-tenant** : `organizationId` toujours dérivé du token authentifié (JWT ou token
  d'écran), jamais de la requête du client (voir `security.OrganizationScope`).

## Stack technique

Java 21 · Spring Boot 3.3 (Web, Data JPA, Security, Validation, WebSocket) · PostgreSQL 16 ·
Flyway · JWT (JJWT) · springdoc-openapi (Swagger) · Maven · JUnit 5 / Mockito / Testcontainers ·
Docker / Docker Compose · Lombok.

## Prérequis

- **JDK 21** (le JDK doit être exactement la version 21 — les JDK plus récents, ex. 26, sont
  incompatibles avec l'annotation processor de Lombok utilisé par ce projet). Sous macOS :
  `brew install openjdk@21` puis pointer `JAVA_HOME` dessus.
- **Maven 3.9+** (`brew install maven` si absent).
- **PostgreSQL 16** pour un lancement local hors Docker (`brew install postgresql@16`), ou
  **Docker** (voir plus bas) pour tout faire tourner en conteneurs.
- **Docker** (avec le plugin `compose`) pour `docker-compose.yml`. Sur macOS sans Docker Desktop,
  [colima](https://github.com/abiosoft/colima) est une alternative légère
  (`brew install colima docker docker-compose`, puis `colima start`).

## Installation

```bash
git clone <url-du-dépôt>
cd gestattente
cp .env.example .env   # puis éditer .env avec de vraies valeurs (jamais commit .env)
mvn -DskipTests package
```

## Configuration

Toute la configuration sensible passe par des variables d'environnement (jamais de secret en
dur dans le code ou versionné). Voir `.env.example` pour la liste complète :

| Variable | Description |
|---|---|
| `DATABASE_URL` | URL JDBC PostgreSQL (ex. `jdbc:postgresql://localhost:5432/waitingroom`) |
| `DATABASE_USERNAME` / `DATABASE_PASSWORD` | Identifiants PostgreSQL |
| `JWT_SECRET` | Secret de signature des JWT (obligatoire, aucune valeur par défaut) |
| `JWT_ACCESS_EXPIRATION_MS` | Durée de vie de l'access token (défaut 900000 = 15 min) |
| `JWT_REFRESH_EXPIRATION_MS` | Durée de vie du refresh token (défaut 604800000 = 7 j) |
| `CORS_ALLOWED_ORIGINS` | Origines autorisées, séparées par des virgules |
| `SERVER_PORT` | Port HTTP (défaut 8080) |

Profils Spring (`SPRING_PROFILES_ACTIVE`) :

- `dev` (défaut) — logs verbeux, valeurs par défaut pratiques pour un PostgreSQL local.
- `docker` — utilisé par `docker-compose.yml`, aucune valeur par défaut sur les secrets.

`ddl-auto` est toujours `validate` (jamais `create`) : le schéma est intégralement piloté par
les migrations Flyway.

## Lancement

En local, avec un PostgreSQL déjà démarré (créer au préalable la base/l'utilisateur si besoin) :

```bash
export JWT_SECRET="un-secret-de-developpement-suffisamment-long"
export DATABASE_URL="jdbc:postgresql://localhost:5432/waitingroom"
export DATABASE_USERNAME="waitingroom"
export DATABASE_PASSWORD="waitingroom"
mvn spring-boot:run
```

L'application démarre sur `http://localhost:8080`, exécute automatiquement les migrations
Flyway au démarrage, puis expose l'API REST et l'endpoint WebSocket `/ws`.

## Docker / Docker Compose

```bash
cp .env.example .env   # éditer DATABASE_PASSWORD et JWT_SECRET
docker compose up --build
```

Démarre PostgreSQL (`db`) et l'application (`app`, exposée sur `:8080`), `app` attend que `db`
soit healthy avant de démarrer. Le `Dockerfile` est un build multi-stage (Maven → JRE Alpine),
l'image finale tourne avec un utilisateur non-root.

```bash
docker compose down -v   # arrêt + suppression des volumes (données de test uniquement)
```

## Migrations (Flyway)

Les migrations vivent dans `src/main/resources/db/migration/` (`V1__...` à `V9__...`) : schéma
complet (organisations, utilisateurs, RBAC dynamique, services/guichets/files, tickets +
séquences + transferts, rendez-vous, notifications/écrans, audit) puis seed des permissions par
défaut par rôle. Elles s'exécutent automatiquement au démarrage de l'application — aucune action
manuelle requise.

## Tests

```bash
mvn test
```

- **Tests unitaires** (Mockito, sans base de données) : machine à états des tickets, sélection
  du prochain ticket (priorité/ratio), génération des numéros de ticket, RBAC dynamique,
  statistiques.
- **Tests d'intégration** (Testcontainers, vraie base PostgreSQL éphémère) : inscription/
  connexion/JWT de bout en bout ; un test de concurrence qui fait appeler simultanément
  plusieurs guichets sur la même file et vérifie qu'aucun ticket n'est jamais attribué deux
  fois ; et `OrganizationScopeIntegrationTest`, qui crée deux organisations réelles et vérifie
  qu'aucun endpoint `/.../{id}` (lecture ou mutation) n'est accessible d'une organisation à
  l'autre — 404 systématique côté attaquant, 200 côté propriétaire légitime.

Les tests d'intégration nécessitent un runtime Docker fonctionnel (Docker Desktop ou colima,
voir [Prérequis](#prérequis)) : Testcontainers y démarre un conteneur PostgreSQL éphémère par
run de tests.

## Swagger / OpenAPI

Une fois l'application démarrée :

- Interface interactive : `http://localhost:8080/swagger-ui.html`
- Spec brute (JSON) : `http://localhost:8080/v3/api-docs`

Chaque endpoint est documenté (résumé, description, permission requise). Deux schémas
d'authentification sont déclarés dans la spec : `bearerAuth` (JWT, comptes humains) et
`displayToken` (en-tête `X-Display-Token`, écrans d'affichage). Utiliser le bouton "Authorize"
de Swagger UI pour tester les endpoints protégés.

Les réponses d'erreur standard (`ErrorResponse`, produites par le `GlobalExceptionHandler`) sont
documentées automatiquement sur chaque endpoint par `ErrorResponseOperationCustomizer`, sans
annotation répétée sur chacune des méthodes de contrôleur : 401/403 sur tout endpoint sécurisé,
404 sur tout endpoint avec une variable de chemin, 400 sur tout endpoint avec un corps ou des
paramètres de requête, 409 sur tout endpoint mutateur (POST/PUT/PATCH/DELETE), 500 partout.

## WebSocket

Endpoint STOMP : `ws://localhost:8080/ws` (fallback SockJS disponible sur le même chemin).
L'authentification se fait à la frame `CONNECT` via un en-tête `Authorization: Bearer <JWT>` —
pas au niveau du handshake HTTP. Chaque `SUBSCRIBE` est vérifié : impossible de s'abonner à un
topic d'une autre organisation.

Topics disponibles :

```
/topic/organization/{organizationId}/display
/topic/queue/{queueId}
/topic/counter/{counterId}
```

Types d'événements diffusés : `TICKET_CREATED`, `TICKET_CALLED`, `TICKET_RECALLED`,
`TICKET_STARTED`, `TICKET_COMPLETED`, `TICKET_CANCELLED`, `TICKET_NO_SHOW`,
`TICKET_TRANSFERRED`, `QUEUE_UPDATED`, `COUNTER_STATUS_CHANGED`, `DISPLAY_MESSAGE`.

## Structure du projet

```
src/main/java/com/gestattente/waitingroom/
│
├── config/            Spring Security, WebSocket, OpenAPI, scheduling...
├── security/           JWT, token d'écran, RBAC (@RequiresPermission), isolation multi-tenant
├── common/
│   ├── exception/      Exceptions métier (mappées vers des codes HTTP)
│   ├── response/       Enveloppe standard des réponses API (ApiResponse, PageResponse)
│   ├── enums/          Enums partagés entre modules
│   └── event/           Événements temps réel (RealtimeEventPublisher)
│
├── auth/               Inscription, connexion, tokens, RBAC dynamique
├── organization/        Établissements (tenants)
├── user/                Utilisateurs
├── service/             Services métier (Accueil, Caisse...) — entité ServiceOffering
├── counter/              Guichets
├── queue/                Files d'attente
├── ticket/               Cycle de vie du ticket, génération de numéros, sélection, transferts
├── appointment/          Rendez-vous
├── notification/         Abstraction multi-canal (WebSocket/SMS/e-mail/WhatsApp)
├── display/               Écrans d'affichage
├── statistics/            Statistiques
└── audit/                 Journal d'audit
```

Chaque module métier suit la même séparation : `controller` / `service` / `repository` /
`entity` / `dto` / `mapper`. Les entités JPA ne sont jamais exposées directement par l'API — les
controllers ne manipulent que des DTO (records Java).

## État du projet et limitations connues

Ce backend a été construit et validé étape par étape (schéma, entités, services métier,
sécurité, temps réel, tests, Docker, documentation), avec vérification en conditions réelles à
chaque étape (base PostgreSQL réelle, appels HTTP réels, tests de concurrence réels).

Les deux points précédemment identifiés comme restant à traiter sont désormais résolus :

- **Gestion centralisée des erreurs** (`@RestControllerAdvice`) : `GlobalExceptionHandler`
  convertit toute exception métier ou technique en réponse JSON structurée (`ErrorResponse`)
  avec le bon statut HTTP (400/401/403/404/409/500), sans jamais exposer de stacktrace au client.
- **Vérification systématique de l'appartenance à l'organisation sur les endpoints par ID** :
  chaque endpoint `GET/PUT/PATCH/DELETE /.../{id}` (et les actions par ID comme `call-next`,
  `login-agent`, `check-in`...) charge d'abord la ressource puis appelle
  `OrganizationScope.verify(currentUser, resourceOrganizationId)` avant de la renvoyer ou de la
  modifier — un accès cross-organisation renvoie 404 (jamais 403, pour ne pas confirmer
  l'existence de la ressource dans une autre organisation). Vérifié par des tests d'accès
  croisé en conditions réelles (deux organisations distinctes, tentative d'accès de l'une à
  l'autre sur `organizations`, `users`, `services`, `counters`, `queues`, `tickets`,
  `appointments` et `displays`).
