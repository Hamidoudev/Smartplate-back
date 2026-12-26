# smartplate (backend)

API Spring Boot de **Mali SmartPlate** : authentification, propriétaires, véhicules, dossiers d'immatriculation,
documents, prévalidation IA, plaques et QR signés, vérification, anomalies, statistiques, audit.

Projets liés (dossiers séparés) : `smartplate-front` (interface Next.js) et `smartplate-ai` (service OCR/IA Python).

## Intégrer ces fichiers dans le projet Initializr

Copier le contenu de ce dossier **par-dessus** `C:\WORK-SRC\smartplate` en acceptant les remplacements :

| Fichier / dossier | Action |
|---|---|
| `pom.xml` | remplacé (Spring Boot 3.5, Java 17, JWT, Flyway, Swagger, ZXing…) |
| `src/main/resources/application.properties` | remplacé |
| `src/main/resources/db/migration/` | ajouté (V1 à V4) |
| `src/main/java/smart/plate/smartplate/` | ajouté (packages `controller`, `service`, `repository`, `entity`, `dto`…) ; `SmartplateApplication.java` remplacé |
| `src/test/java/...` | ajouté ; `SmartplateApplicationTests.java` remplacé (désactivé : il exige PostgreSQL) |
| `compose.yaml` | remplacé : base PostgreSQL **avec PostGIS** |
| `Dockerfile`, `.dockerignore`, `README.md` | ajoutés |

Ensuite : ajouter `data/` dans `.gitignore` (dossier où sont stockés les documents déposés) et, dans IntelliJ,
**Maven > Reload project**. JDK 17 ou plus.

## Lancer

```bash
docker compose up -d db      # PostgreSQL + PostGIS, accessible sur localhost:5433
```

Puis lancer `SmartplateApplication` depuis IntelliJ (ou `./mvnw spring-boot:run`).

- API : http://localhost:8080
- Swagger : http://localhost:8080/swagger-ui.html (bouton « Authorize » avec le jeton de `/api/auth/login`)
- Compte administrateur de développement : `admin@smartplate.ml` / `ChangeMe!2026` (voir `application.properties`)

Les migrations Flyway créent toutes les tables au premier démarrage.

**Service IA** : à la soumission d'un dossier, le backend appelle `smartplate-ai` (port 8000 par défaut).
S'il n'est pas lancé, le dossier passe simplement en examen humain (`PROCESSING_ERROR`) : l'API reste utilisable.

## Réglages personnels de ta machine

Pour utiliser **ton PostgreSQL local** plutôt que la base Docker : copier `application-local.properties.example` en `application-local.properties`
(à côté de `pom.xml`) et y mettre l'URL, l'utilisateur et le mot de passe. Ce fichier est lu automatiquement et **n'est jamais écrasé** quand tu
décompresses une nouvelle version du projet (il n'est pas dans l'archive). Pense à l'ajouter à `.gitignore`.

## Dépannage

**La prévalidation IA est toujours en « erreur de traitement »** : ouvrir le dossier (côté administration, « Examiner ») : le panneau d'analyse affiche
la cause exacte (contrôle « Service IA : appel impossible »), et la même ligne figure dans la console du backend (`Analyse IA impossible pour le dossier ...`).
`Connection refused` : service IA éteint ou mauvaise adresse (`AI_SERVICE_URL`, par défaut `http://localhost:8000`) ; `500` : voir la console du
service IA (la trace Python) ; `Read timed out` : première lecture OCR lente, réessayer. Une pièce illisible ne donne **pas** cette erreur : le dossier
passe en « examen requis ».

**`Connection to localhost:5433 refused`** : l'application cherche la base Docker du projet (port 5433) et elle n'est pas démarrée. Soit
`docker compose up -d db`, soit créer `application-local.properties` (voir ci-dessus) pour viser ton PostgreSQL local sur le port 5432.

