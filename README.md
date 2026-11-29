# Vertex Bank – Android

Kotlin / Android version of the **Vertex Bank** e-banking web app
([Cyber1-ops/vertex-bank](https://github.com/Cyber1-ops/vertex-bank)).
INT429 Mobile Applications term project, Fall 2026/2027.

It uses the same logo, colour palette (navy `#0B1220`, blue `#2563EB` / `#60A5FA`) and data model as the
web app. It can run **fully offline** with demo data, or **connect to the web backend** through JSON
versions of the web routes.

## Run it

1. Open the folder in Android Studio and let Gradle sync (AGP 9.4, compile/target SDK 37, min SDK 26).
2. Run the `app` configuration on an emulator.
3. On the login screen tap **Use demo** → **Log in**.

| Demo user | Password | Notes |
|---|---|---|
| `demo@vertexbank.com` | `Demo1234` | 3 accounts, cards, beneficiaries, history |
| `sara@vertexbank.com` | `Sara1234` | receives transfers (log in to see them) |

> **Emulator tip:** if dropdown menus or dialogs don't appear on the emulator, open
> *Device Manager → Edit AVD → Graphics* and choose **Software**. Some host GPU drivers don't
> draw popup windows (this is an emulator problem, not an app problem).

## Requirement checklist (project description §2 and §9)

| Requirement | Where |
|---|---|
| Problem–Solution summary in the app | `ui/about/AboutActivity` (login screen → *About*, or Profile → *About*) |
| ≥ 3 Activities | `SplashActivity`, `AuthActivity`, `MainActivity`, `AboutActivity` (4) |
| ≥ 2 Fragments + Navigation Component | 13 fragments in `res/navigation/main_nav_graph.xml` and `auth_nav_graph.xml` (actions, typed arguments, an activity destination), plus a bottom nav synced with `NavigationUI` |
| MVVM + ViewModel + LiveData | one ViewModel per screen (`ui/**/*ViewModel*.kt`), created by `AppViewModelFactory` |
| Survives rotation | ViewModels hold the state; form errors and selections are kept in the ViewModel or `SavedStateHandle`; dialogs are `DialogFragment`s |
| Room: entities, DAOs, repository | `data/local/entity/Entities.kt` (6 related entities with foreign keys and `@Relation`), `data/local/dao/Daos.kt`, `data/repository/*` |
| Full CRUD on ≥ 2 related entities | **Account** (open / view / edit type & currency / close), **Beneficiary** (add / list / edit / delete with undo), **User** (sign-up / profile edit / password), **CardApplication** (apply / list / cancel) |
| Coroutines for all I/O | `viewModelScope` in ViewModels; `suspend` DAOs, `withContext(Dispatchers.IO)`, `withTransaction`; PBKDF2 hashing runs on `Dispatchers.Default` |
| Material 3, theming, dark mode | `Theme.Material3.DayNight`, `values/` and `values-night/` colours, theme picker in Settings |
| Validation and error states | `util/Validators.kt` (same regexes as the web `Signup`), per-field `TextInputLayout` errors cleared as you type |
| No crashes | every network failure becomes a readable message (`safeApiCall`); transfers are atomic Room transactions |

## Architecture

```
UI (Activities / Fragments, ViewBinding)
   │ observes LiveData
   ▼
ViewModels (BaseViewModel: loading, messages, field errors)
   │ calls suspend functions
   ▼
Repositories ──► Room (single source of truth, LiveData queries)
   │
   └─ server mode only ─► Retrofit + Moshi ─► Vertex Bank web backend /api/*
                          then /api/sync refreshes Room
```

* **Offline mode** (default): all business rules (transfer, deposit, account opening…) run on Room,
  in database transactions, using the same rules as the web servlets.
* **Server mode**: tap the data-source button on the login screen and enter the backend URL
  (`http://10.0.2.2:8080/bank/` reaches Tomcat on your PC from the emulator). Each action calls the API,
  then `/api/sync` downloads a fresh snapshot into Room. The screens always read from Room. Each mode
  has its own database file.

## Live updates and "money received" notifications (server mode)

* After login, `TransferWatchService` (a foreground service with a quiet "Vertex Bank is connected"
  notification) calls `/api/sync` every 5 seconds, even when the app is in the background.
* `RemoteSync` compares the snapshot with Room. Each transfer received from another customer raises a
  notification such as "You received AED 75.25 · From Sara Ali" (`TransferNotifier`), plus an in-app snackbar.
  Balances and history on every screen update by themselves, because the screens observe Room.
* Every sync makes Room match the server exactly, so items deleted on the server disappear from the phone.
* If the server restarts (session lost), the app shows "Your server session has ended" and returns to login.
* Two-phone demo: run the Docker backend, set both phones to `http://<PC-IP>:8080/bank/`, log in as
  `demo@…` on one and `sara@…` on the other, then transfer to the saved beneficiary.

## Backend JSON API (`backend-api/`)

The web app's servlets return HTML pages, so the phone can't use them directly.
`backend-api/src/main/java/com/bank/api` adds JSON twins of the same routes. They take the **same form
parameter names**, reuse `DatabaseUtil` / `TransferDBUtil` / `CardDBUtil`, and keep the logged-in user in
the HttpSession like `Login.java` does:

| Web route | API route |
|---|---|
| `/login`, `/signup`, `/logout` | `/api/login`, `/api/signup`, `/api/logout` |
| `/Dashboard`, `/statement` | `/api/sync` (user, accounts, transactions, beneficiaries, cards, applications) |
| `/open-account`, `/accounts` | `/api/open-account`, `/api/accounts` (`update`, `close`) |
| `/deposit`, `/TransferServlet` | `/api/deposit`, `/api/transfer` |
| `/beneficiaryServlet`, `/Deletebeneficiary` | `/api/beneficiaries` (`add`, `update`, `delete`) |
| `/CardServlet` | `/api/cards` (`apply`, `block`, `activate`, `cancel`) |
| `/profile` | `/api/profile` (`contact`, `password`) |

**Install:** copy the `com/bank/api` folder into `vertex-bank/src/main/java/com/bank/`, rebuild the
WAR, deploy to Tomcat. No new dependencies are needed (it includes a tiny JSON writer).
The API also checks that accounts and cards belong to the logged-in user, and it never sends the CVV.

## Project structure

```
app/src/main/java/com/vertexbank/app/
├── VertexBankApp.kt            Application: ServiceLocator + saved theme
├── di/ServiceLocator.kt        manual dependency injection
├── data/
│   ├── SessionManager.kt       logged-in user, mode, server URL, cookie, theme
│   ├── local/                  Room: entities, DAOs, database, demo seeder
│   ├── remote/                 Retrofit API, DTOs, cookie jar, safeApiCall
│   └── repository/             Auth, User, Account, Transaction, Beneficiary, Card, RemoteSync
├── ui/
│   ├── splash/ auth/ main/ about/       Activities
│   ├── dashboard/ accounts/ transfer/ deposit/ beneficiaries/ cards/ profile/   Fragments + ViewModels
│   ├── transactions/           shared transaction list adapter
│   └── common/                 BaseViewModel, factory, UI helpers
└── util/                       validators, formatters, PBKDF2 hasher, options
```
