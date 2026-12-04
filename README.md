# ⚽ ScoutLab

Plateforme d'analyse de joueurs de football : **comparaison** de deux joueurs centrée sur les **grands matchs**, et bientôt un espace **scouting + ERP de recrutement** avec IA.

> Projet personnel d'informatique de gestion : modélisation de données, ETL depuis une API externe, règles métier, API REST et application web installable (PWA).

## Fonctionnalités (v0.1 – Comparateur)

- **Comparateur** de deux joueurs, stats ramenées **par 90 minutes** (équitable entre un titulaire et un remplaçant)
- Écart (▲▼) de chaque stat par rapport à la moyenne du joueur sur tous ses matchs
- Règle « grand match » (au moins une raison, affichée sur chaque match) :
  - adversaire dans le **top 5** de l'un des **5 grands championnats**, en championnat, coupe ou **Ligue des champions** ;
  - **grosse sélection** nationale (liste configurable) ;
  - **grand moment** : quart de finale, demi-finale ou finale, **quel que soit l'adversaire**
- Matchs **en club et en sélection**
- **Postes** joués match par match, alerte si les deux joueurs n'ont pas le même rôle, filtre « comparer au même poste »
- **Impact** : implication décisive (buts + passes décisives + **penaltys obtenus**), fautes provoquées, « décisif dans X matchs sur Y »
- **Alerte petit échantillon** quand un joueur a trop peu de minutes dans les grands matchs
- **Radar** de profil et **percentiles** face aux joueurs du même poste du championnat
- Liste des matchs avec date, score, résultat, poste, stats et note
- **5 saisons gratuites, jusqu'à la saison en cours**, en combinant deux API :
  - **API-Football** (gratuit, 100 requêtes/jour) : 2022/23 → 2024/25, trophées, Coupe du Roi, Supercoupe ;
  - **PitchAPI** (gratuit, 15 000 requêtes/jour) : 2025/26 et 2026/27 (saison en cours), Liga, Ligue des champions, Ligue Europa, Coupe du monde ;
  - le **même joueur** est reconnu dans les deux sources (nom + équipe, table `external_ref`), ses saisons sont fusionnées
- Le club du joueur est retrouvé **saison par saison** (ex. Güler à Fenerbahçe en 2022/23) ; les matchs amicaux sont exclus
- **Tour de chaque match** (finale, demi-finale, quart, huitième, phase de groupes, championnat) et détail des grands matchs **par tour, compétition, adversaire, saison**
- **Mise à jour chaque nuit** des joueurs suivis (reprend où l'import s'est arrêté, quota gratuit respecté)
- **Grands matchs en détail** : par compétition, par raison, par adversaire, et **face aux mêmes adversaires**
- **🤝 Confrontations directes** : les matchs où les deux joueurs se sont affrontés (bilan, buts, passes D, meilleure note)
- **🧠 Influence sur le jeu** : part des buts (buts + passes D) et des passes clés de l'équipe qui passent par le joueur quand il est sur le terrain
- **✅ Avec lui / sans lui** : victoires, points par match, buts marqués et encaissés de son club quand il joue et quand il ne joue pas
- **🏆 Trophées** (gratuit) : palmarès lu dans l'article **Wikipedia** du joueur (club, sélection, individuels, avec finales perdues et saisons) ; à défaut API-Football + Wikidata
- Vue par défaut **🎯 Les matchs qui comptent** : deux cases cochées, **🔥 Grands matchs** et **⭐ Grosses perfs** (note ≥ 8, au moins 2 buts/passes D ou but décisif, même contre un petit adversaire) ; on peut décocher l'une des deux, ou passer à **Tous les matchs**
- **Ce qui compte comme grand match est au choix** : adversaire du top 5, grand moment (quart, demi, finale), grosse sélection
- **🎯 Affiner** : une ou plusieurs compétitions (ex. Liga + Ligue des champions), un tour et/ou un adversaire ; toute la comparaison se recalcule
- **▶ Vidéo** sur chaque match : ouvre sur YouTube les résumés du joueur pour ce match (recherche, gratuit, sans clé)
- Page **simple et épurée** : (1) **le duel** en 5 chiffres (note, buts et passes D par match, % de matchs décisifs, % de victoires, le meilleur en couleur), (2) **Contre qui ?** une ligne par adversaire avec les deux joueurs côte à côte, à déplier pour voir chaque match et sa vidéo, (3) confrontations directes ; le reste (par compétition, liste complète, influence, trophées, statistiques) est replié dans « Plus de détails »
- Page **⚙️ Données** : test du plan API-Football, import sans ligne de commande, et **« Importer une équipe »** : tous les matchs récents d'une équipe (championnat + Coupes d'Europe) via PitchAPI, donc **tous ses joueurs** deviennent comparables en quelques minutes ; l'équipe est ensuite mise à jour chaque nuit
- **PWA** : installable sur téléphone, navigation basse façon app mobile, mode sombre