**`FATAL: authentification par mot de passe échouée pour l'utilisateur « smartplate »`** (SQL State 28P01) : l'application a joint un
PostgreSQL qui n'est pas celui du `compose.yaml` (souvent un PostgreSQL installé sur la machine, qui occupe le port 5432 et ne connaît pas
l'utilisateur `smartplate`). La base du projet est donc exposée sur le port **5433** : vérifier que `application.properties` utilise
`jdbc:postgresql://localhost:5433/smartplate`, puis `docker compose down` et `docker compose up -d db`. Pour repartir d'une base vide
(mot de passe ou données incohérents) : `docker compose down -v`.

**`java: error: release version 5 not supported`** : IntelliJ n'a pas (re)chargé le `pom.xml` et utilise un niveau de langage par défaut
trop ancien. Solution : onglet **Maven** > « Reload All Maven Projects », puis `File > Project Structure` : *Project SDK* = JDK 17 ou 21
et *Language level* = « SDK default ». Vérifier aussi `Settings > Build, Execution, Deployment > Compiler > Java Compiler` : « Project bytecode
version » = 17 (ou vide) et aucune ligne de module à 5. Puis `Build > Rebuild Project`.

**`smartplate.jwt.secret ... doit contenir au moins 16 caractères`** : le secret des jetons de connexion est trop court. Il vient de
`application.properties`, de `application-local.properties` ou d'une variable d'environnement `JWT_SECRET` (qui a priorité). Mettre une
valeur d'au moins 32 caractères (entre 16 et 31 : accepté en développement avec un avertissement). Le secret des QR (`QR_SECRET`) exige 32.

**`java.lang.ExceptionInInitializerError` / `com.sun.tools.javac.tree.EndPosTable`** : Lombok est trop ancien pour le JDK utilisé
(typiquement JDK 24 ou 25). Le `pom.xml` fixe `<lombok.version>1.18.42</lombok.version>` ; si l'erreur persiste, recharger Maven puis
`Build > Rebuild Project`, vérifier `Settings > Build, Execution, Deployment > Compiler > Annotation Processors` (« Enable annotation processing »
coché), ou utiliser un JDK 21.

## Variables d'environnement (toutes facultatives en développement)

`DB_URL`, `DB_USER`, `DB_PASSWORD`, `JWT_SECRET`, `QR_SECRET`, `PUBLIC_BASE_URL`, `CORS_ALLOWED_ORIGINS`, `AI_SERVICE_URL`,
`STORAGE_DIR`, `BOOTSTRAP_ADMIN_EMAIL`, `BOOTSTRAP_ADMIN_PASSWORD`. Changer les deux secrets hors développement.

## Organisation du code (par couches)

```
src/main/java/smart/plate/smartplate/
├── SmartplateApplication.java
├── controller/   points d'entrée REST (espace public, propriétaire, administration, contrôle)
├── service/      logique métier : dossiers, documents, plaques, vérification, anomalies, statistiques, audit…
├── repository/   accès aux données (Spring Data JPA)
├── entity/       entités JPA (UserAccount, Owner, Vehicle, Registration, Document, Plate, AuditLog…)
├── dto/          objets échangés avec l'API (requêtes et réponses), un fichier par domaine
├── enums/        statuts, rôles, types (RegistrationStatus, PlateStatus, DocumentType…)
├── workflow/     RegistrationWorkflow : table des transitions du cycle de vie d'un dossier
├── security/     jetons JWT, filtre d'authentification, chargement des utilisateurs
├── config/       configuration : sécurité, OpenAPI, signature des QR, compte administrateur initial
├── client/       client HTTP du service IA (smartplate-ai)
├── exception/    exceptions métier et gestion globale des erreurs
└── util/         QrTokenCodec : signature et vérification des jetons de QR code
```

Sens des dépendances : `controller` -> `service` -> `repository` -> `entity`. Les `dto` servent d'interface avec l'extérieur,
les règles métier vivent dans `service` et `workflow`.

## Documents administratifs du véhicule (résumé)

