# MO Trainer

App Android pour s'entraîner au test MO (maatschappelijke oriëntatie) du parcours d'inburgering en Flandre et à Bruxelles.

MO Trainer est une app indépendante. Elle n'a aucun lien avec le gouvernement flamand ni avec les agences d'intégration, et elle ne reprend aucune question du test officiel. Chaque question renvoie à une source officielle que le candidat peut ouvrir.

## Où en est le projet

| Étape | Période | Contenu | État |
| --- | --- | --- | --- |
| Cadrage | 28/12/2026 au 3/1/2027 | Dépôt, CI, format du contenu, les 11 thèmes en néerlandais et en français, maquettes du lot 1 | Livré le 24/12/2026. Reste : relecture de Mohamed |
| Lot 1 | 4/1 au 10/1/2027 | Quiz par thème | À faire |
| Lot 2 | 11/1 au 24/1/2027 | Simulation d'examen | À faire |
| Lot 3 | 25/1 au 7/2/2027 | Achat unique et arabe | À faire |
| Lot 4 | 8/2 au 14/2/2027 | Fiche Google Play | À faire |
| Sortie | 15/2/2027 | Mise en production | À faire |

Le détail de chaque lot est dans le plan (lien en bas de page).

Au 24/12/2026, lint, tests (112), validation et build passent en local et dans GitHub Actions : les workflows `contenu.yml` et `liens.yml` sont verts sur `main`.

## Ce que contient le dépôt

```
content/              Contenu de l'app, source de vérité
  catalog.json        Les 11 thèmes, les langues, la version du contenu
  themes/*.json       Un fichier par thème : fiches et questions, toutes langues côte à côte
  schema/             JSON Schema des sources, des packs et du manifeste
  sources-allowlist.json   Domaines officiels acceptés comme sources
tools/                Validateur et générateur de packs (Python)
design/icon/          Icône B7 et couches de l'icône adaptative
.github/workflows/    contenu.yml à chaque push, liens.yml chaque lundi et à chaque changement du contenu
```

Le code Android arrive au lot 1, à la racine du dépôt.

## Commandes

```bash
cd tools
python -m pip install -r requirements.txt

python -m mo_content validate          # contrôle le contenu
python -m mo_content stats             # compteurs par thème
python -m mo_content coverage --write  # notions officielles couvertes, met à jour content/COUVERTURE.md
python -m mo_content build             # écrit build/packs/<langue>.json et manifest.json
python -m mo_content links             # contrôle que les sources répondent encore (réseau requis)
python -m pytest                       # tests de l'outillage et du contenu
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
