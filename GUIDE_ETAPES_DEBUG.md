# Guide des étapes de développement — debug manuel

Ce document complète `README.md` (qui explique **comment lancer** le projet) en expliquant
**comment il a été construit, brique par brique**, et surtout **comment vérifier/déboguer chaque
brique vous-même**, indépendamment des autres. Chaque étape indique : ce qui a été fait, pourquoi,
les fichiers concernés, et une checklist de commandes concrètes (curl, psql, mvn, docker) pour
isoler un problème.

Convention utilisée partout dans ce document : `BASE=http://localhost:8080/api/v1`.

## Sommaire

- [Étape 0 — Environnement](#étape-0--environnement)
- [Étape 1 — Schéma de base de données (Flyway)](#étape-1--schéma-de-base-de-données-flyway)
- [Étape 2 — Entités JPA et modèle multi-tenant](#étape-2--entités-jpa-et-modèle-multi-tenant)
- [Étape 3 — Sécurité : JWT, token d'écran, RBAC](#étape-3--sécurité--jwt-token-décran-rbac)
- [Étape 4 — Organisations et authentification](#étape-4--organisations-et-authentification)
- [Étape 5 — Utilisateurs](#étape-5--utilisateurs)
- [Étape 6 — Services et files d'attente](#étape-6--services-et-files-dattente)
- [Étape 7 — Guichets (counters)](#étape-7--guichets-counters)
- [Étape 8 — Tickets : cœur métier et concurrence](#étape-8--tickets--cœur-métier-et-concurrence)
- [Étape 9 — Rendez-vous (appointments)](#étape-9--rendez-vous-appointments)
- [Étape 10 — Écrans d'affichage (displays)](#étape-10--écrans-daffichage-displays)
- [Étape 11 — Journal d'audit](#étape-11--journal-daudit)
- [Étape 12 — Statistiques](#étape-12--statistiques)
- [Étape 13 — Temps réel (WebSocket/STOMP)](#étape-13--temps-réel-websocketstomp)
- [Étape 14 — Gestion centralisée des erreurs](#étape-14--gestion-centralisée-des-erreurs)
- [Étape 15 — Isolation multi-tenant sur les endpoints /{id}](#étape-15--isolation-multi-tenant-sur-les-endpoints-id)
- [Étape 16 — Documentation Swagger/OpenAPI](#étape-16--documentation-swaggeropenapi)
- [Étape 17 — Tests automatisés](#étape-17--tests-automatisés)
- [Étape 18 — Docker / déploiement](#étape-18--docker--déploiement)
- [Annexe A — Référence complète des endpoints](#annexe-a--référence-complète-des-endpoints)
- [Annexe B — Incidents rencontrés pendant le développement](#annexe-b--incidents-rencontrés-pendant-le-développement)
- [Annexe C — Recettes de debug générales](#annexe-c--recettes-de-debug-générales)

---

## Étape 0 — Environnement

**But** : avoir une base PostgreSQL réelle et un JDK compatible avant de toucher au code.

### Piège n°1 : la version du JDK

Lombok (génération de `getId()`, `getOrganizationId()`, etc. sur toutes les entités) ne
fonctionne pas avec un JDK trop récent (JDK 26 testé et cassé sur cette machine : erreurs
`cannot find symbol` sur des getters pourtant générés par `@Data`/`@Getter`). **Le projet doit
être compilé avec JDK 21**, jamais avec la version « par défaut » de la machine si elle diffère.

```bash
# Vérifier la version active
java -version

# Si ce n'est pas du 21, installer et épingler explicitement pour CHAQUE commande mvn :
brew install openjdk@21
export JAVA_HOME="/usr/local/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home"
mvn -version   # doit afficher "21.x" dans la ligne Java version
```

Si une commande `mvn` échoue avec des erreurs Lombok bizarres (getters/setters introuvables sur
des classes qui ont bien `@Getter`/`@Setter`/`@Data`), **c'est presque toujours ça** : vérifier
`echo $JAVA_HOME` avant de chercher plus loin.

### Piège n°2 : PostgreSQL local (mode `dev`, hors Docker)

```bash
brew services start postgresql@16
# Sur macOS, si erreur "postmaster became multithreaded during startup" :
export LC_ALL="en_US.UTF-8"
brew services restart postgresql@16

pg_isready                                            # doit répondre "accepting connections"
psql -U "$USER" -d postgres -c "SELECT 1"             # doit répondre "1"
```

Créer le rôle et la base si absents (le username/password par défaut du profil `dev` sont
`waitingroom`/`waitingroom`, voir `application-dev.yml`) :

```bash
psql -U "$USER" -d postgres -c "CREATE ROLE waitingroom LOGIN PASSWORD 'waitingroom';"
psql -U "$USER" -d postgres -c "CREATE DATABASE waitingroom OWNER waitingroom;"
```

### Piège n°3 : Docker pour les tests d'intégration (Testcontainers)

Les tests d'intégration (`mvn test`) démarrent un vrai PostgreSQL éphémère via Testcontainers —
il faut un runtime Docker. Sur cette machine, c'est **colima** (substitut de Docker Desktop) :

```bash
colima start                                          # si pas déjà démarré
colima status                                          # doit dire "colima is running"
export DOCKER_HOST="unix:///Users/$USER/.colima/default/docker.sock"
export TESTCONTAINERS_RYUK_DISABLED=true              # obligatoire avec colima, voir Annexe B
docker ps                                               # doit répondre sans erreur
```

`TESTCONTAINERS_RYUK_DISABLED=true` est nécessaire car le conteneur "Ryuk" (nettoyage
automatique des conteneurs de test) échoue à démarrer sur colima (bind-mount du socket Docker non
supporté par la VM colima). Conséquence acceptée : les conteneurs de test ne sont pas nettoyés
automatiquement en fin de run — les arrêter/purger de temps en temps avec `docker system prune`.

### Récapitulatif des commandes à lancer AVANT tout le reste

```bash
export JAVA_HOME="/usr/local/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home"
export LC_ALL="en_US.UTF-8"
brew services start postgresql@16
colima start
export DOCKER_HOST="unix:///Users/$USER/.colima/default/docker.sock"
export TESTCONTAINERS_RYUK_DISABLED=true
```

---

## Étape 1 — Schéma de base de données (Flyway)

**But** : un schéma normalisé, multi-tenant (`organization_id` sur chaque table métier), avec
contraintes SQL (`CHECK`, `UNIQUE`) qui font office de première ligne de défense — même un bug
applicatif ne peut pas insérer un statut invalide ou dupliquer un code.

**Fichiers** : `src/main/resources/db/migration/V1__*.sql` à `V9__*.sql`. Flyway les applique
dans l'ordre au démarrage (`spring.flyway.enabled: true` dans `application.yml`), et
`ddl-auto: validate` (jamais `create`/`update`) : Hibernate vérifie juste que les entités JPA
correspondent au schéma, il ne le modifie jamais lui-même.

| Migration | Contenu |
|---|---|
| `V1` | `organizations` (tenant racine, `code` unique, `status` CHECK ACTIVE/SUSPENDED/INACTIVE/ARCHIVED) |
| `V2` | `users` (rôle CHECK, `chk_users_org_required` : SUPER_ADMIN sans organisation, tous les autres avec), `refresh_tokens`, `password_reset_tokens` |
| `V3` | `permissions` + `role_permissions` (RBAC dynamique, voir Étape 3) |
| `V4` | `services`, `counters` (`uq_counters_current_agent` : un agent = un guichet max), `counter_services`, `queues` (1 file par service) |
| `V5` | `ticket_sequences`, `tickets` (`version` pour le verrouillage optimiste), `ticket_transfers` |
| `V6` | `appointments`, referme la FK circulaire `tickets.appointment_id -> appointments.id` ouverte en V5 |
| `V7` | `notifications`, `displays` (token hashé, jamais en clair), `display_services` |
| `V8` | `audit_logs` |
| `V9` | Seed des `permissions` + `role_permissions` par défaut (mapping global, `organization_id IS NULL`) |

### Comment déboguer cette couche

```bash
# Rejouer les migrations depuis zéro sur une base vide (⚠️ détruit les données existantes) :
psql -U "$USER" -d postgres -c "DROP DATABASE IF EXISTS waitingroom;"
psql -U "$USER" -d postgres -c "CREATE DATABASE waitingroom OWNER waitingroom;"
# puis démarrer l'appli (Étape 4) : Flyway applique V1..V9 automatiquement au boot.

# Vérifier l'état Flyway (quelle version est appliquée) :
psql -U waitingroom -d waitingroom -c "SELECT version, description, success FROM flyway_schema_history ORDER BY installed_rank;"

# Lister les tables et vérifier qu'elles sont toutes là :
psql -U waitingroom -d waitingroom -c "\dt"

# Inspecter une contrainte précise (ex: pourquoi une insertion est rejetée) :
psql -U waitingroom -d waitingroom -c "\d+ tickets"
```

**Symptôme → cause probable :**
- `Schema-validation: missing table` au boot → une migration n'est pas allée au bout (voir
  `flyway_schema_history`, colonne `success = f`) ou la base n'est pas celle attendue
  (`DATABASE_URL`/`DATABASE_NAME` mal positionnés).
- `Flyway checksum mismatch` → un fichier `V*.sql` déjà appliqué a été modifié après coup. Ne
  **jamais** éditer une migration déjà jouée ; en créer une nouvelle (`V10__*.sql`). En dev, on
  peut aussi repartir d'une base vide (commande ci-dessus).
- Une contrainte `CHECK` bloque une requête applicative → c'est voulu, le message Postgres cite
  le nom de la contrainte (`chk_users_org_required`, etc.), à chercher dans la migration.

---

## Étape 2 — Entités JPA et modèle multi-tenant

**But** : mapper le schéma sans jamais exposer les entités JPA au client (toujours passer par un
DTO/record), et matérialiser la contrainte multi-tenant au niveau du code, pas seulement de la
base.

**Fichiers** : `common/entity/BaseEntity.java` (classe `@MappedSuperclass`, id `UUID` généré via
`GenerationType.UUID`, `equals`/`hashCode` basés sur l'id), puis un `entity/*.java` par module
(19 entités au total). Chaque entité tenant-scopée porte un champ `organizationId` (UUID simple,
**pas** une association JPA `@ManyToOne` — volontaire, pour éviter le chargement en cascade
d'objets d'autres organisations et garder les requêtes explicites).

### Comment déboguer cette couche

```bash
# Voir le SQL réellement exécuté par Hibernate (profil dev, déjà activé) :
grep "Hibernate:" logs applicatifs   # ou lire la console si l'app tourne en premier plan

# Erreur "Schema-validation: wrong column type" au boot → l'entité et la migration ont divergé.
# Comparer précisément :
psql -U waitingroom -d waitingroom -c "\d+ <nom_table>"
# avec les annotations @Column de l'entité correspondante dans src/main/java/.../entity/*.java
```

**Piège classique** : ajouter un champ à une entité sans créer la migration Flyway
correspondante → `Schema-validation: missing column` au boot. La règle du projet est stricte :
**toute modification de schéma passe par un nouveau fichier `V<N>__description.sql`**, jamais par
`ddl-auto: update`.

---

## Étape 3 — Sécurité : JWT, token d'écran, RBAC

**But** : deux mécanismes d'authentification en parallèle (comptes humains vs écrans
d'affichage), plus un RBAC dynamique stocké en base (pas des rôles Spring Security statiques).

**Fichiers** (`security/`) :
- `JwtService.java` — génération/validation des JWT (bibliothèque JJWT).
- `JwtAuthenticationFilter.java` — `OncePerRequestFilter` qui lit `Authorization: Bearer <jwt>`,
  peuple le `SecurityContext` avec un `CurrentUser` (record `userId, organizationId, role,
  email` — **jamais** construit à partir d'un id fourni par le client, toujours extrait du JWT
  signé).
- `DisplayTokenAuthenticationFilter.java` — lit l'en-tête `X-Display-Token`, le hash en SHA-256
  (`TokenHasher.java`) et le compare à `displays.access_token_hash` en base. Utilisé par les
  écrans (rôle `DISPLAY`), en parallèle du JWT.
- `RequiresPermission.java` (annotation) + `PermissionAspect.java` (AOP, intercepte chaque
  méthode annotée) — vérifie que le rôle du `CurrentUser` a bien la permission demandée, en
  interrogeant `role_permissions` (avec surcharge par organisation si elle existe, sinon mapping
  global `organization_id IS NULL`).
- `OrganizationScope.java` — `resolve()` (endpoints liste/création : force l'organisation du
  token, ou exige un paramètre explicite pour un SUPER_ADMIN) et `verify()` (endpoints par id :
  404 si la ressource chargée n'appartient pas à l'organisation de l'appelant — voir Étape 15).
- `config/SecurityConfig.java` — chaîne de filtres, endpoints publics explicites, CORS.

### Comment déboguer cette couche

```bash
# 401 inattendu sur un endpoint que vous pensiez public :
# → vérifier SecurityConfig.securityFilterChain() : seuls des sous-chemins précis de /api/v1/auth
#   sont permitAll (register-organization, login, refresh, forgot/reset-password) — PAS /me,
#   /change-password, /logout, qui exigent un JWT valide.

# 403 "ACCESS_DENIED" sur un endpoint authentifié :
# → le rôle n'a pas la permission. Vérifier la table :
psql -U waitingroom -d waitingroom -c "
  SELECT rp.role, p.code FROM role_permissions rp
  JOIN permissions p ON p.id = rp.permission_id
  WHERE p.code = 'SERVICE_MANAGE';"
# Comparer avec le rôle du token (décoder le JWT ci-dessous).

# Décoder un JWT sans vérifier la signature, juste pour lire le contenu (payload) :
echo "<le_token>" | cut -d. -f2 | base64 -d 2>/dev/null | python3 -m json.tool
# Doit contenir sub (userId), organizationId, role, exp.

# 404 "Ressource introuvable" alors que la ressource existe bel et bien en base :
# → c'est très probablement OrganizationScope.verify() : la ressource appartient à UNE AUTRE
#   organisation que celle du token appelant. Vérifier :
psql -U waitingroom -d waitingroom -c "SELECT id, organization_id FROM services WHERE id = '<uuid>';"
# et comparer avec l'organizationId du JWT décodé ci-dessus. C'est le comportement voulu (voir
# Étape 15), pas un bug — sauf si les deux organizationId sont censés être identiques.
```

---

## Étape 4 — Organisations et authentification

**But** : le point d'entrée self-service (`register-organization`) qui crée l'organisation ET son
premier compte ADMIN en une seule transaction, plus le cycle JWT classique (login/refresh/logout).

**Fichiers** : `auth/controller/AuthController.java`, `auth/service/AuthService.java`,
`organization/controller/OrganizationController.java`,
`organization/service/OrganizationService.java`.

### Démarrer l'application en local (mode `dev`)

```bash
export JAVA_HOME="/usr/local/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home"
export LC_ALL="en_US.UTF-8"
export SPRING_PROFILES_ACTIVE=dev
export DATABASE_USERNAME=waitingroom
export DATABASE_PASSWORD=waitingroom
export JWT_SECRET="dev-secret-key-at-least-32-characters-long-for-testing"
export CORS_ALLOWED_ORIGINS="http://localhost:3000"
mvn spring-boot:run
# Attendre "Started WaitingRoomApplication in X seconds"
```

### Checklist curl

```bash
BASE=http://localhost:8080/api/v1

# 1. Inscription d'un établissement + compte ADMIN (doit renvoyer 201 + accessToken)
curl -s -X POST $BASE/auth/register-organization -H "Content-Type: application/json" -d '{
  "organizationName": "Test Org", "organizationCode": "TEST-1", "timezone": "Europe/Paris",
  "adminEmail": "admin@test.com", "adminPassword": "SuperSecret123",
  "adminFirstName": "Admin", "adminLastName": "Test"
}' | python3 -m json.tool

# Réinscrire le même code → doit échouer en 409 ORGANIZATION_CODE_TAKEN
# (sinon : contrainte uq_organizations_code cassée ou pas vérifiée applicativement)

TOKEN=$(curl -s -X POST $BASE/auth/login -H "Content-Type: application/json" \
  -d '{"email":"admin@test.com","password":"SuperSecret123"}' | python3 -c "import sys,json;print(json.load(sys.stdin)['data']['accessToken'])")

# 2. Endpoint protégé (doit renvoyer 200 avec le profil)
curl -s $BASE/auth/me -H "Authorization: Bearer $TOKEN" | python3 -m json.tool

# 3. Mauvais mot de passe → 401 INVALID_CREDENTIALS (pas de session émise)
curl -s -o /dev/null -w "%{http_code}\n" -X POST $BASE/auth/login -H "Content-Type: application/json" \
  -d '{"email":"admin@test.com","password":"WrongPassword"}'
```

**Symptôme → cause probable :**
- `500` sur `register-organization` → regarder la stacktrace dans les logs serveur (le
  `GlobalExceptionHandler`, Étape 14, journalise en `ERROR` avec la stacktrace complète pour tout
  ce qui n'est pas une `BusinessException` reconnue). Cause fréquente en dev : `JWT_SECRET` non
  défini ou trop court (JJWT exige au moins 256 bits pour HS256, donc ≥ 32 caractères).
- Table `audit_logs` vide après une inscription → vérifier que `AuditLogService.record(...)` est
  bien appelé avec la **même transaction** que la création (propagation par défaut, pas
  `REQUIRES_NEW` — voir Annexe B, incident #6).

---

## Étape 5 — Utilisateurs

**Fichiers** : `user/controller/UserController.java`, `user/service/UserService.java`.
CRUD classique + `PATCH /{id}/status` (activer/désactiver) + `PATCH /{id}/role`. Le mot de passe
est haché en BCrypt (`SecurityBeansConfig.passwordEncoder()`), jamais renvoyé dans un DTO.

```bash
# Créer un agent dans l'organisation courante (TOKEN = admin de Étape 4)
curl -s -X POST $BASE/users -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" -d '{
  "email":"agent1@test.com","password":"SuperSecret123","firstName":"Agent","lastName":"Un","role":"AGENT"
}' | python3 -m json.tool

# Vérifier en base que le mot de passe est bien haché (jamais en clair)
psql -U waitingroom -d waitingroom -c "SELECT email, password_hash FROM users WHERE email='agent1@test.com';"
```

Si `password_hash` ressemble à du texte en clair : régression grave dans
`UserMapper.toEntity`/`passwordEncoder.encode(...)` — à corriger immédiatement, jamais contourner.

---

## Étape 6 — Services et files d'attente

**Fichiers** : `service/controller/ServiceController.java`,
`service/service/ServiceOfferingService.java`, `queue/controller/QueueController.java`,
`queue/service/QueueService.java`.

Point de conception important : **créer un service crée automatiquement sa file (relation 1:1)**
dans la même transaction (`ServiceOfferingService.create()`), pas de file orpheline possible.

```bash
curl -s -X POST $BASE/services -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" -d '{
  "name":"Accueil","code":"ACC","prefix":"A","priorityEnabled":false,"priorityRatio":1,
  "estimatedServiceTime":5,"ticketResetStrategy":"DAILY","ticketStartNumber":1,
  "ticketNumberPadding":3,"noShowTimeoutSeconds":300
}' | python3 -m json.tool

# Vérifier que la file a bien été créée automatiquement :
curl -s $BASE/queues -H "Authorization: Bearer $TOKEN" | python3 -m json.tool
```

`code` et `prefix` sont uniques **par organisation** (`uq_services_org_code`,
`uq_services_org_prefix`) : recréer le même code dans une autre organisation doit fonctionner,
dans la même organisation doit échouer en 409.

---

## Étape 7 — Guichets (counters)

**Fichiers** : `counter/controller/CounterController.java`, `counter/service/CounterService.java`.

Un guichet est rattaché à N services (table `counter_services`). Un agent ne peut être connecté
qu'à un seul guichet à la fois — appliqué à **deux niveaux** :
1. Base : `uq_counters_current_agent` (index unique partiel sur `current_agent_id`).
2. Application : `CounterService.loginAgent()` vérifie `existsByCurrentAgentId` et lève
   `ConflictException("AGENT_ALREADY_ON_COUNTER", ...)` avant même de toucher la base — pour un
   message d'erreur clair plutôt qu'une violation de contrainte brute.

```bash
SVC_ID="<uuid du service Étape 6>"
curl -s -X POST $BASE/counters -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  -d "{\"name\":\"Guichet 1\",\"code\":\"G1\",\"serviceIds\":[\"$SVC_ID\"]}" | python3 -m json.tool

COUNTER_ID="<uuid ci-dessus>"
curl -s -X POST $BASE/counters/$COUNTER_ID/login-agent -H "Authorization: Bearer $TOKEN" | python3 -m json.tool
# Statut doit passer OFFLINE -> AVAILABLE

# Se reconnecter avec le même agent sur un 2e guichet → doit échouer en 409 AGENT_ALREADY_ON_COUNTER
```

---

## Étape 8 — Tickets : cœur métier et concurrence

C'est le module le plus complexe du projet — le prendre au sérieux si un bug apparaît ici.

**Fichiers** : `ticket/service/TicketService.java` (orchestration + transactions),
`ticket/service/TicketStateMachine.java` (transitions autorisées),
`ticket/service/NextTicketSelectorService.java` (algorithme de sélection),
`ticket/service/TicketNumberGeneratorService.java` (numérotation thread-safe),
`ticket/service/TicketNoShowScheduler.java` (tâche planifiée),
`ticket/repository/TicketRepository.java` (requêtes verrouillées).

### 8.1 — Machine à états

```
WAITING   -> CALLED, CANCELLED
CALLED    -> IN_SERVICE, NO_SHOW, CANCELLED, WAITING (transfert), CALLED (rappel)
IN_SERVICE-> COMPLETED, CANCELLED, WAITING (transfert)
COMPLETED, CANCELLED, NO_SHOW -> (terminaux, aucune transition)
```

Centralisée dans `TicketStateMachine.ensureTransition(from, to)` — appelée par **chaque** méthode
de `TicketService` avant de modifier le statut. Toute violation lève
`InvalidTicketStateException` (400, via le `GlobalExceptionHandler`).

```bash
# Reproduire une transition invalide pour vérifier le garde-fou (ticket WAITING -> IN_SERVICE
# directement, sans passer par CALLED, doit échouer en 400) :
curl -s -o /dev/null -w "%{http_code}\n" -X POST $BASE/tickets/$TICKET_ID/start -H "Authorization: Bearer $TOKEN"
```

### 8.2 — Numérotation thread-safe (`TicketNumberGeneratorService`)

Pas de séquence PostgreSQL native (incompatible avec la remise à zéro quotidienne/mensuelle
**par service**, en multi-tenant). À la place : une ligne `ticket_sequences` par
`(service_id, period_key)`, verrouillée en écriture (`SELECT ... FOR UPDATE`) avant incrément.
`ensureExists(...)` fait un `INSERT ... ON CONFLICT DO NOTHING` pour créer la ligne au premier
ticket du jour/mois sans dupliquer sous concurrence.

```bash
psql -U waitingroom -d waitingroom -c "SELECT * FROM ticket_sequences;"
# period_key = date du jour (DAILY), "YYYY-MM" (MONTHLY), ou "ALL" (NONE)
```

**Symptôme → cause** : deux tickets avec le même numéro pour un même service/jour → régression
grave sur le verrou `FOR UPDATE` de `TicketSequenceRepository.lockByServiceIdAndPeriodKey`. Ne
devrait jamais arriver ; si ça arrive, vérifier qu'aucun code n'appelle
`ticketSequenceRepository.save(...)` en dehors de `TicketNumberGeneratorService`.

### 8.3 — Sélection du prochain ticket (`NextTicketSelectorService`)

Algorithme, dans cet ordre strict :
1. Un ticket `URGENT` en attente est **toujours** prioritaire (FIFO parmi les urgents).
2. Sinon, un service avec `priorityEnabled = true` dont le nombre de tickets `NORMAL` servis
   depuis le dernier `PRIORITY` appelé a atteint `priorityRatio` fait passer son plus ancien
   ticket `PRIORITY` devant.
3. Sinon, FIFO global tous services confondus, parmi les services compatibles avec le guichet
   appelant.

```bash
# Débogage : voir l'état brut de la file pour un service donné
psql -U waitingroom -d waitingroom -c "
  SELECT ticket_number, priority, status, created_at, called_at
  FROM tickets WHERE service_id = '<uuid>' ORDER BY created_at;"

# Reproduire l'algorithme à la main : compter les NORMAL servis depuis le dernier PRIORITY appelé
psql -U waitingroom -d waitingroom -c "
  SELECT count(*) FROM tickets
  WHERE service_id='<uuid>' AND priority='NORMAL'
    AND called_at > (SELECT COALESCE(max(called_at), 'epoch') FROM tickets
                      WHERE service_id='<uuid>' AND priority='PRIORITY');"
# Comparer au priority_ratio du service — s'il est atteint, le prochain PRIORITY doit passer devant.
```

### 8.4 — Concurrence : `SELECT ... FOR UPDATE SKIP LOCKED`

Le verrouillage d'un ticket lors de sa sélection (`TicketRepository.lockNextEligible`,
`lockOldestWaitingByPriority`, `lockCalledBeforeForService`) utilise `SKIP LOCKED` : si deux
agents appellent `call-next` en même temps, chacun verrouille et « saute » les lignes déjà
verrouillées par l'autre — jamais deux agents ne récupèrent le même ticket, et aucun des deux
n'attend l'autre (contrairement à un verrou bloquant classique).

```bash
# Test de charge minimal : deux appels quasi-simultanés sur le MÊME guichet doivent échouer
# proprement pour le second (ticket déjà pris par le premier) plutôt que planter :
curl -s -X POST $BASE/counters/$COUNTER_ID/call-next -H "Authorization: Bearer $TOKEN" &
curl -s -X POST $BASE/counters/$COUNTER_ID/call-next -H "Authorization: Bearer $TOKEN" &
wait
```

Le test automatisé `TicketConcurrencyIntegrationTest` (Étape 17) fait ça de façon systématique
avec plusieurs threads réels contre une vraie base — c'est la référence en cas de doute, pas un
test manuel ponctuel.

### 8.5 — Recalcul des positions (`recalculatePositionsForQueue`)

Historique important si vous touchez à ce code (voir Annexe B, incident #5) : la requête finale,
dans `TicketRepository`, est une CTE native avec `FOR UPDATE SKIP LOCKED` **dans la CTE de
verrouillage**, sans aucun verrou applicatif supplémentaire :

```sql
WITH locked AS (
    SELECT id, created_at FROM tickets
    WHERE queue_id = :queueId AND status = 'WAITING'
    FOR UPDATE SKIP LOCKED
), numbered AS (
    SELECT id, ROW_NUMBER() OVER (ORDER BY created_at ASC) AS rn FROM locked
)
UPDATE tickets t SET position = numbered.rn
FROM numbered WHERE t.id = numbered.id
```

Trois approches plus « naturelles » ont été essayées et ont **toutes deadlocké** sous charge
réelle (boucle JPA par entité, verrou explicite sur la Queue, verrou consultatif
`pg_advisory_xact_lock`) — ne pas revenir à ces patterns sans relire l'Annexe B en entier.

```bash
# Vérifier que les positions sont cohérentes (1, 2, 3... sans trou ni doublon) pour une file :
psql -U waitingroom -d waitingroom -c "
  SELECT ticket_number, position FROM tickets
  WHERE queue_id='<uuid>' AND status='WAITING' ORDER BY position;"
```

### 8.6 — Absence automatique (`TicketNoShowScheduler`)

Tâche `@Scheduled` (intervalle `app.ticket.no-show-check-interval-ms`, défaut 30s) qui verrouille
et bascule en `NO_SHOW` tout ticket `CALLED` depuis plus longtemps que
`services.no_show_timeout_seconds` (par service, `NULL` = désactivé). Nécessite
`@EnableScheduling` (`config/SchedulingConfig.java`).

```bash
# Vérifier qu'elle tourne : chercher dans les logs, toutes les ~30s
#   (rien à voir si aucun service n'a de no_show_timeout_seconds configuré, ou aucun ticket CALLED)
# Forcer le déclenchement pour un test manuel : configurer un timeout très court (ex: 5s) sur le
# service, appeler un ticket, attendre, puis vérifier :
psql -U waitingroom -d waitingroom -c "SELECT status FROM tickets WHERE id='<uuid>';"
```

---

## Étape 9 — Rendez-vous (appointments)

**Fichiers** : `appointment/controller/AppointmentController.java`,
`appointment/service/AppointmentService.java`.

Cycle : `SCHEDULED -> CONFIRMED -> ARRIVED (check-in, génère un ticket) -> ...` ou
`-> CANCELLED`/`NO_SHOW`. Le check-in délègue à `TicketService.createFromAppointment(...)` : le
rendez-vous et le ticket généré sont liés dans les deux sens (`appointments.ticket_id`,
`tickets.appointment_id`).

```bash
curl -s -X POST $BASE/appointments -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" -d '{
  "serviceId":"'$SVC_ID'","customerName":"Client Test","customerPhone":"0600000000",
  "scheduledAt":"2026-12-01T10:00:00Z"
}' | python3 -m json.tool

APPT_ID="<uuid ci-dessus>"
curl -s -X POST $BASE/appointments/$APPT_ID/check-in -H "Authorization: Bearer $TOKEN" | python3 -m json.tool
# Vérifier qu'un ticket a bien été créé et lié :
psql -U waitingroom -d waitingroom -c "SELECT id, ticket_id, status FROM appointments WHERE id='$APPT_ID';"
```

---

## Étape 10 — Écrans d'affichage (displays)

**Fichiers** : `display/controller/DisplayController.java`, `display/service/DisplayService.java`.

Un écran s'authentifie par un token d'appareil opaque (pas un JWT), affiché **une seule fois** à
la création (`DisplayCreateResponse.accessToken`), jamais stocké en clair (`TokenHasher.sha256`,
colonne `access_token_hash`).

```bash
curl -s -X POST $BASE/displays -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  -d "{\"name\":\"Écran salle 1\",\"serviceIds\":[\"$SVC_ID\"]}" | python3 -m json.tool
# Noter "accessToken" dans la réponse — il ne réapparaîtra jamais.

DISPLAY_ID="<uuid>"; DISPLAY_TOKEN="<accessToken ci-dessus>"
curl -s $BASE/displays/$DISPLAY_ID/state -H "X-Display-Token: $DISPLAY_TOKEN" | python3 -m json.tool
```

**Symptôme → cause** : `401 UNAUTHENTICATED` avec un token d'écran qui semble correct → vérifier
qu'il est envoyé dans l'en-tête `X-Display-Token` (pas `Authorization`), et que le hash en base
correspond (`TokenHasher.sha256(rawToken)` doit être déterministe — pas de sel aléatoire, sinon
impossible de le retrouver à l'authentification).

---

## Étape 11 — Journal d'audit

**Fichiers** : `audit/service/AuditLogService.java`, `audit/controller/AuditLogController.java`,
et l'appel `auditLogService.record(...)` disséminé dans chaque service métier après une
mutation réussie (création, modification, changement de statut, connexion/déconnexion...).

Point d'implémentation important : `record(...)` utilise la **propagation transactionnelle par
défaut** (participe à la transaction appelante), jamais `REQUIRES_NEW` — voir Annexe B,
incident #6, pour la raison exacte (violation de FK sur une entité pas encore commit).

```bash
curl -s "$BASE/audit-logs" -H "Authorization: Bearer $TOKEN" | python3 -m json.tool
# Filtrable : ?action=TICKET_CREATED&entityType=Ticket&from=...&to=...

# Vérifier directement en base, action par action :
psql -U waitingroom -d waitingroom -c "SELECT action, entity_type, created_at FROM audit_logs ORDER BY created_at DESC LIMIT 20;"
```

Liste des actions actuellement journalisées (grep rapide pour retrouver le code exact) :

```bash
grep -rn 'auditLogService.record' src/main/java --include="*.java" | grep -oE '"[A-Z_]+"' | sort -u
```

---

## Étape 12 — Statistiques

**Fichiers** : `statistics/controller/StatisticsController.java`,
`statistics/service/StatisticsService.java`. Agrégations en lecture seule (temps d'attente moyen,
volumes par service/agent) — pas d'écriture, donc pas de piège de concurrence ici. En cas de
chiffre qui semble faux, comparer directement avec une requête SQL équivalente sur `tickets`.

```bash
curl -s "$BASE/statistics/overview" -H "Authorization: Bearer $TOKEN" | python3 -m json.tool
curl -s "$BASE/statistics/by-service" -H "Authorization: Bearer $TOKEN" | python3 -m json.tool
```

---

## Étape 13 — Temps réel (WebSocket/STOMP)

**Fichiers** : `config/WebSocketConfig.java`, `common/event/RealtimeEventPublisher.java` (+
`TicketEvent`, `QueueUpdatedEvent`, `CounterStatusChangedEvent`, `DisplayMessageEvent`),
`security/JwtChannelInterceptor.java`.

Endpoint STOMP : `ws://localhost:8080/ws`. L'authentification se fait **à la frame `CONNECT`**
(en-tête `Authorization: Bearer <jwt>`), pas au handshake HTTP. Chaque `SUBSCRIBE` est vérifié par
`JwtChannelInterceptor` : impossible de s'abonner à un topic d'une autre organisation.

```bash
# Test manuel avec un client STOMP en Python (websocket-client + stomp.py), ou plus simplement :
# ouvrir Swagger UI / un client REST classique ne suffit pas ici, un vrai client STOMP est requis.
# Topics : /topic/organizations/{orgId}/tickets, /queues, /counters, /displays (voir README).

# Débogage le plus simple : vérifier côté serveur que le broker est bien démarré au boot —
# chercher dans les logs : "SimpleBrokerMessageHandler ... Started."
```

---

## Étape 14 — Gestion centralisée des erreurs

**Fichier** : `common/exception/GlobalExceptionHandler.java` (`@RestControllerAdvice`).

Traduit **toute** exception (métier ou technique) en JSON structuré (`ErrorResponse` :
`success`, `message`, `errorCode`, `timestamp`) avec le bon statut HTTP — jamais de stacktrace
brute renvoyée au client. Table de correspondance :

| Exception | Statut | errorCode |
|---|---|---|
| `BusinessException` (et sous-classes : `ResourceNotFoundException`, `ConflictException`, `InvalidTicketStateException`, etc.) | celui porté par l'exception | celui porté par l'exception |
| `MethodArgumentNotValidException` / `ConstraintViolationException` | 400 | `VALIDATION_ERROR` |
| `HttpMessageNotReadableException` | 400 | `MALFORMED_REQUEST_BODY` |
| `MissingServletRequestParameterException` | 400 | `MISSING_PARAMETER` |
| `MethodArgumentTypeMismatchException` | 400 | `INVALID_PARAMETER` |
| `OptimisticLockingFailureException` | 409 | `CONCURRENT_MODIFICATION` |
| `DataIntegrityViolationException` | 409 | `DATA_INTEGRITY_VIOLATION` |
| `AccessDeniedException` | 403 | `ACCESS_DENIED` |
| `AuthenticationException` | 401 | `UNAUTHENTICATED` |
| tout le reste (`Exception`) | 500 | `INTERNAL_ERROR` (stacktrace complète en log serveur, niveau ERROR) |

```bash
# Vérifier chaque cas manuellement :
curl -s -w "\n%{http_code}\n" $BASE/tickets/00000000-0000-0000-0000-000000000000 -H "Authorization: Bearer $TOKEN"   # 404
curl -s -w "\n%{http_code}\n" -X POST $BASE/services -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" -d '{}'  # 400 VALIDATION_ERROR
curl -s -w "\n%{http_code}\n" $BASE/services/not-a-uuid -H "Authorization: Bearer $TOKEN"                             # 400 INVALID_PARAMETER
```

Un `500 INTERNAL_ERROR` en test manuel n'est **jamais normal** en soi (contrairement à un
404/400/409 attendu) : toujours regarder la stacktrace en log serveur, c'est un bug non prévu.

---

## Étape 15 — Isolation multi-tenant sur les endpoints `/{id}`

**But** : empêcher qu'un utilisateur de l'organisation A accède à une ressource de l'organisation
B en devinant/réutilisant son UUID (les endpoints de liste/création étaient déjà protégés via
`OrganizationScope.resolve`, restait à protéger les endpoints par id).

**Fichier clé** : `security/OrganizationScope.java`, méthode `verify(currentUser,
resourceOrganizationId)` — appelée dans **chaque** contrôleur, sur **chaque** endpoint
`GET/PUT/PATCH/DELETE/POST` opérant sur une ressource déjà identifiée par son id, juste après
avoir chargé la ressource et **avant** toute mutation :

```java
ServiceResponse response = serviceOfferingService.get(id);
OrganizationScope.verify(currentUser, response.organizationId());
// ... suite du traitement (lecture ou mutation) uniquement si verify() n'a pas levé d'exception
```

`verify()` lève `ResourceNotFoundException` (donc **404**, jamais 403) si
`currentUser.organizationId() != null` et diffère de la ressource — un 403 confirmerait
l'existence de la ressource dans une autre organisation, un 404 ne révèle rien. Pour un
`SUPER_ADMIN` (`organizationId == null` dans le token), la vérification est un no-op : il peut
tout voir.

Cas particulier : `OrganizationController`, où la ressource EST l'organisation — on compare
directement `id` (le chemin) à `currentUser.organizationId()`, pas besoin de charger une entité.

### Comment vérifier ce comportement vous-même

```bash
# Créer deux organisations distinctes (voir Étape 4), TOKEN_A et TOKEN_B.
# Créer une ressource (service, guichet, ticket...) avec TOKEN_B → RESOURCE_ID.

# Doit répondre 404 (PAS 403, PAS 200) :
curl -s -o /dev/null -w "%{http_code}\n" $BASE/services/$RESOURCE_ID -H "Authorization: Bearer $TOKEN_A"

# Doit répondre 200 :
curl -s -o /dev/null -w "%{http_code}\n" $BASE/services/$RESOURCE_ID -H "Authorization: Bearer $TOKEN_B"
```

Le test automatisé `OrganizationScopeIntegrationTest` (Étape 17) fait exactement ça sur **tous**
les modules (organizations, users, services, counters, queues, tickets, appointments, displays)
en une seule fois — s'y référer en premier avant de tester à la main module par module.

**Si un endpoint `/{id}` renvoie 200 pour une ressource d'une autre organisation** : c'est une
régression de sécurité critique. Vérifier que le contrôleur appelle bien
`OrganizationScope.verify(...)` avant de retourner/modifier la ressource (grep rapide) :

```bash
grep -L "OrganizationScope.verify" src/main/java/com/gestattente/waitingroom/*/controller/*.java
# Ne doit lister QUE les contrôleurs sans endpoint /{id} sensible (Auth, Permission, Statistics, Audit)
```

---

## Étape 16 — Documentation Swagger/OpenAPI

**Fichiers** : `config/OpenApiConfig.java` (métadonnées, schémas de sécurité `bearerAuth` et
`displayToken`, schéma `ErrorResponse`), `config/ErrorResponseOperationCustomizer.java` (bean
`OperationCustomizer` springdoc qui ajoute automatiquement, sur chaque endpoint, les réponses
d'erreur pertinentes déduites de sa forme réelle — sécurisé ou public, variable de chemin,
paramètres, verbe HTTP — plutôt que de dupliquer les mêmes annotations `@ApiResponse` partout).

```bash
# Interface interactive :
open http://localhost:8080/swagger-ui.html
# Spec brute :
curl -s http://localhost:8080/v3/api-docs -o /tmp/openapi.json
python3 -c "
import json
d = json.load(open('/tmp/openapi.json'))
print(list(d['paths']['/api/v1/services/{id}']['get']['responses'].keys()))
"
```

**Si un endpoint public (ex: `/auth/login`) documente à tort 401/403** : vérifier qu'il porte bien
l'annotation `@SecurityRequirements()` (vide) sur sa méthode dans le contrôleur — c'est elle qui
produit `security: []` dans la spec, condition testée par le customizer.

---

## Étape 17 — Tests automatisés

```bash
# Tests unitaires + intégration (nécessite Docker, voir Étape 0) :
mvn test

# Un seul test/classe :
mvn test -Dtest=TicketStateMachineTest
mvn test -Dtest=OrganizationScopeIntegrationTest

# Résultat détaillé d'une classe après coup :
cat target/surefire-reports/com.gestattente.waitingroom.<package>.<Classe>.txt
```

| Classe | Type | Ce qu'elle verrouille |
|---|---|---|
| `TicketStateMachineTest` | unitaire | toutes les transitions autorisées/interdites (20 cas) |
| `NextTicketSelectorServiceTest` | unitaire (Mockito) | l'algorithme URGENT > PRIORITY dû > FIFO |
| `TicketNumberGeneratorServiceTest` | unitaire (Mockito) | format du numéro, stratégies de reset |
| `PermissionServiceTest` | unitaire | résolution RBAC (override org vs mapping global) |
| `StatisticsServiceTest` | unitaire | calculs d'agrégation |
| `AuthIntegrationTest` | intégration | inscription/connexion/JWT de bout en bout, réponses d'erreur structurées |
| `TicketConcurrencyIntegrationTest` | intégration | plusieurs guichets appellent simultanément, jamais de doublon d'attribution |
| `OrganizationScopeIntegrationTest` | intégration | isolation multi-tenant sur tous les endpoints `/{id}` (Étape 15) |

`AbstractIntegrationTest` utilise un pattern "conteneur singleton" (un seul `PostgreSQLContainer`
statique pour tout le run, pas d'annotation `@Testcontainers`/`@Container`) — voir Annexe B,
incident #4, si vous ajoutez une nouvelle classe de test d'intégration et rencontrez des erreurs
de connexion refusée sur un port qui n'existe plus.

**Symptôme → cause probable :**
- `Could not find a valid Docker environment` → colima n'est pas démarré, ou `DOCKER_HOST` n'est
  pas positionné (Étape 0).
- Le run de test reste bloqué longtemps sur "Waiting for container" → vérifier
  `TESTCONTAINERS_RYUK_DISABLED=true` (sinon Ryuk tente de démarrer et échoue silencieusement sur
  colima, voir Annexe B).
- `Connection to localhost:XXXXX refused` sur la 2e classe de test d'un run multi-classes → très
  probablement une régression sur le pattern singleton de `AbstractIntegrationTest` (quelqu'un a
  ajouté `@Testcontainers`/`@Container` sur une nouvelle classe).

---

## Étape 18 — Docker / déploiement

```bash
# Build + lancement complet (app + Postgres), depuis .env (copier .env.example d'abord) :
cp .env.example .env   # puis éditer DATABASE_PASSWORD et JWT_SECRET
docker compose up --build

# Vérifier que les deux services sont sains :
docker compose ps
curl -s -o /dev/null -w "%{http_code}\n" http://localhost:8080/api/v1/auth/login   # 403 attendu (POST only, GET refusé) — signe que l'appli répond

# Logs de l'appli seule :
docker compose logs -f app
```

Le `Dockerfile` est multi-stage (`maven:3.9-eclipse-temurin-21` pour builder, puis
`eclipse-temurin:21-jre-alpine` pour l'exécution, utilisateur non-root). Le profil actif en
conteneur est `docker` (`application-docker.yml` : pas de valeurs par défaut sur les secrets,
`DATABASE_URL`/`JWT_SECRET` doivent être fournis, sinon le conteneur refuse de démarrer — c'est
volontaire).

---

## Annexe A — Référence complète des endpoints

Base commune : `/api/v1`. La colonne « Permission » est le code vérifié par
`@RequiresPermission` (voir Étape 3) ; `public` = aucune authentification requise.

| Méthode | Chemin | Permission |
|---|---|---|
| POST | `/auth/register-organization` | public |
| POST | `/auth/login` | public |
| POST | `/auth/refresh` | public |
| POST | `/auth/logout` | authentifié |
| GET | `/auth/me` | authentifié |
| POST | `/auth/change-password` | authentifié |
| POST | `/auth/forgot-password` | public |
| POST | `/auth/reset-password` | public |
| GET | `/permissions` | authentifié |
| GET | `/roles/{role}/permissions` | `PERMISSION_MANAGE` |
| PUT | `/roles/{role}/permissions` | `PERMISSION_MANAGE` |
| GET / POST | `/organizations` | `ORGANIZATION_VIEW` / `ORGANIZATION_MANAGE` |
| GET / PUT / PATCH `/status` / DELETE | `/organizations/{id}` | `ORGANIZATION_VIEW` / `ORGANIZATION_MANAGE` |
| GET / POST | `/users` | `USER_VIEW` / `USER_CREATE` |
| GET / PUT `/{id}`, PATCH `/{id}/status`, PATCH `/{id}/role`, DELETE `/{id}` | `/users` | `USER_VIEW`/`USER_UPDATE`/`USER_MANAGE_STATUS`/`USER_MANAGE_ROLE` |
| GET / POST | `/services` | `SERVICE_VIEW` / `SERVICE_MANAGE` |
| GET / PUT / PATCH `/status` / DELETE | `/services/{id}` | `SERVICE_VIEW` / `SERVICE_MANAGE` |
| GET / POST | `/counters` | `COUNTER_VIEW` / `COUNTER_MANAGE` |
| GET / PUT `/{id}`, PATCH `/{id}/status`, POST `/{id}/assign-services`, POST `/{id}/login-agent`, POST `/{id}/logout-agent`, DELETE `/{id}` | `/counters` | `COUNTER_VIEW`/`COUNTER_MANAGE`/`COUNTER_LOGIN` |
| GET | `/queues` | `QUEUE_VIEW` |
| GET `/{id}`, GET `/{id}/tickets`, PATCH `/{id}/pause`, PATCH `/{id}/resume` | `/queues` | `QUEUE_VIEW` / `QUEUE_MANAGE` |
| POST / GET | `/tickets` | `TICKET_CREATE` / `TICKET_VIEW` |
| GET `/{id}`, GET `/{id}/status`, POST `/{id}/call`, `/recall`, `/start`, `/complete`, `/cancel`, `/no-show`, `/transfer` | `/tickets` | `TICKET_VIEW`/`TICKET_CALL`/`TICKET_RECALL`/`TICKET_START`/`TICKET_COMPLETE`/`TICKET_CANCEL`/`TICKET_NO_SHOW`/`TICKET_TRANSFER` |
| POST | `/counters/{counterId}/call-next` | `TICKET_CALL` |
| GET / POST | `/appointments` | `APPOINTMENT_VIEW` / `APPOINTMENT_MANAGE` |
| GET / PUT `/{id}`, PATCH `/{id}/confirm`, POST `/{id}/check-in`, PATCH `/{id}/cancel`, `/{id}/no-show` | `/appointments` | `APPOINTMENT_VIEW`/`APPOINTMENT_MANAGE`/`APPOINTMENT_CHECKIN` |
| GET / POST | `/displays` | `DISPLAY_MANAGE` |
| GET `/{id}/state`, PUT `/{id}`, DELETE `/{id}`, POST `/{id}/message` | `/displays` | `DISPLAY_VIEW` / `DISPLAY_MANAGE` |
| GET | `/audit-logs` | `AUDIT_VIEW` |
| GET | `/statistics/overview`, `/by-service`, `/by-agent` | `STATISTICS_VIEW` |

(Liste complète et à jour vérifiable à tout moment via `curl http://localhost:8080/v3/api-docs`
ou Swagger UI — cette table peut devenir obsolète si un endpoint est ajouté sans mettre ce
document à jour.)

---

## Annexe B — Incidents rencontrés pendant le développement

Historique utile pour ne pas réintroduire les mêmes bugs en modifiant ce code.

**#1 — JDK 26 casse Lombok.** `cannot find symbol getId()`/`getOrganizationId()` alors que les
entités portent bien `@Getter`/`@Data`. Cause : l'annotation processor Lombok packagé avec ce
projet n'est pas compatible avec le JDK 26 de la machine. Fix : toujours compiler avec JDK 21
(`JAVA_HOME` explicite, voir Étape 0).

**#2 — Postgres macOS "postmaster became multithreaded during startup".** Cause : locale mal
configurée. Fix : `export LC_ALL="en_US.UTF-8"` avant `pg_ctl`/`brew services start`.

**#3 — Testcontainers "client version 1.32 too old" contre colima.** Cause : le client
docker-java packagé avec Testcontainers 1.20.2 négocie une version d'API Docker trop ancienne
pour le moteur de colima (API 1.54, min requis 1.40). Fix : `testcontainers.version` bumpé à
`1.21.4` dans `pom.xml`.

**#4 — Ryuk échoue à démarrer sur colima** ("error while creating mount source path ...
operation not supported") en tentant de bind-mounter le socket Docker de colima. Fix :
`TESTCONTAINERS_RYUK_DISABLED=true`.

**#4bis — "Connection to localhost:XXXXX refused" au 2e run de classe de test.** Cause : le
pattern classique `@Testcontainers`/`@Container` (un conteneur par classe) entre en conflit avec
le cache de contexte Spring entre plusieurs classes de test — un 2e conteneur démarre mais le
contexte Spring mis en cache pointe encore vers le premier, déjà arrêté. Fix : pattern
"conteneur singleton" dans `AbstractIntegrationTest` (champ `static final` initialisé dans un
bloc `static {}`, sans annotation Testcontainers).

**#5 — Deadlocks sur le recalcul des positions de ticket, 4 itérations pour trouver la bonne
solution :**
1. Boucle JPA par entité, sans verrou → `ObjectOptimisticLockingFailureException` sous
   concurrence réelle (deux `callNext` simultanés sur la même file).
2. Verrou explicite sur la ligne `Queue` avant la boucle → deadlock Postgres à 3 voies.
3. `UPDATE` en masse + `pg_advisory_xact_lock` (via `EntityManager` injecté) → d'abord erreur
   Postgres "FOR UPDATE is not allowed with window functions" (corrigé en restructurant en deux
   CTE : verrouillage des lignes dans une première CTE, `ROW_NUMBER()` dans une seconde), puis
   deadlock persistant entre le verrou consultatif et les lignes de tickets.
4. **Solution retenue** : CTE avec `FOR UPDATE SKIP LOCKED` dans la CTE de verrouillage, **aucun**
   verrou applicatif supplémentaire (voir Étape 8.5 pour le SQL exact). Testée et validée sous
   charge concurrente réelle (`TicketConcurrencyIntegrationTest`).

**#6 — Violations de FK sur l'audit lors de l'inscription d'un établissement.**
`AuditLogService.record(...)` utilisait `@Transactional(propagation = REQUIRES_NEW)` : la ligne
d'audit tentait de référencer l'organisation/l'utilisateur venant d'être créés dans la
transaction **appelante**, pas encore commit, donc invisibles depuis la transaction séparée du
`REQUIRES_NEW`. Fix : propagation par défaut (l'audit vit et meurt avec l'opération qu'il décrit).

**#7 — `SecurityConfig` exposait `/me`, `/change-password`, `/logout` sans authentification.**
Cause : un `permitAll` en blanc sur `/api/v1/auth/**` couvrait involontairement tout le
sous-arbre. Fix : lister explicitement les seuls sous-chemins publics (POST
`register-organization`/`login`/`refresh`/`forgot-password`/`reset-password`).

**#8 — `/swagger-ui.html` renvoyait 403.** Cause : le chemin exact `/swagger-ui.html` (page HTML
elle-même, distincte des assets sous `/swagger-ui/**`) et `/v3/api-docs.yaml` n'étaient pas dans
les matchers `permitAll`. Fix : ajoutés explicitement.

**#9 — Ajout du `GlobalExceptionHandler` a cassé deux tests existants.** Avant son ajout, une
`BusinessException` remontait telle quelle (interceptée par MockMvc comme exception brute,
`assertThatThrownBy(...).hasRootCauseInstanceOf(...)`). Après, elle est convertie en réponse HTTP
normale. Fix : réécriture des assertions en `status()`/`jsonPath(...)`. **Rappel pour la suite** :
tout changement touchant la gestion d'erreurs doit être suivi d'un `mvn test` complet, pas
seulement d'une vérification manuelle via curl.

**#10 — `OperationCustomizer` Swagger documentait à tort 401/403 sur `/auth/login`.** Cause :
`@SecurityRequirements()` (vide) produit `operation.getSecurity() == []` (liste vide), pas une
liste contenant un `SecurityRequirement` vide — le premier test (`.anyMatch(isEmpty)`) était
vacuously false sur une liste de taille 0. Fix : `operation.getSecurity().isEmpty() ||
.anyMatch(...)`.

---

## Annexe C — Recettes de debug générales

```bash
# Rebuild strictement propre (élimine les artefacts Maven corrompus/périmés) :
mvn clean install -DskipTests

# Voir uniquement les erreurs de compilation, sans le bruit :
mvn -q -DskipTests compile 2>&1 | grep -i error

# Se connecter à la base et explorer interactivement :
psql -U waitingroom -d waitingroom

# Suivre les logs applicatifs en clair (profil dev : SQL + niveau DEBUG déjà activés) :
mvn spring-boot:run | tee app.log
# puis, dans un autre terminal :
tail -f app.log | grep -v "^Hibernate:"   # masquer le bruit SQL si besoin

# Tester un endpoint protégé rapidement sans script, juste le code HTTP :
curl -s -o /dev/null -w "%{http_code}\n" <url> -H "Authorization: Bearer $TOKEN"

# Décoder un JWT (payload uniquement, sans vérifier la signature) :
echo "$TOKEN" | cut -d. -f2 | base64 -d 2>/dev/null | python3 -m json.tool

# Vérifier qu'aucune entité JPA n'est directement exposée par un contrôleur (règle du projet) :
grep -rln "return.*Entity\b" src/main/java/*/controller/*.java   # ne devrait rien lister

# Réinitialiser complètement l'environnement de test si Testcontainers se comporte bizarrement :
docker ps -a | grep testcontainers      # lister les conteneurs de test orphelins
docker rm -f $(docker ps -aq --filter "label=org.testcontainers=true")
```

**Ordre de diagnostic recommandé pour tout bug non trivial** :
1. Le comportement est-il reproductible avec `mvn test` (un test existant échoue) ? Si oui,
   c'est la piste la plus fiable — le message d'assertion pointe directement le problème.
2. Sinon, reproduire avec `curl` en isolant la couche : la requête atteint-elle le bon
   contrôleur (log `DEBUG` de la requête) ? Le service métier est-il appelé avec les bons
   paramètres ? La requête SQL générée par Hibernate est-elle celle attendue (log `Hibernate:`) ?
3. Vérifier l'état réel en base avec `psql` directement — ne jamais supposer l'état des données,
   toujours le vérifier.
4. Si le bug touche la concurrence (tickets, guichets) : consulter en priorité l'Étape 8.4/8.5 et
   l'Annexe B #5 avant de modifier quoi que ce soit au verrouillage.
