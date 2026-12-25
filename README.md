# MO Trainer

App Android pour s'entraîner au test MO (maatschappelijke oriëntatie) du parcours d'inburgering en Flandre et à Bruxelles.

MO Trainer est une app indépendante. Elle n'a aucun lien avec le gouvernement flamand ni avec les agences d'intégration, et elle ne reprend aucune question du test officiel. Chaque question renvoie à une source officielle que le candidat peut ouvrir.

## Où en est le projet

| Étape | Période | Contenu | État |
| --- | --- | --- | --- |
| Cadrage | 28/12/2026 au 3/1/2027 | Dépôt, CI, format du contenu, les 11 thèmes en néerlandais et en français, maquettes du lot 1 | Livré le 24/12/2026. Reste : relecture de Mohamed |
| Lot 1 | 4/1 au 10/1/2027 | Quiz par thème | Code et tests livrés en avance, le 25/12/2026. Reste : essai sur un vrai téléphone |
| Lot 2 | 11/1 au 24/1/2027 | Simulation d'examen | À faire |
| Lot 3 | 25/1 au 7/2/2027 | Achat unique et arabe | À faire |
| Lot 4 | 8/2 au 14/2/2027 | Fiche Google Play | À faire |
| Sortie | 15/2/2027 | Mise en production | À faire |

Le détail de chaque lot est dans le plan (lien en bas de page).

