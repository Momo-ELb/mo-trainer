# MO Trainer : consignes pour Claude Code

## Le projet

App Android indépendante pour s'entraîner au test MO (maatschappelijke oriëntatie) du parcours d'inburgering en Flandre et à Bruxelles. Sortie en production visée : 15 février 2027.

Le plan complet (périmètre, écrans, modèle économique, lots, règles Google Play) est ici : https://claude.ai/artifact/M4W6JCoW2sMwADr9NqCAEZ
Les maquettes du lot 1 et l'icône sont ici : https://claude.ai/artifact/3RS75MZBi9mgZfzU8kpTYs

Avant de coder un lot, relire la section du plan qui le décrit. Si une demande sort du plan, le dire et attendre la décision de Mohamed.

## Décisions validées le 24 décembre 2026

- Nom : MO Trainer, sous-titre « inburgering test oefenen ».
- Prix : 6,99 € en achat unique. Gratuit : un thème et une mini-simulation de 10 questions.
- Langues de la V1 : néerlandais, français, anglais, arabe. Le turc vient après.
- Relecture de l'arabe par un locuteur natif de confiance, à désigner avant le 25 janvier 2027.
- Questions rédigées par Claude avec une source officielle par question. Mohamed relit les 60 questions de valeurs et un quart des autres.
- Compte Google Play personnel existant, mise en production directe.
- Calendrier : début le 28 décembre 2026, sortie le 15 février 2027.
- Icône : variante B7 (monogramme MO menthe sur fond sombre, point ambre). Fichiers dans `design/icon/`.

## Règles qui ne se discutent pas

1. L'app est indépendante. Jamais de logo officiel, jamais le mot « officiel » pour parler de l'app. La mention de non-affiliation reste visible dès le premier écran et dans la fiche Google Play.
2. Aucune question du test officiel n'est reprise. Tout le contenu est écrit à partir des objectifs publics du cours et des pages des autorités.
3. Un fait, une source officielle, une date de vérification. On n'écrit rien de mémoire. Voir `content/README.md`.
4. Pas de compte utilisateur, pas de donnée personnelle envoyée à un serveur.
5. Un brouillon (`status: draft`) n'est jamais livré dans un pack.

## Organisation du dépôt

- `content/` : source de vérité du contenu. Un fichier par thème, toutes langues côte à côte. `COUVERTURE.md` est généré.
- `tools/mo_content/` : validateur (`validate`), générateur de packs (`build`), compteurs (`stats`), couverture des objectifs officiels (`coverage`).
- `tools/tests/` : tests de l'outillage et tests de spécification du contenu réel.
- `design/icon/` : icône B7 et couches de l'icône adaptative.
- `app/` : l'app Android, un seul module. Paquet `be.motrainer.app`, avec `content/` (lecture des packs), `progress/` (Room), `settings/` (DataStore), `quiz/` (moteur de quiz, sans Android), `study/` (avancement par thème), `ui/` (écrans, navigation, thème).
- `app/src/main/assets/content/` : les packs embarqués. Ils sont générés, jamais édités à la main.
- `gradle/libs.versions.toml` : toutes les versions des outils et des bibliothèques.

## Commandes

```bash
cd tools
python -m pip install -r requirements.txt
python -m mo_content validate
python -m mo_content build      # build/packs/<langue>.json + manifest.json
python -m mo_content coverage --write   # notions officielles couvertes, met à jour content/COUVERTURE.md
python -m mo_content links      # les sources répondent-elles encore ? (réseau requis)
python -m pytest
python -m ruff check . && python -m ruff format --check .
```

Après tout changement du contenu, régénérer aussi les packs embarqués dans l'app (un test Python échoue sinon) :

```bash
cd tools && python -m mo_content build --out ../app/src/main/assets/content
```

App Android, depuis la racine (JDK 17 ou plus, SDK Android 37.1) :

```bash
./gradlew testDebugUnitTest        # tous les tests de l'app, sur la JVM (Robolectric)
./gradlew lintDebug
./gradlew assembleDebug assembleRelease
./gradlew testDebugUnitTest --tests "*ScreenCapturesTest" -Pcaptures   # une image de chaque écran, à relire après un changement d'interface
```

