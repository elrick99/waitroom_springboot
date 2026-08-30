# Guide Spring Boot — apprendre le framework à travers ce projet

Ce document t'apprend Spring Boot **en t'appuyant sur le code réel de ce dépôt**. Chaque concept
est illustré par un fichier existant (chemin exact), pour que tu puisses l'ouvrir et voir la
règle appliquée. Objectif : qu'après l'avoir lu, tu saches **où** créer un nouveau fichier dans
n'importe quel projet Spring Boot, **comment** le nommer, et **pourquoi** cette convention existe.

## Sommaire

- [1. Anatomie d'un projet Maven/Spring Boot](#1-anatomie-dun-projet-mavenspring-boot)
- [2. Lire un `pom.xml`](#2-lire-un-pomxml)
- [3. Organiser son code : par couche ou par fonctionnalité](#3-organiser-son-code--par-couche-ou-par-fonctionnalité)
- [4. Anatomie d'un module métier](#4-anatomie-dun-module-métier)
- [5. Le package `common` : ce qui est transverse](#5-le-package-common--ce-qui-est-transverse)
- [6. Le package `config` : câbler des beans Spring](#6-le-package-config--câbler-des-beans-spring)
- [7. Le package `security`](#7-le-package-security)
- [8. Nomenclature — table de référence rapide](#8-nomenclature--table-de-référence-rapide)
- [9. Glossaire des annotations, avec exemples du projet](#9-glossaire-des-annotations-avec-exemples-du-projet)
- [10. L'injection de dépendances, correctement](#10-linjection-de-dépendances-correctement)
- [11. Le cycle de vie d'une requête, de bout en bout](#11-le-cycle-de-vie-dune-requête-de-bout-en-bout)
- [12. Configuration et profils (`application.yml`)](#12-configuration-et-profils-applicationyml)
- [13. `src/test` : où et comment tester](#13-srctest--où-et-comment-tester)
- [14. Bonnes pratiques et anti-patterns à éviter](#14-bonnes-pratiques-et-anti-patterns-à-éviter)
- [15. Check-list : "je veux ajouter une fonctionnalité X"](#15-check-list--je-veux-ajouter-une-fonctionnalité-x)

---

## 1. Anatomie d'un projet Maven/Spring Boot

Un projet Spring Boot généré par [start.spring.io](https://start.spring.io) suit toujours le
même squelette Maven standard :

```
gestattente/
├── pom.xml                          # déclaration du projet + dépendances (voir §2)
├── src/
│   ├── main/
│   │   ├── java/com/gestattente/waitingroom/
│   │   │   ├── WaitingRoomApplication.java   # point d'entrée (voir plus bas)
│   │   │   ├── <module1>/ <module2>/ ...     # code métier (voir §3-4)
│   │   │   ├── common/                       # transverse à tous les modules (voir §5)
│   │   │   ├── config/                       # câblage de beans Spring (voir §6)
│   │   │   └── security/                     # sécurité (voir §7)
│   │   └── resources/
│   │       ├── application.yml               # config commune à tous les profils
│   │       ├── application-dev.yml            # config du profil "dev"
│   │       ├── application-docker.yml         # config du profil "docker"
│   │       └── db/migration/                  # scripts Flyway, voir GUIDE_ETAPES_DEBUG.md Étape 1
│   └── test/
│       └── java/com/gestattente/waitingroom/  # même arborescence que main/java (voir §13)
└── target/                          # généré par Maven, jamais commité (voir .gitignore)
```

**Règle universelle Spring Boot/Maven** : le chemin d'un fichier Java `.java` sous
`src/main/java/` **doit** correspondre exactement à son `package` déclaré en première ligne du
fichier. `src/main/java/com/gestattente/waitingroom/service/entity/ServiceOffering.java` déclare
forcément `package com.gestattente.waitingroom.service.entity;` — ce n'est pas une convention,
c'est une règle du langage Java que Maven/le compilateur imposent.

**Le point d'entrée** : une seule classe annotée `@SpringBootApplication`, à la racine du
package de base (`com.gestattente.waitingroom`, jamais dans un sous-package) — c'est ce qui
permet à Spring Boot de scanner automatiquement **tous** les sous-packages à la recherche de
composants (`@Component`, `@Service`, `@Repository`, `@Controller`...) sans configuration
explicite. Si tu places cette classe dans un sous-package, tout ce qui est en dehors de ce
sous-package ne sera jamais détecté.

---

## 2. Lire un `pom.xml`

Le `pom.xml` de ce projet a cinq sections à comprendre :

```xml
<parent>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-parent</artifactId>
    <version>3.3.5</version>
</parent>
```
Hérite d'un POM parent qui fixe des **versions cohérentes** pour toutes les dépendances Spring
courantes — c'est pour ça qu'on ne précise quasiment jamais de `<version>` sur les dépendances
Spring elles-mêmes plus bas (elle est héritée du parent, donc garantie compatible).

```xml
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-web</artifactId>
</dependency>
```
Un **starter** = un bouquet de dépendances pré-assemblées pour un besoin donné. `starter-web`
apporte Tomcat embarqué + Spring MVC + Jackson (JSON). Dans ce projet : `starter-web` (API REST),
`starter-data-jpa` (JPA/Hibernate), `starter-security` (authentification/autorisation),
`starter-validation` (Bean Validation, `@Valid`), `starter-websocket` (STOMP/WebSocket),
`starter-aop` (utilisé ici pour `PermissionAspect`, voir §7), `starter-test` (JUnit/Mockito, en
`scope=test`).

```xml
<dependency>
    <groupId>org.postgresql</groupId>
    <artifactId>postgresql</artifactId>
    <scope>runtime</scope>
</dependency>
```
`scope=runtime` : nécessaire à l'exécution, pas à la compilation (le code ne référence jamais
directement les classes du driver JDBC).

```xml
<dependency>
    <groupId>org.projectlombok</groupId>
    <artifactId>lombok</artifactId>
    <optional>true</optional>
</dependency>
```
Lombok génère du code au moment de la compilation (getters/setters/constructeurs) — `optional`
signifie qu'un projet qui dépend de *celui-ci* n'hérite pas automatiquement de Lombok.

```xml
<build>
    <plugins>
        <plugin>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-maven-plugin</artifactId>
```
C'est ce plugin qui permet `mvn spring-boot:run` et qui empaquette un **jar exécutable** (avec
toutes les dépendances à l'intérieur, "fat jar") lors de `mvn package` — c'est ce jar précis que
le `Dockerfile` copie dans l'image finale.

---

## 3. Organiser son code : par couche ou par fonctionnalité

Il existe deux façons classiques d'organiser un projet Spring Boot :

| | **Par couche** (`package by layer`) | **Par fonctionnalité** (`package by feature`) — **ce projet** |
|---|---|---|
| Structure | `controller/`, `service/`, `repository/`, `entity/` à la racine, tout mélangé dedans | un package par domaine métier (`ticket/`, `service/`, `user/`...), chacun avec ses propres sous-dossiers |
| Avantage | simple à comprendre sur un tout petit projet | un module = une responsabilité claire ; on peut lire/modifier une fonctionnalité sans naviguer dans tout le projet ; se rapproche d'une frontière de micro-service si on doit un jour extraire un module |
| Inconvénient | sur un gros projet, chaque dossier finit avec des dizaines de fichiers sans rapport entre eux | légèrement plus de dossiers à créer au début |

Ce projet choisit **par fonctionnalité** : regarde `src/main/java/com/gestattente/waitingroom/` —
chaque sous-dossier (`ticket`, `appointment`, `counter`, `queue`, `service`, `user`,
`organization`, `display`, `audit`, `statistics`, `auth`) est un module métier autonome.
**Retiens cette règle pour tes futurs projets** : plus une application a de fonctionnalités
distinctes, plus "par fonctionnalité" reste lisible dans la durée.

---

## 4. Anatomie d'un module métier

Prends le module `service/` comme référence — c'est le plus simple à lire en entier :

```
service/
├── controller/ServiceController.java        # reçoit les requêtes HTTP
├── dto/
│   ├── ServiceCreateRequest.java             # ce que le client envoie pour créer
│   ├── ServiceUpdateRequest.java             # ce que le client envoie pour modifier
│   ├── ServiceStatusUpdateRequest.java       # DTO d'entrée dédié pour UNE seule action ciblée
│   └── ServiceResponse.java                  # ce que l'API renvoie au client
├── entity/ServiceOffering.java               # le mapping objet-relationnel (table SQL)
├── mapper/ServiceMapper.java                 # convertit entité <-> DTO
├── repository/ServiceOfferingRepository.java # accès base de données
└── service/ServiceOfferingService.java       # logique métier + transactions
```

### `controller/` — la porte d'entrée HTTP

**Rôle** : traduire une requête HTTP en appel de méthode Java, et une valeur de retour Java en
réponse HTTP. **Rien d'autre.** Pas de logique métier, pas d'accès direct à un repository.

```java
@RestController                              // = @Controller + @ResponseBody : chaque méthode
                                               // sérialise directement son retour en JSON
@RequestMapping("/api/v1/services")           // préfixe commun à toutes les méthodes
@RequiredArgsConstructor                      // voir §10
public class ServiceController {
    private final ServiceOfferingService serviceOfferingService;   // jamais le repository ici

    @PostMapping
    public ResponseEntity<ApiResponse<ServiceResponse>> create(
            @AuthenticationPrincipal CurrentUser currentUser,
            @Valid @RequestBody ServiceCreateRequest request) {    // @Valid déclenche Bean Validation
        ...
    }
}
```

**Nomenclature** : `<Domaine>Controller.java`, un contrôleur par module, mappé sur
`/api/v1/<ressource-au-pluriel>`.

### `dto/` — Data Transfer Objects

**Rôle** : définir précisément la **forme du contrat API**, séparée du modèle de données interne
(l'entité). Un DTO d'entrée porte les règles de validation ; un DTO de sortie ne contient jamais
de champ sensible (mot de passe, hash de token...).

```java
public record ServiceCreateRequest(
        @NotBlank @Size(max = 150) String name,
        @NotBlank @Size(max = 30) String code,
        ...) {
}
```

**Pourquoi un `record` et pas une classe** : un DTO n'a besoin d'aucune logique mutable — un
`record` Java génère automatiquement constructeur, getters, `equals`/`hashCode`/`toString`,
et surtout **il est immuable** : une fois construit, on ne peut plus le modifier par erreur
plus loin dans le code. Convention forte de ce projet, à réutiliser partout où c'est possible.

**Nomenclature** : `<Action><Domaine>Request.java` pour l'entrée (`ServiceCreateRequest`,
`ServiceStatusUpdateRequest`), `<Domaine>Response.java` pour la sortie. **Un DTO différent par
action distincte** plutôt qu'un DTO générique "à trous" (`ServiceStatusUpdateRequest` ne contient
que le champ `status`, pas tous les champs d'un `ServiceUpdateRequest`) — ça rend la validation
et la permission requise par endpoint beaucoup plus précises.

### `entity/` — le mapping objet-relationnel

**Rôle** : représenter **exactement** une table SQL en objet Java, via JPA/Hibernate. Une entité
**n'est jamais retournée directement par un contrôleur** (voir §14, "ne jamais exposer les
entités").

```java
@Entity                                  // dit à Hibernate : "ceci correspond à une table"
@Table(name = "services")                // nom de table explicite (sinon Hibernate en déduit un)
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder   // Lombok, voir §9
public class ServiceOffering extends BaseEntity {    // hérite id + equals/hashCode, voir §5
    @Column(name = "organization_id", nullable = false)
    private UUID organizationId;

    @Enumerated(EnumType.STRING)          // stocke le nom de l'enum en texte, jamais son ordinal
    @Column(nullable = false, length = 20)
    @Builder.Default
    private ServiceStatus status = ServiceStatus.ACTIVE;

    @CreationTimestamp                    // rempli automatiquement par Hibernate à l'insertion
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
}
```

**Pourquoi `@Enumerated(EnumType.STRING)` et jamais `ORDINAL`** : `ORDINAL` stocke la position de
la valeur dans l'enum (0, 1, 2...) — si tu réordonnes ou insères une valeur au milieu de l'enum
plus tard, toutes les données existantes changent de sens silencieusement. `STRING` stocke le nom
littéral (`"ACTIVE"`), lisible et stable.

**Nomenclature** : nom **singulier**, correspondant au concept métier (pas forcément au nom de la
table qui, elle, est au pluriel : `ServiceOffering` → table `services`). Remarque le nom
`ServiceOffering` plutôt que `Service` : **évite volontairement le conflit** avec
`org.springframework.stereotype.Service` (l'annotation Spring) — un piège classique de
nomenclature à connaître.

### `mapper/` — convertir entité ↔ DTO

**Rôle** : centraliser la conversion entre le monde "persistance" (entité) et le monde "API"
(DTO), pour ne jamais la disperser dans les contrôleurs ou les services.

```java
public final class ServiceMapper {              // classe utilitaire statique, pas un bean Spring
    private ServiceMapper() { }                  // constructeur privé : non instanciable

    public static ServiceOffering toEntity(ServiceCreateRequest request, UUID organizationId) { ... }
    public static ServiceResponse toResponse(ServiceOffering entity) { ... }
}
```

**Choix notable de ce projet** : le mapper est une classe **statique**, pas un `@Component`
injecté. C'est un choix valable pour un mapping simple sans dépendance externe — l'alternative
plus outillée sur un gros projet est une bibliothèque de génération de mapper (MapStruct), qui
produit le même genre de code mais automatiquement à la compilation.

**Nomenclature** : `<Domaine>Mapper.java`, méthodes statiques `toEntity(...)`, `toResponse(...)`,
`updateEntity(entity, request)` pour une mise à jour en place.

### `repository/` — accès aux données

**Rôle** : la **seule** couche autorisée à parler à la base de données. Une interface qui étend
`JpaRepository` — tu n'écris **aucune implémentation**, Spring Data JPA la génère au démarrage.

```java
public interface ServiceOfferingRepository
        extends JpaRepository<ServiceOffering, UUID>,           // CRUD de base (save, findById...)
                JpaSpecificationExecutor<ServiceOffering> {      // requêtes dynamiques (filtres optionnels)

    Optional<ServiceOffering> findByOrganizationIdAndCode(UUID organizationId, String code);
    boolean existsByOrganizationIdAndPrefix(UUID organizationId, String prefix);
}
```

**La magie à comprendre** : Spring Data JPA **génère la requête SQL à partir du nom de la
méthode**. `findByOrganizationIdAndCode` devient
`SELECT * FROM services WHERE organization_id = ? AND code = ?`. Convention de nommage stricte :
`findBy`/`existsBy`/`countBy`/`deleteBy` + noms de champs de l'entité (pas des colonnes SQL,
des champs Java) reliés par `And`/`Or`. Dès que la logique dépasse ce que le nom peut exprimer
clairement, passe à une requête explicite (`@Query`) ou à une `Specification` (utilisé ici pour
les filtres de liste optionnels, voir `ServiceOfferingService.list`).

**Nomenclature** : `<Entité>Repository.java`, toujours une **interface**, jamais une classe.

### `service/` (le sous-dossier, pas le module `service/` du domaine !) — la logique métier

⚠️ Nom ambigu dans ce projet précis : le **module métier** `service/` (qui représente le concept
"service proposé par l'établissement") contient lui-même un **sous-dossier** `service/` (la
couche technique "service layer"). Ne confonds pas les deux quand tu navigues dans le code.

**Rôle** : orchestrer la logique métier — validations, règles, appels à un ou plusieurs
repositories, gestion des transactions. C'est la couche qui **sait pourquoi**, alors que le
repository ne sait que **comment lire/écrire**.

```java
@Service                    // stéréotype Spring : un bean métier, scanné et instancié automatiquement
@RequiredArgsConstructor
@Transactional               // toute méthode publique s'exécute dans une transaction DB par défaut
public class ServiceOfferingService {
    private final ServiceOfferingRepository serviceOfferingRepository;
    private final QueueRepository queueRepository;     // un service peut orchestrer PLUSIEURS repositories
    private final AuditLogService auditLogService;      // et même appeler un autre service

    public ServiceResponse create(UUID organizationId, UUID actingUserId, ServiceCreateRequest request) {
        if (serviceOfferingRepository.existsByOrganizationIdAndCode(organizationId, request.code())) {
            throw new ConflictException("SERVICE_CODE_TAKEN", "...");   // règle métier explicite
        }
        ServiceOffering saved = serviceOfferingRepository.save(...);
        queueRepository.save(Queue.builder()...);        // 2 écritures, MÊME transaction : les deux
                                                           // réussissent ou échouent ensemble
        return ServiceMapper.toResponse(saved);
    }

    @Transactional(readOnly = true)                       // optimisation : pas de verrou d'écriture,
    public ServiceResponse get(UUID id) { ... }            // Hibernate peut sauter le "flush" automatique
}
```

**Pourquoi `@Transactional` au niveau classe plutôt que méthode par méthode** : toutes les
méthodes publiques héritent du comportement transactionnel par défaut ; on surcharge seulement
les cas particuliers (`readOnly = true` pour les lectures, une propagation différente si besoin —
voir `AuditLogService` et l'incident #6 documenté dans `GUIDE_ETAPES_DEBUG.md`).

**Nomenclature** : `<Domaine>Service.java`. Une méthode publique = une opération métier complète
et cohérente ; les méthodes privées/package-private (`getEntity`) sont des détails internes de
composition, pas des opérations à exposer.

---

## 5. Le package `common` : ce qui est transverse

Tout ce qui est utilisé par **plusieurs modules** — jamais spécifique à un seul domaine métier —
va dans `common/`, jamais dupliqué module par module.

| Sous-dossier | Contient | Exemple dans ce projet |
|---|---|---|
| `entity/` | classes de base `@MappedSuperclass`, jamais une vraie table | `BaseEntity` : `id` (UUID généré) + `equals`/`hashCode` communs à **toutes** les entités |
| `enums/` | types énumérés partagés par le domaine | `UserRole`, `TicketStatus`, `OrganizationStatus`... |
| `response/` | enveloppes de réponse API génériques | `ApiResponse<T>`, `PageResponse<T>`, `ErrorResponse` |
| `exception/` | hiérarchie d'exceptions métier + le handler global | `BusinessException` et ses sous-classes, `GlobalExceptionHandler` |
| `event/` | événements internes découplés (ex: publiés vers WebSocket) | `TicketEvent`, `RealtimeEventPublisher` |

Exemple de `BaseEntity` — comprends bien ce pattern, tu le retrouveras dans presque tout projet
Spring/JPA :

```java
@MappedSuperclass          // PAS une table à part entière : ses champs sont "hérités" dans
                            // chaque sous-classe @Entity, fusionnés dans LEUR table à elles
@Getter
public abstract class BaseEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Override
    public boolean equals(Object o) { ... }   // basé UNIQUEMENT sur l'id, jamais sur tous les champs
    @Override
    public int hashCode() { ... }              // basé sur la classe, stable même avant persistance
}
```
**Pourquoi `equals`/`hashCode` basés sur l'id et pas sur tous les champs** : deux entités JPA
représentant la même ligne doivent être égales même si un champ a changé en mémoire entre deux
lectures — comparer tous les champs casserait ça, et casserait aussi le comportement des
collections (`Set`, clés de `Map`) contenant ces entités entre l'état "avant sauvegarde" (id nul)
et "après" (id généré).

L'enveloppe `ApiResponse<T>` — pourquoi standardiser la forme de **toute** réponse plutôt que de
laisser chaque contrôleur renvoyer une forme différente :
```java
public record ApiResponse<T>(boolean success, String message, T data) {
    public static <T> ApiResponse<T> of(T data) { return new ApiResponse<>(true, null, data); }
}
```
Un client (frontend, app mobile) peut alors écrire **un seul** code de traitement de réponse
générique pour toute l'API, au lieu d'un cas particulier par endpoint.

`GlobalExceptionHandler` (voir aussi §14) est l'unique endroit qui transforme une exception Java
en réponse HTTP — c'est le pendant transverse d'`ApiResponse` côté erreurs.

---

## 6. Le package `config` : câbler des beans Spring

**Rôle** : toute classe annotée `@Configuration` qui déclare explicitement des `@Bean`, ou qui
personnalise le comportement d'un framework (sécurité, WebSocket, documentation...). C'est là que
tu écris du code qui **configure Spring lui-même**, par opposition au code métier.

| Fichier | Rôle |
|---|---|
| `SecurityConfig.java` | déclare la chaîne de filtres HTTP, les chemins publics/protégés, CORS |
| `SecurityBeansConfig.java` | déclare des beans réutilisables liés à la sécurité (ex: `PasswordEncoder`) |
| `WebSocketConfig.java` | active et configure le broker STOMP |
| `OpenApiConfig.java` | métadonnées Swagger, schémas de sécurité documentés |
| `ErrorResponseOperationCustomizer.java` | personnalise la génération automatique de la spec OpenAPI |
| `SchedulingConfig.java` | active `@Scheduled` (tâches planifiées, ex: bascule automatique en NO_SHOW) |

Exemple minimal du pattern `@Configuration` + `@Bean` (tu le retrouveras partout en Spring) :
```java
@Configuration
public class SecurityBeansConfig {
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();   // objet géré par le conteneur Spring, injectable
    }                                          // ensuite n'importe où via @RequiredArgsConstructor
}
```
Différence avec `@Component`/`@Service` : ces stéréotypes s'appliquent **directement sur ta
propre classe** pour qu'elle devienne un bean ; `@Bean` s'utilise quand tu dois instancier un
objet **que tu ne contrôles pas** (une classe d'une bibliothèque tierce, comme
`BCryptPasswordEncoder`) et que tu veux quand même qu'il soit géré et injectable par Spring.

---

## 7. Le package `security`

Un projet Spring Security personnalisé suit presque toujours cette anatomie — vaut la peine
d'être mémorisée telle quelle :

| Fichier | Rôle générique | Concept Spring illustré |
|---|---|---|
| `JwtService.java` | génère/valide les tokens | logique pure, pas de dépendance Spring Security |
| `JwtAuthenticationFilter.java` | lit l'en-tête `Authorization`, peuple le contexte de sécurité | `OncePerRequestFilter`, exécuté une fois par requête, avant le contrôleur |
| `DisplayTokenAuthenticationFilter.java` | second mécanisme d'authentification, en parallèle | plusieurs filtres peuvent coexister dans la même chaîne |
| `CurrentUser.java` | représente l'utilisateur authentifié courant | injecté dans un contrôleur via `@AuthenticationPrincipal` |
| `RequiresPermission.java` + `PermissionAspect.java` | annotation personnalisée + AOP | `@interface` + `@Aspect`/`@Around`, intercepte l'appel avant son exécution |
| `OrganizationScope.java` | isolation multi-tenant (voir `GUIDE_ETAPES_DEBUG.md` Étape 15) | logique métier de sécurité, pas un mécanisme Spring en soi |
| `JwtChannelInterceptor.java` | authentifie les connexions WebSocket | `ChannelInterceptor`, équivalent d'un filtre pour STOMP |
| `TokenHasher.java` / `SecureTokenGenerator.java` | utilitaires cryptographiques | classes utilitaires simples, pas de lien avec Spring |

C'est la même anatomie que tu retrouveras dans **n'importe quel** projet Spring Security avec JWT
personnalisé : un filtre d'authentification, un objet représentant l'utilisateur courant, et
(si besoin d'un contrôle plus fin que les rôles statiques) une couche d'autorisation dynamique.

---

## 8. Nomenclature — table de référence rapide

| Type de fichier | Suffixe/convention | Racine du package | Exemple réel |
|---|---|---|---|
| Contrôleur REST | `<Domaine>Controller` | `<module>/controller/` | `ServiceController` |
| DTO d'entrée | `<Action><Domaine>Request` | `<module>/dto/` | `ServiceCreateRequest` |
| DTO de sortie | `<Domaine>Response` | `<module>/dto/` | `ServiceResponse` |
| Entité JPA | nom métier singulier, sans suffixe | `<module>/entity/` | `ServiceOffering` |
| Mapper | `<Domaine>Mapper` | `<module>/mapper/` | `ServiceMapper` |
| Repository | `<Entité>Repository` | `<module>/repository/` | `ServiceOfferingRepository` |
| Service métier | `<Domaine>Service` | `<module>/service/` | `ServiceOfferingService` |
| Exception métier | `<Cas>Exception`, hérite de `BusinessException` | `common/exception/` | `ConflictException` |
| Enum partagé | nom du concept, singulier | `common/enums/` | `TicketStatus` |
| Config Spring | `<Sujet>Config` | `config/` | `WebSocketConfig` |
| Filtre de sécurité | `<Mécanisme>AuthenticationFilter` | `security/` | `JwtAuthenticationFilter` |
| Migration SQL | `V<n>__description_en_snake_case.sql` | `resources/db/migration/` | `V9__seed_permissions_and_role_defaults.sql` |
| Test unitaire | `<Classe>Test` | `test/.../<module>/service/` | `TicketStateMachineTest` |
| Test d'intégration | `<Sujet>IntegrationTest` | `test/.../<module>/` | `AuthIntegrationTest` |

---

## 9. Glossaire des annotations, avec exemples du projet

### Stéréotypes (déclarent un bean géré par Spring)

| Annotation | Sur quoi | Rôle | Exemple |
|---|---|---|---|
| `@SpringBootApplication` | la classe principale | active auto-configuration + scan de composants | `WaitingRoomApplication` |
| `@RestController` | un contrôleur | `@Controller` + sérialisation JSON automatique du retour | `ServiceController` |
| `@Service` | une classe de logique métier | bean métier, injectable | `ServiceOfferingService` |
| `@Repository` | *(implicite ici via `JpaRepository`)* | bean d'accès aux données, traduit les exceptions SQL en exceptions Spring | — |
| `@Component` | tout le reste (utilitaire générique) | bean générique sans rôle plus spécifique | — |
| `@Configuration` | une classe de câblage | source de `@Bean` | `SecurityConfig` |
| `@Aspect` | une classe d'interception transversale | AOP — code exécuté autour d'appels de méthodes ciblées | `PermissionAspect` |

### JPA / persistance

| Annotation | Rôle |
|---|---|
| `@Entity` / `@Table(name=...)` | mappe une classe à une table |
| `@Id` / `@GeneratedValue` | clé primaire, stratégie de génération |
| `@MappedSuperclass` | champs hérités, sans table propre (voir `BaseEntity`) |
| `@Column(name=..., nullable=..., length=...)` | mappe un champ à une colonne, contraintes |
| `@Enumerated(EnumType.STRING)` | stocke une enum en texte lisible (jamais `ORDINAL`, voir §4) |
| `@CreationTimestamp` / `@UpdateTimestamp` | horodatage automatique par Hibernate (extension, pas JPA standard) |
| `@Transactional` | délimite une transaction base de données autour d'une méthode |

### Validation (Bean Validation / Jakarta Validation)

| Annotation | Rôle |
|---|---|
| `@Valid` | sur un paramètre de contrôleur : déclenche la validation du DTO avant d'entrer dans la méthode |
| `@NotBlank` / `@NotNull` | champ obligatoire (texte non vide / valeur non nulle) |
| `@Size(min=, max=)` | longueur de chaîne ou taille de collection |
| `@Email` | format d'adresse e-mail |

### Web / MVC

| Annotation | Rôle |
|---|---|
| `@RequestMapping("/api/v1/...")` | préfixe de chemin commun à un contrôleur |
| `@GetMapping` / `@PostMapping` / `@PutMapping` / `@PatchMapping` / `@DeleteMapping` | méthode HTTP + chemin |
| `@PathVariable` | extrait une variable du chemin (`/{id}`) |
| `@RequestParam` | extrait un paramètre de requête (`?status=ACTIVE`) |
| `@RequestBody` | désérialise le corps JSON en objet Java |
| `@AuthenticationPrincipal` | injecte l'utilisateur authentifié courant (ici, `CurrentUser`) |

### Sécurité et gestion d'erreurs

| Annotation | Rôle |
|---|---|
| `@RestControllerAdvice` | intercepte les exceptions de **tous** les contrôleurs (voir `GlobalExceptionHandler`) |
| `@ExceptionHandler(TypeException.class)` | méthode qui traite un type d'exception précis |
| Annotation personnalisée (ex: `@RequiresPermission`) | tu peux créer les tiennes avec `@interface` + les faire intercepter par un `@Aspect` |

### Lombok (génération de code, pas des annotations Spring)

| Annotation | Rôle |
|---|---|
| `@Getter` / `@Setter` | génère les accesseurs |
| `@NoArgsConstructor` / `@AllArgsConstructor` | constructeurs vide / complet (JPA exige un constructeur sans argument) |
| `@Builder` / `@Builder.Default` | pattern builder fluide, avec valeurs par défaut explicites |
| `@RequiredArgsConstructor` | génère un constructeur pour tous les champs `final` — voir §10, c'est **le** pattern d'injection de ce projet |

---

## 10. L'injection de dépendances, correctement

Trois façons d'injecter une dépendance en Spring — une seule est utilisée dans ce projet, et
c'est un choix délibéré à adopter par défaut :

```java
// ❌ Injection par champ — déconseillée : impossible de rendre le champ `final`,
// impossible d'instancier la classe sans le conteneur Spring (donc plus dur à tester),
// masque les dépendances circulaires jusqu'à l'exécution.
@Autowired
private ServiceOfferingRepository repository;

// ❌ Injection par setter — utile seulement pour une dépendance optionnelle, rare en pratique.
@Autowired
public void setRepository(ServiceOfferingRepository repository) { this.repository = repository; }

// ✅ Injection par constructeur — celle de ce projet, partout, via Lombok.
@Service
@RequiredArgsConstructor          // génère : public ServiceOfferingService(ServiceOfferingRepository r, ...) { this.r = r; ... }
public class ServiceOfferingService {
    private final ServiceOfferingRepository serviceOfferingRepository;   // final : immuable après construction
    private final QueueRepository queueRepository;
}
```

**Pourquoi l'injection par constructeur gagne toujours** :
1. Les champs peuvent être `final` → impossible d'oublier une dépendance ou de la réassigner par
   erreur ailleurs dans la classe.
2. La classe reste testable **sans** démarrer tout le contexte Spring : en test unitaire, tu
   peux faire `new ServiceOfferingService(mockRepo, mockQueueRepo, mockAudit)` directement.
3. Une dépendance circulaire (A a besoin de B qui a besoin de A) **échoue au démarrage** avec un
   message explicite, plutôt que de produire un bug silencieux découvert en production.

`@RequiredArgsConstructor` (Lombok) t'évite juste d'écrire ce constructeur à la main — mémorise
ce duo `@Service` + `@RequiredArgsConstructor` + champs `private final`, tu l'écriras des
centaines de fois dans ta carrière Spring.

---

## 11. Le cycle de vie d'une requête, de bout en bout

Prends `POST /api/v1/services` (créer un service) et suis le chemin exact que prend la requête,
fichier par fichier :

```
1. HTTP arrive sur le port 8080 (Tomcat embarqué, démarré par le starter-web)
        │
2. Chaîne de filtres Spring Security (déclarée dans SecurityConfig)
   → JwtAuthenticationFilter lit "Authorization: Bearer ...", valide le token,
     peuple le SecurityContext avec un CurrentUser
        │
3. Spring MVC route la requête vers ServiceController.create(...)
   (résolu via @RequestMapping("/api/v1/services") + @PostMapping)
        │
4. @Valid déclenche la validation de ServiceCreateRequest AVANT d'entrer dans la méthode
   → si une contrainte @NotBlank/@Size échoue : MethodArgumentNotValidException levée ici,
     la méthode du contrôleur n'est JAMAIS exécutée
        │
5. @RequiresPermission("SERVICE_MANAGE") sur la méthode → PermissionAspect (AOP)
   intercepte l'appel AVANT le corps de la méthode, vérifie la permission du rôle courant
        │
6. Le corps de ServiceController.create(...) s'exécute :
   OrganizationScope.resolve(currentUser, ...) puis appel à
   ServiceOfferingService.create(organizationId, userId, request)
        │
7. @Transactional (sur la classe ServiceOfferingService) ouvre une transaction DB
        │
8. Logique métier : vérifications (existsByOrganizationIdAndCode...),
   ServiceMapper.toEntity(request, organizationId) construit l'entité,
   serviceOfferingRepository.save(...) exécute l'INSERT SQL (via Hibernate)
        │
9. Une seconde écriture (queueRepository.save(...)) dans la MÊME transaction —
   tout réussit ou tout échoue ensemble (rollback automatique sur exception)
        │
10. auditLogService.record(...) — participe à la même transaction (voir §4, propagation)
        │
11. ServiceMapper.toResponse(saved) reconvertit l'entité en DTO de sortie —
    l'entité elle-même ne sort JAMAIS de la couche service
        │
12. Fin de la méthode service → @Transactional commit la transaction
        │
13. Retour au contrôleur → ResponseEntity.status(CREATED).body(ApiResponse.of(...))
        │
14. Spring MVC sérialise l'ApiResponse<ServiceResponse> en JSON (Jackson, starter-web)
        │
15. Si une exception a été levée à N'IMPORTE QUELLE étape 4-12 :
    GlobalExceptionHandler (@RestControllerAdvice) l'intercepte et produit
    une réponse JSON structurée avec le bon statut HTTP — le client ne voit
    jamais une exception Java brute.
```

Comprendre **cet ordre précis** (filtres de sécurité → routage → validation → autorisation fine →
logique métier transactionnelle → sérialisation, avec un filet de sécurité global pour les
erreurs) est la clé de voûte de Spring Boot — presque tout le reste du framework consiste à
brancher du comportement à l'une de ces étapes.

---

## 12. Configuration et profils (`application.yml`)

```yaml
spring:
  profiles:
    active: ${SPRING_PROFILES_ACTIVE:dev}      # ${VAR:défaut} : lit une variable d'env,
                                                  # sinon utilise "dev"
  jpa:
    hibernate:
      ddl-auto: validate                        # voir GUIDE_CONSTRUCTION_DEPUIS_ZERO.md Étape 2
app:
  jwt:
    secret: ${JWT_SECRET}                        # PAS de valeur par défaut : si absente,
                                                   # le démarrage échoue explicitement — voulu
                                                   # pour un secret qui ne doit jamais avoir
                                                   # de valeur faible par défaut en production
```

**Mécanisme des profils** : `application.yml` contient la config **commune**.
`application-dev.yml` et `application-docker.yml` ne contiennent que ce qui **diffère** par
environnement (ex: le mot de passe par défaut de la base en `dev`, absent en `docker` où il est
obligatoire). Spring Boot fusionne `application.yml` + `application-<profil actif>.yml` au
démarrage. Active un profil via la variable d'environnement `SPRING_PROFILES_ACTIVE`.

**`${VARIABLE:défaut}`** : syntaxe de placeholder Spring — lit une variable d'environnement, et
si elle est absente, utilise la valeur après `:`. **Omettre le `:défaut`** (comme pour
`JWT_SECRET`) force la variable à être fournie, sinon le contexte Spring refuse de démarrer —
un moyen simple d'empêcher un secret critique d'avoir une valeur par défaut faible.

Pour lire une propriété personnalisée (`app.jwt.secret`) dans ton code, deux approches
possibles : `@Value("${app.jwt.secret}")` sur un champ (rapide, pour une valeur isolée), ou une
classe `@ConfigurationProperties(prefix = "app.jwt")` (préférable dès que tu as plusieurs
propriétés liées entre elles — type-safe, testable indépendamment).

---

## 13. `src/test` : où et comment tester

**Règle** : `src/test/java/...` **reflète exactement** l'arborescence de `src/main/java/...` —
un test pour `ticket/service/TicketStateMachine.java` va dans
`test/.../ticket/service/TicketStateMachineTest.java`. Ça permet à Maven/ton IDE de savoir
immédiatement quel test correspond à quel code.

| Type | Suffixe | Dépendances | Exemple |
|---|---|---|---|
| Test unitaire | `...Test` | aucune (Mockito pour simuler les dépendances) | `TicketStateMachineTest`, `NextTicketSelectorServiceTest` (Mockito) |
| Test d'intégration | `...IntegrationTest` | vraie base PostgreSQL éphémère (Testcontainers) | `AuthIntegrationTest`, `TicketConcurrencyIntegrationTest` |

`AbstractIntegrationTest` (à la racine de `test/java/.../waitingroom/`, en dehors de tout module)
est une classe transverse aux tests, sur le même principe que `common/` pour le code de
production — mutualise le démarrage du conteneur PostgreSQL pour toutes les classes de test
d'intégration qui en héritent.

---

## 14. Bonnes pratiques et anti-patterns à éviter

- **Ne jamais retourner une entité JPA depuis un contrôleur.** Toujours passer par un DTO, même
  si ça semble redondant sur un cas simple. Une entité expose potentiellement des relations
  chargées paresseusement (`LazyInitializationException` hors session), des champs sensibles, et
  couple ton contrat API à ton schéma SQL — un changement de colonne casserait alors l'API sans
  qu'on l'ait décidé explicitement.
- **Garder les contrôleurs "fins".** Un contrôleur ne fait que : valider la forme de la requête
  (délégué à `@Valid`), vérifier une autorisation grossière (`@RequiresPermission`), appeler
  **un** service, formater la réponse. Toute règle métier (« ce code est-il déjà pris ? ») vit
  dans le service.
- **Un service = une transaction cohérente.** Si une opération métier doit écrire dans plusieurs
  tables (ex: créer un service **et** sa file), les deux écritures doivent être dans la même
  méthode `@Transactional`, jamais réparties entre deux appels HTTP séparés.
- **Ne jamais faire confiance à un identifiant d'organisation fourni par le client.** Il doit
  toujours être dérivé du token authentifié (voir `OrganizationScope`), jamais lu depuis le corps
  de la requête ou un paramètre — sinon rien n'empêche un attaquant de fournir l'id d'une autre
  organisation.
- **`ddl-auto: validate`, jamais `update`/`create` en dehors d'un prototype jetable.** Le schéma
  vit dans les migrations Flyway, pas dans les entités.
- **Distinguer une exception métier attendue d'une erreur technique.** Une `ConflictException`
  (code déjà pris) n'est pas un bug — c'est un cas prévu du domaine, avec son propre statut HTTP.
  Une `NullPointerException` non anticipée, elle, est un bug : elle doit remonter en `500` avec
  la stacktrace complète en log serveur (jamais dans la réponse au client), pour être corrigée.
- **Une méthode de repository dérivée du nom doit rester lisible.** Si le nom devient trop long
  ou ambigu (`findByOrganizationIdAndStatusAndCreatedAtBetweenOrderByCreatedAtDesc`), bascule sur
  `@Query` explicite ou une `Specification` — la lisibilité prime sur la concision du nom généré.

---

## 15. Check-list : "je veux ajouter une fonctionnalité X"

Utilise cet ordre à chaque nouvelle fonctionnalité — c'est la synthèse pratique de tout ce
document :

1. Le concept a-t-il besoin d'une nouvelle table ? → écris la migration Flyway d'abord
   (`V<n>__description.sql`).
2. Crée le package du module s'il n'existe pas encore (`src/main/java/.../<domaine>/`), avec les
   sous-dossiers `controller/ dto/ entity/ mapper/ repository/ service/`.
3. Écris l'entité (`entity/`), qui doit correspondre **exactement** à la migration.
4. Écris le repository (`repository/`), interface `JpaRepository`.
5. Écris les DTO d'entrée/sortie (`dto/`) avec leurs contraintes de validation.
6. Écris le mapper (`mapper/`).
7. Écris le service (`service/`) : logique métier, `@Transactional`, exceptions métier
   explicites en cas de règle violée.
8. Écris le contrôleur (`controller/`) : un endpoint = une méthode HTTP + un chemin +
   `@RequiresPermission` + délégation immédiate au service.
9. Ajoute la permission correspondante si besoin (migration de seed, voir
   `GUIDE_CONSTRUCTION_DEPUIS_ZERO.md` Étape 7).
10. Ajoute `OrganizationScope.verify(...)` sur chaque endpoint `/{id}` si la ressource est
    multi-tenant.
11. Écris au moins un test unitaire (logique métier pure) et vérifie manuellement chaque cas
    d'erreur attendu avec `curl`.
12. Vérifie que Swagger reflète correctement le nouvel endpoint (`/swagger-ui.html`).