Au 25/12/2026, les trois workflows sont verts sur `main` : `contenu.yml` (lint, 113 tests, validation, build des packs), `liens.yml` (sources) et `android.yml` (74 tests de l'app, lint Android, APK de test et build release).

## Ce que contient le dépôt

```
content/              Contenu de l'app, source de vérité
  catalog.json        Les 11 thèmes, les langues, la version du contenu
  themes/*.json       Un fichier par thème : fiches et questions, toutes langues côte à côte
  schema/             JSON Schema des sources, des packs et du manifeste
  sources-allowlist.json   Domaines officiels acceptés comme sources
tools/                Validateur et générateur de packs (Python)
app/                  L'app Android (Kotlin, Jetpack Compose)
  src/main/assets/content/   Les packs embarqués dans l'APK, générés depuis content/
  src/main/java/be/motrainer/app/
    content/          Lecture des packs
    progress/         Progression (Room)
    settings/         Langue choisie (DataStore)
    quiz/             Moteur de quiz : tirage, mélange, lettres, score
    study/            Avancement par thème
    ui/               Écrans, navigation, thème clair et sombre
  src/test/           Tests unitaires, d'intégration, de spécification et de bout en bout
gradle/               Wrapper Gradle et catalogue des versions (libs.versions.toml)
design/icon/          Icône B7 et couches de l'icône adaptative
.github/workflows/    contenu.yml et android.yml à chaque push, liens.yml chaque lundi, versions.yml à la demande
```

## L'app Android

Le lot 1 couvre le parcours d'un thème : choix de la langue, accueil, liste des 11 thèmes, fiches, quiz, correction avec explication et source, résultat. L'interface et le contenu existent en néerlandais et en français. Pendant le quiz, un geste affiche la question en néerlandais.

Ce que le lot 1 ne contient pas encore, et le lot qui l'apporte :

| Manque | Lot |
| --- | --- |
| Simulation d'examen, mode dispense, révision des erreurs, onglet Progression, verdict « prêt » | 2 |
| Anglais | 2 |
| Paywall et achat, arabe et sens droite à gauche, mise à jour du contenu à distance, Crashlytics | 3 |
| Fiche Google Play, SonarQube, écran Réglages complet | 4 |

Dans l'APK de test, tous les thèmes sont ouverts.

### Installer l'APK de test

Chaque build vert de `main` publie l'APK dans la pré-version GitHub « APK de test » du dépôt (onglet Releases). Il s'installe sous l'identifiant `be.motrainer.app.debug` et le nom « MO Trainer test », à côté de la future version publiée. Il est signé avec `app/debug.keystore`, une clé de test versionnée exprès : un nouvel APK de test remplace le précédent sans désinstaller. Cette clé ne servira jamais à la version publiée.

### Construire et tester

Il faut un JDK 17 ou plus récent et le SDK Android (API 37.1). Android Studio installe les deux.

```bash
./gradlew testDebugUnitTest        # tous les tests de l'app, sur la JVM (Robolectric)
./gradlew lintDebug                # lint Android
./gradlew assembleDebug            # app/build/outputs/apk/debug/app-debug.apk
./gradlew assembleRelease          # version minifiée par R8, non signée
./gradlew testDebugUnitTest --tests "*ScreenCapturesTest" -Pcaptures   # une image de chaque écran dans app/build/outputs/captures
```

Après un changement du contenu, régénérer les packs embarqués (un test échoue s'ils ne sont pas à jour) :

```bash
cd tools && python -m mo_content build --out ../app/src/main/assets/content
```

### Ce que vérifient les tests de l'app

| Niveau | Tests | Ce qui est vérifié |
| --- | ---: | --- |
| Unitaire | 32 | Moteur de quiz (reprise, mélange des questions et des réponses, lettres A, B, C attribuées après le mélange, score), avancement par thème, formats, lecture des packs |
| Intégration | 32 | Les vrais packs lus par l'app (11 thèmes, mêmes questions et mêmes bonnes réponses dans toutes les langues, empreintes du manifeste), progression dans une vraie base Room, langue dans un vrai fichier DataStore, déroulé complet d'un quiz |
| Spécification | 5 | Règles du projet : l'app ne se dit jamais officielle, la mention de non-affiliation existe dans chaque langue, aucune permission d'accès au réseau |
| Bout en bout | 5 | La vraie activité avec le vrai contenu : premier écran, changement de langue, et un thème entier (fiches, 21 questions, une erreur, sortie puis reprise, résultat, nouveau départ) |

Les tests de bout en bout tournent dans un Android simulé sur la JVM (Robolectric), pas sur un téléphone ni un émulateur. L'APK n'a pas encore été essayé sur un appareil réel.

## Commandes du contenu

```bash
cd tools
python -m pip install -r requirements.txt

python -m mo_content validate          # contrôle le contenu
python -m mo_content stats             # compteurs par thème
python -m mo_content coverage --write  # notions officielles couvertes, met à jour content/COUVERTURE.md
python -m mo_content build             # écrit build/packs/<langue>.json et manifest.json
python -m mo_content links             # contrôle que les sources répondent encore (réseau requis)
python -m pytest                       # tests de l'outillage, du contenu et des packs embarqués
python -m ruff check . && python -m ruff format --check .
```

## Contenu livré au 24/12/2026

Les 11 thèmes du cours, en néerlandais et en français : 334 questions et 49 fiches, dont 60 questions de valeurs. Chaque question cite la page officielle où le fait a été lu le 24/12/2026.

| Thème | Fiches | Questions |
| --- | ---: | ---: |
| Stad en land | 5 | 44 |
| Verblijfssituatie | 4 | 24 |
| Gezin | 4 | 34 |
| Werk | 4 | 30 |
| Wonen | 6 | 35 |
| Gezondheid | 6 | 35 |
| Onderwijs | 5 | 33 |
| Publieke diensten | 4 | 26 |
| Mobiliteit | 5 | 27 |
| Consumptie | 3 | 25 |
| Vrije tijd | 3 | 21 |

Chaque question dit quelles notions des objectifs officiels elle couvre. 251 notions sur 286 ont au moins une question (88 %). Les 35 notions sans question sont listées dans [content/COUVERTURE.md](content/COUVERTURE.md), et [content/README.md](content/README.md) dit pourquoi elles manquent.

Ce qui n'est pas encore fait :

- Les règles propres à Bruxelles (`scope: BRU`).
- L'anglais et l'arabe.
- La relecture de Mohamed : aucune question n'a encore le statut `reviewed`. Les 60 questions de valeurs portent toutes la note « à relire par Mohamed » ; l'euthanasie et l'avortement en font partie (GH-029 à GH-032).

Contrôle des liens du 24/12/2026 par `liens.yml` : 211 adresses, 205 répondent, aucune n'a disparu. Six sont à ouvrir à la main, parce que le site refuse le robot ou ne répond pas : trois pages du SPF Santé publique (GH-029 à GH-035, lues le 24/12/2026), deux pages de senate.be (SL-004, SL-005) et un PDF d'opgroeien.be (GH-018). Le premier run avait trouvé trois pages disparues ; leurs faits ont été relus sur les pages actuelles et les sources remplacées.

Les règles de rédaction sont dans [content/README.md](content/README.md).

## Liens

- Plan de l'app : https://claude.ai/artifact/M4W6JCoW2sMwADr9NqCAEZ
- Maquettes du lot 1 et icône : https://claude.ai/artifact/3RS75MZBi9mgZfzU8kpTYs
- Objectifs officiels du cours MO (Agentschap Integratie en Inburgering) : https://www.integratie-inburgering.be/sites/default/files/2024-06/20240617_Onderwijsdoelen%20MO.pdf
