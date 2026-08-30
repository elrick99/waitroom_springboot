# Guide de construction — reconstruire ce projet seul, depuis un dossier vide

Ce document est un **plan d'apprentissage**, pas une documentation du projet existant. Il part
du principe que ton dossier est **vide** et te guide, étape par étape, comme si tu devais
reconstruire ce backend toi-même, sans assistance IA — dans l'ordre où un développeur
expérimenté l'aborderait naturellement.

Pour chaque étape tu trouveras :
- **Objectif** — ce que cette étape doit produire.
- **Notions à maîtriser avant de commencer** — ce qu'il faut savoir/rechercher.
- **Ce que tu dois faire** — la tâche, sans le code tout fait (à toi de l'écrire).
- **Comment savoir que c'est bon** — un test que tu peux faire toi-même pour valider.
- **Pièges classiques** — pour éviter de perdre du temps sur des erreurs connues.

> Une fois une étape terminée dans **ton** projet, tu peux comparer ta version à
> [`GUIDE_ETAPES_DEBUG.md`](./GUIDE_ETAPES_DEBUG.md), qui documente comment cette même étape a
> été résolue ici — utilise-le comme un corrigé, pas comme un point de départ.

## Sommaire

- [Étape 0 — Outillage et environnement](#étape-0--outillage-et-environnement)
- [Étape 1 — Squelette Spring Boot](#étape-1--squelette-spring-boot)
- [Étape 2 — Base de données et migrations (Flyway)](#étape-2--base-de-données-et-migrations-flyway)
- [Étape 3 — Modéliser le multi-tenant](#étape-3--modéliser-le-multi-tenant)
- [Étape 4 — Entités JPA et couche de persistance](#étape-4--entités-jpa-et-couche-de-persistance)
- [Étape 5 — Réponses API standardisées et gestion des erreurs](#étape-5--réponses-api-standardisées-et-gestion-des-erreurs)
- [Étape 6 — Authentification JWT](#étape-6--authentification-jwt)
- [Étape 7 — RBAC dynamique (permissions par rôle)](#étape-7--rbac-dynamique-permissions-par-rôle)
- [Étape 8 — Isolation multi-tenant au niveau applicatif](#étape-8--isolation-multi-tenant-au-niveau-applicatif)
- [Étape 9 — Organisations et inscription self-service](#étape-9--organisations-et-inscription-self-service)
- [Étape 10 — Utilisateurs](#étape-10--utilisateurs)
- [Étape 11 — Services et files d'attente](#étape-11--services-et-files-dattente)
- [Étape 12 — Guichets (counters)](#étape-12--guichets-counters)
- [Étape 13 — Tickets : cœur métier et concurrence](#étape-13--tickets--cœur-métier-et-concurrence)
- [Étape 14 — Rendez-vous (appointments)](#étape-14--rendez-vous-appointments)
- [Étape 15 — Écrans d'affichage (displays)](#étape-15--écrans-daffichage-displays)
- [Étape 16 — Audit et statistiques](#étape-16--audit-et-statistiques)
- [Étape 17 — Temps réel (WebSocket/STOMP)](#étape-17--temps-réel-websocketstomp)
- [Étape 18 — Documentation Swagger/OpenAPI](#étape-18--documentation-swaggeropenapi)
- [Étape 19 — Tests automatisés](#étape-19--tests-automatisés)
- [Étape 20 — Docker et déploiement](#étape-20--docker-et-déploiement)
- [Comment progresser sans te bloquer](#comment-progresser-sans-te-bloquer)

---

## Étape 0 — Outillage et environnement

**Objectif** : avoir un environnement de développement fonctionnel avant d'écrire une ligne
métier.

**Notions à maîtriser avant de commencer** :
- Différence JDK / JRE, gestion de versions Java (`JAVA_HOME`).
- Rôle de Maven (`pom.xml`, cycle de vie `compile`/`test`/`package`).
- PostgreSQL : rôle, base, `psql` en ligne de commande.
- Ce qu'est un conteneur Docker et pourquoi on l'utilise en dev (isolation, reproductibilité).

**Ce que tu dois faire** :
1. Installer **JDK 21** (pas une version plus récente — vérifie la compatibilité de Lombok si tu
   choisis une version plus haute, c'est une source d'erreurs classique).
2. Installer Maven, PostgreSQL 16, et un runtime Docker (Docker Desktop ou une alternative
   légère comme colima).
3. Créer un dossier de projet vide et l'initialiser en dépôt git (`git init`).

**Comment savoir que c'est bon** :
```bash
java -version     # doit afficher 21.x
mvn -version      # doit utiliser le JDK 21
pg_isready         # doit répondre "accepting connections"
docker ps          # ne doit pas renvoyer d'erreur de connexion au daemon
```

**Pièges classiques** : une machine avec plusieurs JDK installés utilise souvent le mauvais par
défaut — toujours vérifier `JAVA_HOME` explicitement avant de lancer Maven.

---

## Étape 1 — Squelette Spring Boot

**Objectif** : un projet Spring Boot qui démarre, avec la structure de packages que tu vas
utiliser pour tout le reste.

**Notions à maîtriser avant de commencer** :
- Ce qu'est Spring Boot (auto-configuration, starters, `@SpringBootApplication`).
- La différence entre une architecture **en couches par type** (controller/service/repository à
  la racine) et une architecture **modulaire par domaine métier** (un package par fonctionnalité,
  chacun avec ses propres controller/service/repository/entity/dto).

**Ce que tu dois faire** :
1. Générer un projet via [start.spring.io](https://start.spring.io) (Maven, Java 21) avec les
   dépendances : Spring Web, Spring Data JPA, Spring Security, Validation, WebSocket, PostgreSQL
   Driver, Lombok.
2. Choisir une organisation de packages **par domaine métier** (`auth`, `user`, `organization`,
   `service`, `queue`, `counter`, `ticket`, `appointment`, `display`, `audit`, `statistics`,
   plus un package `common` pour ce qui est transverse) — c'est un choix d'architecture
   assumé, pas une obligation Spring : documente pourquoi tu le fais (lisibilité, un module =
   une responsabilité claire à mesure que le projet grossit).
3. Créer une classe de configuration `common/response` pour un futur format de réponse uniforme
   (tu la rempliras à l'étape 5).
4. Vérifier que l'application démarre sans base de données configurée (retire temporairement la
   dépendance JPA si besoin, ou configure une base en mémoire) juste pour valider le squelette.

**Comment savoir que c'est bon** :
```bash
mvn spring-boot:run
# doit afficher "Started <NomApplication> in X seconds" sans exception
```

**Pièges classiques** : ajouter Spring Data JPA sans base configurée fait échouer le démarrage —
normal, tu la connecteras à l'étape 2.

---

## Étape 2 — Base de données et migrations (Flyway)

**Objectif** : une gestion de schéma versionnée et reproductible, jamais laissée à la charge
d'Hibernate.

**Notions à maîtriser avant de commencer** :
- Pourquoi on évite `ddl-auto: update` en production (schéma imprévisible, pas d'historique, pas
  de rollback).
- Le principe de Flyway : des fichiers `V<numéro>__description.sql` appliqués une fois, dans
  l'ordre, avec un historique stocké en base (`flyway_schema_history`).
- SQL de base : `CREATE TABLE`, contraintes `CHECK`, `UNIQUE`, `FOREIGN KEY`.

**Ce que tu dois faire** :
1. Ajouter les dépendances Flyway (`flyway-core`, `flyway-database-postgresql`).
2. Configurer `spring.datasource.*` et `spring.flyway.enabled: true`, avec
   `spring.jpa.hibernate.ddl-auto: validate` (Hibernate vérifie, ne modifie jamais).
3. Créer une première migration `V1__create_organizations.sql` avec une seule table simple, pour
   valider la mécanique avant de modéliser tout le schéma métier.
4. Séparer la configuration par profil (`application.yml`, `application-dev.yml`,
   `application-docker.yml`) dès maintenant — tu éviteras de tout réécrire plus tard.

**Comment savoir que c'est bon** :
```bash
mvn spring-boot:run
psql -U <user> -d <db> -c "SELECT version, description, success FROM flyway_schema_history;"
# doit lister V1, success = t
```

**Pièges classiques** : ne **jamais** modifier une migration déjà appliquée (ça casse le
checksum Flyway) — toute correction de schéma passe par un nouveau fichier `V<n+1>__*.sql`.

---

## Étape 3 — Modéliser le multi-tenant

**Objectif** : décider, avant d'écrire la moindre entité, comment l'isolation entre
établissements (tenants) sera garantie.

**Notions à maîtriser avant de commencer** :
- Les trois stratégies classiques de multi-tenance : bases séparées, schémas séparés, ou
  **colonne discriminante partagée** (`organization_id` sur chaque table métier) — cette
  dernière est la plus simple à opérer et convient à ce projet.
- Pourquoi utiliser un `UUID` plutôt qu'un entier auto-incrémenté comme identifiant public (pas
  de fuite d'information sur le volume de données, pas de collision en cas de fusion de bases).

**Ce que tu dois faire** :
1. Décider : chaque table métier porte-t-elle une **association JPA** (`@ManyToOne` vers
   `Organization`) ou un simple **champ `UUID organizationId`** ? Réfléchis aux conséquences :
   une association charge l'objet lié (risque de fuite entre tenants si mal maîtrisée) contre un
   champ simple qui force des requêtes explicites, filtrées à la main. Documente ton choix et
   assume-le pour tout le reste du projet — ne mélange pas les deux approches.
2. Écrire la règle au niveau SQL : une contrainte `CHECK` qui empêche un rôle "plateforme"
   (super-administrateur global) d'être rattaché à un tenant, si ton projet a besoin d'un tel
   rôle.
3. Poser, sur papier, la règle générale que tu appliqueras plus tard dans le code : **d'où vient
   l'`organizationId` utilisé dans chaque requête ?** (Réponse à trouver toi-même à l'étape 6 :
   jamais du client, toujours du token authentifié.)

**Comment savoir que c'est bon** : tu dois pouvoir répondre en une phrase, sans hésiter, à "si
demain j'ajoute une table, comment est-ce que je m'assure qu'un utilisateur ne voit que les
données de son organisation ?"

**Pièges classiques** : repousser cette décision à plus tard — elle infuse absolument tout le
reste du code (chaque requête, chaque contrôleur, chaque test), la changer après coup est très
coûteux.

---

## Étape 4 — Entités JPA et couche de persistance

**Objectif** : une couche de persistance qui reflète exactement le schéma SQL, sans jamais
exposer les entités JPA directement au client.

**Notions à maîtriser avant de commencer** :
- `@Entity`, `@Id`, stratégies de génération d'identifiant, `@MappedSuperclass` pour factoriser
  les champs communs (id, timestamps).
- Pourquoi ne **jamais** retourner une entité JPA depuis un contrôleur REST (couplage
  base/API, risque d'exposer des champs sensibles, boucles infinies de sérialisation sur les
  relations bidirectionnelles) — introduire un DTO dédié par réponse.
- Repository Spring Data JPA (`JpaRepository`), requêtes dérivées du nom de méthode vs
  `@Query` natif.

**Ce que tu dois faire**, pour **chaque** entité que ton schéma définit :
1. Écrire la migration Flyway correspondante d'abord.
2. Écrire l'entité JPA qui correspond exactement à la table (types, nullabilité, contraintes).
3. Écrire un repository Spring Data dédié.
4. Écrire au moins un DTO de sortie et un mapper simple (entité → DTO) — ne jamais faire
   confiance à une sérialisation Jackson automatique de l'entité.

**Comment savoir que c'est bon** :
```bash
mvn spring-boot:run
# "Schema-validation" ne doit lever aucune erreur au boot — c'est la preuve que l'entité
# correspond exactement à la migration.
```

**Pièges classiques** : ajouter un champ à une entité sans créer la migration correspondante
(`Schema-validation: missing column` au démarrage). La règle : toute modification de schéma
commence **toujours** par une migration, jamais par l'entité en premier.

---

## Étape 5 — Réponses API standardisées et gestion des erreurs

**Objectif** : un format de réponse JSON cohérent sur toute l'API, et une conversion centralisée
de toute exception en réponse HTTP propre — avant même d'avoir beaucoup d'endpoints, pour ne pas
avoir à le refaire partout après coup.

**Notions à maîtriser avant de commencer** :
- `@RestControllerAdvice` et `@ExceptionHandler` — comment Spring intercepte les exceptions
  levées n'importe où dans la pile d'appel d'une requête.
- La distinction entre une exception **métier** attendue (ressource introuvable, conflit...) et
  une exception **technique** imprévue (bug) — les deux doivent produire des réponses différentes
  mais jamais exposer une stacktrace brute au client.

**Ce que tu dois faire** :
1. Définir une enveloppe de réponse générique (succès/échec, message, données) et une enveloppe
   de pagination.
2. Créer une hiérarchie d'exceptions métier minimale (`ResourceNotFoundException`,
   `ConflictException`, etc.), chacune portant son propre statut HTTP et un code d'erreur
   stable (utile côté client pour distinguer les cas sans parser le message texte).
3. Écrire un `@RestControllerAdvice` unique qui traduit : ces exceptions métier, les erreurs de
   validation (`MethodArgumentNotValidException`), les conflits d'accès concurrent
   (`OptimisticLockingFailureException`), les violations de contrainte SQL
   (`DataIntegrityViolationException`), et tout le reste en `500` générique (en journalisant la
   stacktrace complète côté serveur, jamais côté client).

**Comment savoir que c'est bon** : provoque volontairement chaque type d'erreur avec `curl` et
vérifie le couple (statut HTTP, structure JSON) à chaque fois — jamais de stacktrace brute dans
la réponse.

**Pièges classiques** : un `permitAll` ou un handler trop large qui masque des erreurs qui
devraient être des `4xx` précis derrière un `500` générique — sois spécifique.

---

## Étape 6 — Authentification JWT

**Objectif** : un cycle d'authentification stateless complet (login, token d'accès, token de
rafraîchissement), sans session serveur.

**Notions à maîtriser avant de commencer** :
- Ce qu'est un JWT (header/payload/signature), la différence entre signer et chiffrer (un JWT
  signé n'est **pas** confidentiel, il est seulement infalsifiable).
- `OncePerRequestFilter` et la chaîne de filtres Spring Security — où s'insère un filtre
  d'authentification personnalisé.
- Le `SecurityContext` : comment y peupler un principal authentifié à partir d'un token décodé.
- Hachage de mot de passe (BCrypt) — jamais de mot de passe en clair, jamais un simple hash sans
  sel.

**Ce que tu dois faire** :
1. Choisir une bibliothèque JWT, générer une paire de tokens (accès court, rafraîchissement
   long) au login.
2. Écrire un filtre qui lit l'en-tête `Authorization: Bearer <token>`, valide la signature et
   l'expiration, et peuple le contexte de sécurité avec les informations extraites **du token
   signé** — jamais construites à partir d'un identifiant fourni par le client.
3. Configurer explicitement, dans ta config Spring Security, la liste exhaustive des chemins
   publics (`permitAll`) — évite les patterns larges type `/auth/**` qui couvriraient
   involontairement des endpoints qui devraient exiger un token (ex: déconnexion, changement de
   mot de passe).
4. Stocker les tokens de rafraîchissement en base pour pouvoir les révoquer.

**Comment savoir que c'est bon** :
```bash
# Un endpoint protégé sans token → 401
curl -s -o /dev/null -w "%{http_code}\n" http://localhost:8080/api/v1/<endpoint-protégé>
# Avec un token valide → 200
# Avec un token expiré/altéré → 401, pas 500
```

**Pièges classiques** : un `permitAll` en blanc qui couvre plus de chemins que prévu (piège
courant : `/auth/**` couvre aussi les sous-chemins qui devraient être protégés) ; une clé de
signature trop courte (JJWT exige au moins 256 bits pour HS256, donc 32 caractères minimum).

---

## Étape 7 — RBAC dynamique (permissions par rôle)

**Objectif** : autoriser ou refuser une action selon le rôle de l'utilisateur, sans coder les
règles en dur dans chaque contrôleur.

**Notions à maîtriser avant de commencer** :
- Différence entre **authentification** (qui es-tu ?) et **autorisation** (as-tu le droit ?).
- RBAC statique (rôles codés dans les annotations Spring Security) vs RBAC **dynamique** (les
  permissions par rôle sont stockées en base, modifiables sans redéploiement).
- La programmation orientée aspect (AOP) — comment intercepter une méthode annotée pour exécuter
  une vérification avant son corps.

**Ce que tu dois faire** :
1. Modéliser en base : une table de permissions atomiques (ex: `SERVICE_MANAGE`,
   `TICKET_CREATE`...) et une table d'association rôle ↔ permission, avec la possibilité de
   surcharger le mapping par organisation si tu veux aller plus loin.
2. Créer une annotation personnalisée (ex: `@RequiresPermission("CODE")`) et un aspect qui
   l'intercepte, résout le rôle de l'utilisateur courant, et vérifie en base qu'il a bien la
   permission demandée avant de laisser la méthode s'exécuter.
3. Définir un mapping par défaut raisonnable pour chaque rôle de ton domaine métier (qui peut
   tout faire, qui a un accès en lecture seule, etc.) via une migration de seed.

**Comment savoir que c'est bon** : avec un compte au rôle limité, appelle un endpoint qui exige
une permission qu'il n'a pas → `403`, avec un code d'erreur explicite, pas une exception brute.

**Pièges classiques** : oublier l'annotation sur un nouvel endpoint (rien ne t'en empêche
techniquement) — un audit périodique par grep de tous les contrôleurs contre la liste des
endpoints sensibles est une bonne discipline à prendre tôt.

---

## Étape 8 — Isolation multi-tenant au niveau applicatif

**Objectif** : garantir, **dans le code**, que la décision d'architecture de l'étape 3 est
réellement appliquée à chaque requête — pas seulement en théorie.

**Notions à maîtriser avant de commencer** :
- Pourquoi une contrainte SQL seule ne suffit pas : elle empêche des données incohérentes, mais
  pas un utilisateur authentifié de **lire** les données d'un autre tenant s'il devine un
  identifiant.
- Pourquoi répondre `404` plutôt que `403` sur une ressource d'un autre tenant (un `403`
  confirmerait son existence ailleurs — une fuite d'information subtile mais réelle).

**Ce que tu dois faire** :
1. Écrire un composant central avec deux responsabilités : (a) pour les endpoints de
   liste/création, dériver systématiquement l'`organizationId` à utiliser depuis l'utilisateur
   authentifié (sauf pour un éventuel rôle "plateforme" qui peut en spécifier un explicitement) ;
   (b) pour les endpoints portant sur une ressource déjà identifiée par son id, vérifier après
   chargement que son `organizationId` correspond à celui de l'appelant, sinon lever une
   exception "ressource introuvable".
2. Appeler ce composant dans **chaque** contrôleur, sur **chaque** endpoint qui charge une
   ressource par id — avant toute lecture ou mutation.
3. Écrire un test qui automatise la vérification sur tous tes modules à la fois plutôt que de la
   refaire manuellement à chaque nouvel endpoint.

**Comment savoir que c'est bon** :
```bash
# Deux comptes de deux organisations différentes ; une ressource créée par le compte B.
# Le compte A doit recevoir 404 sur cette ressource, jamais 200 ni 403.
```

**Pièges classiques** : c'est le genre de règle qu'il est facile d'oublier sur un endpoint ajouté
tardivement — un test automatisé transverse (plutôt qu'une vérification manuelle module par
module) est la seule façon fiable de la garder correcte dans la durée.

---

## Étape 9 — Organisations et inscription self-service

**Objectif** : le point d'entrée qui crée un tenant et son premier compte administrateur en une
seule opération atomique.

**Notions à maîtriser avant de commencer** :
- Transactions Spring (`@Transactional`) — pourquoi la création de l'organisation et de son
  premier utilisateur doivent réussir ou échouer ensemble (pas d'organisation orpheline sans
  administrateur).

**Ce que tu dois faire** :
1. Un endpoint public d'inscription qui crée l'organisation et un compte administrateur associé
   dans la même transaction, retourne directement une session (tokens) pour éviter un
   aller-retour de connexion immédiat.
2. Un CRUD classique sur les organisations, réservé au rôle "plateforme" en pratique via les
   permissions de l'étape 7 (un administrateur d'organisation ne doit voir que la sienne, via
   l'isolation de l'étape 8).

**Comment savoir que c'est bon** : réinscrire deux fois le même identifiant d'organisation doit
échouer proprement (`409`, pas une violation de contrainte SQL brute qui remonterait en `500`).

---

## Étape 10 — Utilisateurs

**Objectif** : CRUD des comptes au sein d'une organisation, avec gestion de rôle et de statut.

**Ce que tu dois faire** : endpoints de création/lecture/modification, activation/désactivation
(suppression **logique**, pas de `DELETE` physique — tu veux garder l'historique lié), et
changement de rôle séparé de la modification générale (une permission dédiée, plus sensible).
Vérifie que le mot de passe est haché avant stockage et jamais renvoyé dans aucune réponse.

**Comment savoir que c'est bon** : inspecte directement la table en base après une création —
le champ mot de passe ne doit **jamais** ressembler à du texte clair.

---

## Étape 11 — Services et files d'attente

**Objectif** : modéliser ce qu'une organisation propose (ses "services", ex: guichet accueil,
service X) et la file d'attente associée à chacun.

**Notions à maîtriser avant de commencer** :
- Relation 1:1 en JPA/SQL, et comment garantir qu'elle ne se brise jamais (pas de service sans
  file, pas de file orpheline).

**Ce que tu dois faire** : créer un service doit créer sa file dans la **même** transaction.
Réfléchis à l'unicité de certains champs (code, préfixe de ticket) : doit-elle être globale ou
**par organisation** ? (Indice : deux organisations différentes doivent pouvoir réutiliser les
mêmes codes sans se gêner — retourne à l'étape 3 si ce n'est pas évident.)

**Comment savoir que c'est bon** : créer un service puis lister les files doit toujours montrer
exactement une file par service, jamais zéro, jamais deux.

---

## Étape 12 — Guichets (counters)

**Objectif** : les points de service physiques/virtuels où un agent traite les tickets.

**Ce que tu dois faire** : un guichet peut être rattaché à plusieurs services. Impose la règle
"un agent ne peut être connecté qu'à un seul guichet à la fois" à **deux niveaux** : une
contrainte d'unicité en base (filet de sécurité ultime) **et** une vérification applicative
explicite avant d'écrire (pour un message d'erreur clair plutôt qu'une violation de contrainte
brute qui remonterait mal formatée).

**Comment savoir que c'est bon** : connecter un agent déjà connecté ailleurs à un second guichet
doit échouer en `409` avec un code d'erreur explicite.

---

## Étape 13 — Tickets : cœur métier et concurrence

**Objectif** : le module le plus exigeant du projet. Prends ton temps ici — c'est celui où les
raccourcis se payent le plus cher.

**Notions à maîtriser avant de commencer** (recherche-les en profondeur avant de coder) :
- **Machine à états** : modéliser explicitement les transitions autorisées d'un statut à
  l'autre, centraliser cette règle en un seul endroit vérifié avant **chaque** changement de
  statut — jamais dispersée en `if` dans chaque méthode de service.
- **Verrouillage pessimiste SQL** (`SELECT ... FOR UPDATE`) : nécessaire dès que plusieurs
  requêtes concurrentes peuvent lire-puis-écrire la même ligne (ex: générer un numéro de ticket
  sans jamais produire deux fois le même numéro).
- **`SKIP LOCKED`** : permet à deux agents qui demandent "le prochain ticket" simultanément
  d'obtenir chacun un ticket différent immédiatement, sans que l'un attende que l'autre libère
  son verrou.
- **Verrouillage optimiste** (`@Version` JPA) comme alternative légère quand les collisions sont
  rares plutôt que systématiques.
- Pourquoi une boucle applicative "lire une ligne, la modifier, l'écrire" répétée sur plusieurs
  lignes liées peut **deadlocker** sous forte charge — et pourquoi une seule requête SQL atomique
  (ex: une CTE avec verrouillage puis mise à jour en masse) évite ce problème par construction.

**Ce que tu dois faire**, dans cet ordre :
1. Dessiner la machine à états sur papier (quels statuts, quelles transitions valides) avant
   d'écrire du code.
2. Implémenter la numérotation des tickets avec un verrou explicite, en réfléchissant à la
   remise à zéro (jamais/quotidienne/mensuelle) **par service** — pas une séquence SQL globale,
   incompatible avec cette exigence en multi-tenant.
3. Implémenter la sélection du prochain ticket avec `SKIP LOCKED`, en définissant clairement ta
   priorité de sélection (ex: urgence d'abord, puis un ratio équitable entre files, puis FIFO).
4. **Avant** d'écrire le recalcul de position dans la file, prototype-le à la main dans `psql`
   avec plusieurs sessions concurrentes ouvertes (`\watch` ou simplement deux terminaux qui
   lancent des transactions en parallèle) pour observer un deadlock potentiel **avant** de le
   découvrir en production.

**Comment savoir que c'est bon** :
```bash
# Deux appels "ticket suivant" quasi simultanés sur le même guichet :
curl -s -X POST <endpoint-call-next> -H "..." &
curl -s -X POST <endpoint-call-next> -H "..." &
wait
# Aucun des deux ne doit planter ; ils ne doivent jamais retourner le même ticket.
```
Écris ensuite un vrai test d'intégration avec plusieurs threads réels contre une vraie base
(Testcontainers) — c'est la seule façon fiable de valider ce module, un test manuel ponctuel ne
suffit pas à détecter une race condition rare.

**Pièges classiques** : ce module invite naturellement à des solutions "élégantes" en Java
(boucles, verrous applicatifs, verrous consultatifs) qui semblent correctes en test unitaire mais
deadlockent sous charge réelle — préfère une requête SQL unique et atomique dès que plusieurs
lignes liées doivent être mises à jour de façon cohérente.

---

## Étape 14 — Rendez-vous (appointments)

**Objectif** : un cycle de vie parallèle à celui du ticket, qui se rejoint à l'arrivée du client.

**Ce que tu dois faire** : modélise le cycle (planifié → confirmé → arrivé/annulé/absent),
et fais en sorte que l'enregistrement de l'arrivée délègue à la logique de création de ticket de
l'étape 13 plutôt que de la dupliquer — lie le rendez-vous et le ticket généré dans les deux sens.

---

## Étape 15 — Écrans d'affichage (displays)

**Objectif** : un mécanisme d'authentification différent pour un type de client différent (un
écran n'a pas d'utilisateur humain derrière lui).

**Notions à maîtriser avant de commencer** :
- Pourquoi un token d'appareil opaque (pas un JWT) peut être préférable ici, et pourquoi il ne
  doit **jamais** être stocké en clair en base (hache-le, compare le hash à l'authentification —
  déterministe, donc sans sel aléatoire, sinon impossible de le retrouver).

**Ce que tu dois faire** : un second filtre de sécurité, indépendant du filtre JWT, qui lit un
en-tête dédié et authentifie l'écran par correspondance de hash. Affiche le token en clair une
seule fois, à sa création — il ne doit plus jamais être récupérable ensuite.

---

## Étape 16 — Audit et statistiques

**Objectif** : traçabilité des actions importantes, et agrégations en lecture seule.

**Notions à maîtriser avant de commencer** :
- Propagation transactionnelle Spring (`REQUIRED` vs `REQUIRES_NEW`) — un enregistrement d'audit
  qui référence une entité venant d'être créée dans la même opération métier doit **participer**
  à la même transaction, pas en ouvrir une nouvelle (sinon il tente de référencer une ligne pas
  encore validée en base, invisible depuis une transaction séparée).

**Ce que tu dois faire** : un point d'enregistrement d'audit appelé après chaque mutation
significative dans chaque service métier, et des endpoints de statistiques en lecture seule
uniquement (pas de piège de concurrence ici, mais vérifie chaque chiffre affiché contre une
requête SQL équivalente pour détecter une erreur d'agrégation).

---

## Étape 17 — Temps réel (WebSocket/STOMP)

**Objectif** : pousser les événements métier (ticket appelé, file mise à jour...) vers les
clients connectés, sans qu'ils aient à interroger l'API en boucle.

**Notions à maîtriser avant de commencer** :
- STOMP par-dessus WebSocket, le modèle publish/subscribe par topic.
- Pourquoi l'authentification doit se faire **à la frame `CONNECT`**, pas seulement au handshake
  HTTP initial (une connexion WebSocket est persistante, la vérifier une fois au handshake ne
  suffit pas si tu veux aussi contrôler chaque abonnement).

**Ce que tu dois faire** : un intercepteur qui valide le token à la connexion, et qui vérifie,
à **chaque** abonnement à un topic, que le topic demandé appartient bien à l'organisation de
l'utilisateur connecté (retour à l'étape 8 : l'isolation multi-tenant s'applique aussi ici).

---

## Étape 18 — Documentation Swagger/OpenAPI

**Objectif** : une spec OpenAPI exacte, générée depuis le code plutôt que maintenue à la main en
parallèle (qui diverge toujours au bout d'un moment).

**Ce que tu dois faire** : ajoute springdoc-openapi, annote tes schémas de sécurité
(bearer JWT, token d'écran), et si tu veux éviter de répéter les mêmes annotations d'erreur sur
chaque endpoint, écris un personnalisateur qui déduit automatiquement les réponses d'erreur
pertinentes depuis la forme réelle de chaque endpoint (public ou non, avec variable de chemin ou
non...).

**Comment savoir que c'est bon** : ouvre `/swagger-ui.html`, essaie un endpoint protégé sans
token authentifié au préalable — il doit refléter exactement le comportement réel de l'API,
jamais un statut ou une sécurité par défaut incorrecte.

---

## Étape 19 — Tests automatisés

**Objectif** : une suite de tests qui verrouille les comportements critiques, pour pouvoir
modifier le code en confiance ensuite.

**Notions à maîtriser avant de commencer** :
- Différence test unitaire (Mockito, isolé) vs test d'intégration (Testcontainers, vraie base
  PostgreSQL éphémère).
- Pourquoi mocker la base de données pour tester une logique de concurrence SQL (verrous,
  `SKIP LOCKED`) donne une fausse confiance — un mock ne peut pas reproduire un vrai comportement
  de verrouillage Postgres sous charge.

**Ce que tu dois faire**, par priorité :
1. Tests unitaires sur ta logique pure (machine à états, algorithme de sélection, génération de
   numéro) — rapides, nombreux, sans dépendance externe.
2. Un test d'intégration de bout en bout du cycle d'authentification.
3. Un test de concurrence réelle avec plusieurs threads contre une vraie base
   (Testcontainers) sur le module tickets — c'est le seul type de test qui peut réellement
   attraper une race condition.
4. Un test transverse de l'isolation multi-tenant sur **tous** tes modules à la fois (étape 8).

**Comment savoir que c'est bon** : `mvn test` doit passer entièrement, et un test qui échoue doit
pointer précisément le problème via son message d'assertion — si ce n'est pas le cas, améliore le
message avant de corriger le bug.

---

## Étape 20 — Docker et déploiement

**Objectif** : rendre l'application lançable en une commande, identique en dev et en
déploiement.

**Notions à maîtriser avant de commencer** :
- Build **multi-stage** Docker : une image de build (avec Maven/JDK complet) et une image
  d'exécution minimale (juste le JRE + le jar), pour ne pas expédier les outils de build en
  production.
- Pourquoi exécuter le conteneur avec un utilisateur non-root.

**Ce que tu dois faire** :
1. Un `Dockerfile` en deux étapes (build, puis exécution sur une image JRE légère type Alpine).
2. Un `docker-compose.yml` qui orchestre l'application et sa base de données, avec un
   `healthcheck` sur la base et une dépendance de démarrage (`depends_on: condition:
   service_healthy`) pour que l'application n'essaie pas de se connecter avant que Postgres soit
   prêt.
3. Un profil de configuration dédié (`docker`) qui **exige** ses secrets via variables
   d'environnement, sans valeur par défaut — le conteneur doit refuser de démarrer plutôt que de
   tourner avec un secret par défaut faible.

**Comment savoir que c'est bon** :
```bash
docker compose up --build
docker compose ps                 # les deux services doivent être "healthy"/"up"
```

---

## Comment progresser sans te bloquer

- **Une étape à la fois, dans l'ordre** — chaque étape s'appuie sur des décisions prises à
  l'étape précédente (en particulier les étapes 3, 6 et 8, qui infusent tout le reste).
- **Écris la migration SQL avant l'entité, l'entité avant le contrôleur** — ne code jamais une
  couche sans que celle d'en dessous existe déjà et soit vérifiée.
- **Valide chaque étape avec une commande concrète** (`curl`, `psql`, `mvn test`) avant de
  passer à la suivante — ne laisse jamais s'accumuler plus d'une étape non vérifiée.
- **Recherche les concepts listés en "notions à maîtriser" par toi-même** (documentation
  officielle Spring, PostgreSQL) avant de foncer sur l'implémentation — comprendre le
  **pourquoi** d'un mécanisme (verrouillage, propagation transactionnelle, isolation
  multi-tenant) est ce qui te permettra de résoudre un problème inédit plus tard, pas
  seulement de recopier un pattern.
- **Si tu bloques longtemps sur une étape**, va lire la section correspondante de
  [`GUIDE_ETAPES_DEBUG.md`](./GUIDE_ETAPES_DEBUG.md) — elle documente les pièges déjà rencontrés
  sur ce projet précis (voir en particulier son Annexe B, "Incidents rencontrés"), mais essaie
  d'abord par toi-même : l'objectif de ce document est que tu puisses reconstruire ce projet, ou
  un projet similaire, sans dépendre de ce corrigé.