Le CI (`.github/workflows/contenu.yml`) rejoue lint, tests, validation et build à chaque push et publie les packs en artefact. `liens.yml` contrôle les liens des sources chaque lundi et à chaque changement du contenu : une page disparue (404, 410) fait échouer le run, un refus ou un délai dépassé est seulement signalé.

`android.yml` tourne à chaque push qui touche l'app : tests, lint, APK de test, build release. Un build vert de `main` publie l'APK dans la pré-version GitHub `apk-test`. Lancé à la main, il peut aussi déposer dans la pré-version `outillage` les bibliothèques de compilation (entrée `classpath`) et les images des écrans (entrée `captures`). `versions.yml` liste les dernières versions stables des outils.

## Conventions Android (à partir du lot 1)

- Kotlin, Jetpack Compose en dernière version stable, Material 3, architecture MVVM, injection avec Hilt.
- Android Gradle Plugin 9.5.x, R8 activé en release.
- AGP 9 compile le Kotlin lui-même : ne pas ajouter le plugin `org.jetbrains.kotlin.android` au module. Les processeurs (Hilt, Room) passent par KSP.
- Versions au 25/12/2026 : Gradle 9.7.1, AGP 9.5.3, Kotlin 2.4.21, KSP 2.3.16, Hilt 2.61, Compose BOM 2026.12.00, Room 2.8.5. `compileSdk` 37.1 (exigé par Compose 1.13), `targetSdk` 36, `minSdk` 26.
- Identifiant de l'app : `be.motrainer.app`. Le build de test ajoute `.debug` et s'appelle « MO Trainer test ».
- Langue : l'app applique la langue choisie avec `ProvideAppLanguage` (`ui/AppLanguageProvider.kt`), sans dépendre de la langue du téléphone. Ajouter une langue : une entrée dans `AppLanguage`, un dossier `res/values-xx`, la langue dans `localeFilters` et son pack de contenu. Les tests échouent si l'un manque.
- Textes de l'interface : néerlandais dans `res/values`, les autres langues dans `res/values-xx`. Aucun texte visible écrit dans le code Kotlin, sauf le nom des langues dans leur propre langue (`AppLanguage`).
- Chaque élément que les tests touchent porte un `testTag`. Le garder quand on retouche un écran.
- Icônes : dessins vectoriels repris des maquettes dans `res/drawable`, pas de bibliothèque d'icônes.
- `app/debug.keystore` est une clé de test versionnée exprès. Ne jamais y mettre une clé de publication.
- Données locales : Room pour la progression, DataStore pour les réglages.
- Contenu : packs JSON par langue embarqués dans l'APK (`assets/content/`), lus selon `content/schema/pack.schema.json`. Mise à jour à distance par `manifest.json` (comparer `contentVersion`, vérifier `sha256`) depuis un hébergement statique.
- L'app mélange l'ordre des options à l'affichage et attribue les lettres A, B, C après le mélange.
- Achat : Google Play Billing, un produit à achat unique.
- Qualité : Firebase Crashlytics, SonarQube, GitHub Actions à chaque push.
- Accessibilité : TalkBack, tailles de police jusqu'à 200 %, sens de lecture gauche à droite et droite à gauche (arabe).
- Thème clair et thème sombre. Palette et typographie : voir les maquettes (IBM Plex Sans, IBM Plex Sans Arabic).

## Tests

Chaque lot se termine avec des tests unitaires, d'intégration, de spécification et de bout en bout, tous verts dans le CI. Un lot n'est pas fini tant que le CI n'est pas vert.

Dans l'app (`app/src/test`), tout tourne sur la JVM :

- Unitaires : `QuizEngineTest`, `StudyOverviewTest`, `FormattingTest`, `ContentRepositoryTest`.
- Intégration : `ShippedContentTest` (les vrais packs), `ProgressRepositoryTest` (vraie base Room), `SettingsRepositoryTest` (vrai fichier DataStore), `QuizViewModelTest`.
- Spécification : `ProjectRulesTest` reprend les règles qui ne se discutent pas.
- Bout en bout : `JourneyTest` lance la vraie activité avec Robolectric et parcourt un thème entier.
- `ScreenCapturesTest` ne vérifie rien : il enregistre une image de chaque écran, seulement avec `-Pcaptures`.