Table `vehicle_certificates` (migration V6) : assurance, visite technique, vignette, carte grise, licence de transport, quitus douanier, avec historique
des renouvellements. Statuts et situation globale calculés à la lecture (`util/CertificateRules`, testé par `CertificateRulesTest`). La carte grise est créée à
l'émission de la première plaque. Endpoints : `GET /api/vehicles/{id}/certificates` (propriétaire), `GET|POST /api/admin/vehicles/{id}/certificates`,
`POST /api/admin/certificates/{id}/revoke`, `GET /api/admin/certificates/expiring?days=30` (agents et administrateurs). Le scan du QR
(`/api/public/verify/{token}` et `/api/control/verify`) renvoie la situation globale et les documents : version réduite pour le public, détaillée pour les agents.

## Pièces scannées des documents (résumé)

Migration V8 : colonnes `file_*` sur `vehicle_certificates`. `POST /api/admin/vehicles/{id}/certificates/scan` (multipart `file`) dépose la pièce « en attente » (PDF/PNG/JPEG,
contrôle du contenu réel, 10 Mo), la fait lire par le service IA (`/api/v1/read-certificate`) et renvoie les champs proposés + un `uploadId` ; l'enregistrement
(`POST .../certificates` avec `uploadId`) rattache la pièce. Les pièces jamais rattachées sont purgées après 24 h (`CertificateFileCleanup`). Téléchargement :
`GET /api/admin/certificates/{id}/file` (agents) et `GET /api/vehicles/{vehicleId}/certificates/{id}/file` (propriétaire). Sans réponse de l'IA, le dépôt reste valable.

## Notifications et e-mails (résumé)

Table `notifications` (migration V7), un rappel par document et par seuil (30, 15, 7, 1 jours, expiré) grâce à un index unique. `ReminderScheduler` lance
`NotificationService.runReminders()` (1 minute après le démarrage puis toutes les 6 h ; `smartplate.notifications.*`). L'envoi passe par `MailService`
(**vrai SMTP**, `spring.mail.*` ; statuts SENT / FAILED / NOT_CONFIGURED, reprise des e-mails non partis pendant 7 jours). Endpoints :
`GET /api/notifications`, `GET /api/notifications/unread-count`, `POST /api/notifications/{id}/read`, `POST /api/notifications/read-all` (utilisateur connecté) ;
`GET /api/admin/notifications/status`, `POST /api/admin/notifications/run`, `POST /api/admin/notifications/test-email` (ADMIN). Réglages SMTP : voir le README de `smartplate-stack`.
La dépendance `spring-boot-starter-mail` est nouvelle : « Maven > Reload » avant de relancer.

## Géolocalisation (résumé)

Positions GPS **simulées** stockées dans PostgreSQL/PostGIS (migration V5), demandes d'accès avec motif et durée, autorisations
limitées dans le temps et révocables, journal de chaque consultation. Réglages dans `application.properties` :
`smartplate.tracking.max-grant-hours`, `retention-days`, `simulator.interval-ms`, `simulator.autostart`.

Accès : le personnel administratif (ADMIN, ADMIN_AGENT) consulte **directement** (journalisé) ; l'agent de contrôle doit obtenir une autorisation d'un ADMIN.
Endpoints : `/api/tracking/**` (propriétaire), `/api/control/tracking/**` (demandes et trajets), `/api/admin/tracking/fleet` et `nearby`
(ADMIN et ADMIN_AGENT), le reste de `/api/admin/tracking/**` (demandes, autorisations, journal, simulateur) réservé à l'ADMIN. Le détail du fonctionnement est dans le README de `smartplate-stack`.

## Tests

```bash
./mvnw test
```

Tests purs, sans base de données : cycle de vie des dossiers (`workflow/RegistrationWorkflowTest`), signature des QR
(`util/QrTokenCodecTest`), règles des autorisations (`util/GrantRulesTest`) et déplacement simulé (`util/GpsMotionTest`).

## Rôles

`OWNER`, `ADMIN_AGENT`, `CONTROL_AGENT`, `ADMIN`. Voir `config/SecurityConfig.java` pour les règles d'accès par URL.