## Prochaines étapes

- [ ] 🔍 Espace scouting : joueurs similaires (similarité cosinus, clustering K-means), rapports de scouting générés par IA
- [ ] 📋 ERP de recrutement : pipeline Repéré → Observé → Shortlist → Validé → Offre → Signé, rôles (scout, directeur sportif, président), budget et contrats
- [ ] 💬 Assistant IA en langage naturel (appels d'outils sur la base de données)
- [ ] 📊 Tableaux de bord Power BI sur PostgreSQL
- [ ] 🐳 Docker + déploiement en ligne

## Architecture

```
API-Football ──► ETL Java (ImportService) ──► Base de données (H2 en local / PostgreSQL)
                                                     │
                                Spring Boot (API REST /api/...)
                                                     │
                                  React + Vite (PWA installable)
```

| Couche | Technologie |
|---|---|
| Backend | Java 21+, Spring Boot 4, Spring Data JPA, Bean Validation |
| Base de données | H2 (fichier, dev) · PostgreSQL (profil `postgres`) |
| Frontend | React 19, Vite, Chart.js |
| Données | [API-Football](https://www.api-football.com) v3 |
| Tests | JUnit 5, AssertJ, test d'intégration Spring Boot |

### Modèle de données

- `league`, `team`, `standing` : référentiels et classements (qui est une « grosse équipe »)
- `player`, `fixture` : joueurs et matchs
- `player_match_stat` : **table de faits**, une ligne par joueur et par match
- `player_season_stat` : totaux de saison, population de référence pour les percentiles

## Lancer le projet

Prérequis : Java 21+ et Node.js 20+.

```powershell
# 1. Backend (http://localhost:8080)
cd backend
.\run-backend.ps1

# 2. Frontend (http://localhost:5173), dans un autre terminal
cd frontend
npm install
npm run dev
```

`run-backend.ps1` lance Maven **directement avec Java** (pas de script `.cmd`, que certains antivirus bloquent). Il utilise Maven s'il est déjà téléchargé dans `~/.m2`, sinon la variable `MAVEN_HOME` (zip officiel de [maven.apache.org](https://maven.apache.org/download.cgi)). Autres usages : `.\run-backend.ps1 test`, `.\run-backend.ps1 clean package`. On peut aussi ouvrir le dossier `backend` dans IntelliJ IDEA et lancer `ScoutlabApplication`.

Au premier lancement, la base est remplie avec des **données de démonstration fictives** (noms réels, statistiques inventées) pour pouvoir tester sans clé API. Un bandeau l'indique dans l'app.

## Importer les vraies données (API-Football)

1. Créez un compte gratuit sur [api-football.com](https://www.api-football.com) et récupérez votre clé. C'est la seule clé nécessaire : Wikipedia et Wikidata sont gratuits et sans clé.
2. Copiez `backend/secrets.properties.example` en `backend/secrets.properties` (ignoré par Git) et collez-y votre clé, puis redémarrez le backend.
3. Dans l'app, ouvrez **⚙️ Données** : « Tester ma clé » indique votre plan et si la **saison en cours** est accessible (le plan gratuit est limité à certaines saisons). Puis importez classements, joueurs et matchs avec les boutons.

Les mêmes imports existent en ligne de commande (le premier import vide les données de démo) :
   ```powershell
   # Classements des 5 grands championnats (5 requêtes) -> définit les grosses équipes
   Invoke-RestMethod -Method Post "http://localhost:8080/api/admin/import/standings?season=2024"
   # Chercher et importer un joueur (1 requête) -> renvoie son id
   Invoke-RestMethod -Method Post "http://localhost:8080/api/admin/import/player-search?name=pedri&league=140&season=2024"
   # Importer tous ses matchs (1 requête + 1 par match, reprend où il s'était arrêté)
   Invoke-RestMethod -Method Post "http://localhost:8080/api/admin/import/players/<ID>/matches?season=2024"
   # Joueurs de la Liga pour les percentiles (1 requête par page de ~20 joueurs)
   Invoke-RestMethod -Method Post "http://localhost:8080/api/admin/import/leagues/140/players?season=2024"
   ```

Le plan gratuit est limité (≈ 100 requêtes/jour, 10/minute) : le client espace les appels et **s'arrête avant d'épuiser le quota**. Chaque match est enregistré dans sa propre transaction, donc on relance simplement le lendemain. Les saisons accessibles dépendent de votre plan.

Autres endpoints : `POST /api/admin/demo` (recharger la démo), `POST /api/admin/reset` (vider la base).

## Mise en ligne (gratuite)

Une seule image Docker contient l'API **et** le site (le build React est servi par Spring Boot) :

```
Téléphone / navigateur ──► Render (Docker, offre gratuite) ──► Neon (PostgreSQL gratuit)
                                     ▲
              GitHub Actions (chaque nuit) : réveille l'app et lance l'import des nouveaux matchs
```

1. **Neon** ([neon.com](https://neon.com)) : créer un projet (région Europe). Noter l'hôte, la base, l'utilisateur et le mot de passe.
2. **Render** ([render.com](https://render.com)) : *New → Web Service*, choisir ce dépôt GitHub, *Language : Docker*, *Instance : Free*. Variables d'environnement :

   | Variable | Valeur |
   |---|---|
   | `DB_URL` | `jdbc:postgresql://<hôte Neon>/<base>?sslmode=require` |
   | `DB_USER` / `DB_PASSWORD` | identifiants Neon |
   | `ADMIN_TOKEN` | mot de passe de la page ⚙️ Données (à choisir, long) |
   | `APIFOOTBALL_KEY` / `PITCHAPI_KEY` | clés API |

3. **Données déjà importées** : copie unique de la base locale H2 vers Neon (mettre `DB_URL`, `DB_USER`, `DB_PASSWORD` dans `backend/secrets.properties`) :
   ```powershell
   java -jar target\backend-0.0.1-SNAPSHOT.jar --spring.profiles.active=postgres,prod,copy --scoutlab.admin-token=local
   ```
4. **Mise à jour nocturne** : dans GitHub, *Settings → Secrets and variables → Actions*, créer `SCOUTLAB_URL` (adresse Render) et `ADMIN_TOKEN`. Le workflow `.github/workflows/nightly-update.yml` s'en charge.

Sécurité : en ligne, toute l'administration (`/api/admin/**`) exige le mot de passe `ADMIN_TOKEN` (en-tête `X-Admin-Token`) ; l'app refuse de démarrer sans lui. Les clés restent dans les variables d'environnement, jamais dans Git. Limites de l'offre gratuite : l'app s'endort après 15 min sans visite (premier chargement ~1 min).

## API REST

| Méthode | URL | Description |
|---|---|---|
| GET | `/api/meta` | Saison, origine des données, règle « grosse équipe » |
| GET | `/api/players/search?q=pedri` | Recherche de joueurs comparables |
| GET | `/api/compare?players=1,2` | Comparaison complète (global, face aux gros, autres, percentiles, matchs) |

## Tests

```powershell
cd backend
.\run-backend.ps1 test
```

Les règles métier sont couvertes par des tests unitaires : règle « grosse équipe », calculs par 90 minutes, précision des passes pondérée, détection des petits échantillons, percentiles.