Ce que ces tests ne couvrent pas : un vrai téléphone, TalkBack, le comportement de la version release minifiée.

## Contenu : où on en est

- Prêts : les 11 thèmes, en néerlandais et en français, 334 questions et 49 fiches, vérifiés le 24/12/2026. 20 questions par thème est un minimum.
- Lot de valeurs : 60 questions `values`, réparties dans les thèmes. Les droits fondamentaux viennent du texte de la Constitution (brochure de la Chambre, édition juillet 2026), le reste du SPF Santé publique, de l'Institut pour l'égalité des femmes et des hommes et d'Unia. Un test échoue s'il y en a moins de 60 ou si une question non relue n'a pas la note pour Mohamed.
- Couverture : chaque objectif liste ses notions officielles (`topics`), chaque question et chaque fiche dit lesquelles elle couvre. 251 notions sur 286 ont une question. Les notions sans question sont dans `content/COUVERTURE.md`, les raisons dans `content/README.md`. Après tout changement du contenu : `python -m mo_content coverage --write` (un test échoue si le fichier n'est pas à jour).
- Une notion dont le libellé commence par « + » est un point pratique ajouté par nous. Elle peut porter des questions, elle ne compte jamais dans le taux.
- À écrire : l'anglais et l'arabe.
- Sujets les plus sensibles, à relire en premier par Mohamed : euthanasie et avortement (GH-029 à GH-032), violences dans le couple (GE-031, GE-034).
- Les règles propres à Bruxelles (`scope: BRU`) ne sont pas encore écrites : les thèmes donnent les règles flamandes et fédérales.
- Aucune question n'a encore le statut `reviewed`. Mohamed relit les questions de valeurs et un quart des autres.
- À revérifier à chaque livraison : les questions qui portent une `note`.
- Liens : le 24/12/2026, `liens.yml` a contrôlé 211 adresses. 205 répondent, aucune n'a disparu, 6 sont à ouvrir à la main : health.belgium.be coupe la connexion du robot (GH-029 à GH-035), senate.be le refuse (SL-004, SL-005), un PDF d'opgroeien.be ne répond pas (GH-018).
- CI : GitHub Actions tourne depuis le 24/12/2026 au soir. `contenu.yml`, `liens.yml` et `android.yml` sont verts sur `main` au 25/12/2026.

## App : où on en est

- Lot 1 codé le 25/12/2026, en avance sur le calendrier : choix de la langue, accueil, thèmes, fiches, quiz avec bascule vers le néerlandais, correction, résultat. Thème clair et thème sombre. 74 tests verts dans le CI.
- Pas encore essayé sur un vrai téléphone. C'est la première chose à faire avec l'APK de test.
- Écarts assumés avec les maquettes : l'accueil affiche l'avancement sans le verdict « prêt / pas encore prêt » (lot 2) ; la carte Simulation est annoncée « Bientôt » ; la barre du bas n'a pas l'onglet Progression (lot 2) ; un thème a plusieurs fiches, que l'on parcourt avec « Fiche suivante ».
- L'écran de langue ne propose que les langues qui ont un contenu : néerlandais et français.
- « Signaler une erreur » reste masqué tant que `AppConfig.SUPPORT_EMAIL` est vide.
- Tous les thèmes sont ouverts : le paywall arrive au lot 3.
- À faire avant la première publication : `exportSchema = true` pour Room avec un test de migration, écran des licences (IBM Plex Sans, licence OFL, déjà dans `assets/licenses`), essai de la version release.
- Choix techniques pris pendant le lot 1, à confirmer par Mohamed : l'identifiant `be.motrainer.app` (définitif une fois publié) et `minSdk` 26 (Android 8.0).

## Échéances hors code

- Avant le 25 janvier 2027 : désigner le relecteur arabe.
- Avant le 1er février 2027 : déclarer le statut de commerçant dans Google Play Console. À partir du 1er mars 2027, l'adresse et le téléphone du compte commerçant personnel sont publics sur la fiche.
