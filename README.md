# MO Trainer

App Android pour s'entraîner au test MO (maatschappelijke oriëntatie) du parcours d'inburgering en Flandre et à Bruxelles.

MO Trainer est une app indépendante. Elle n'a aucun lien avec le gouvernement flamand ni avec les agences d'intégration, et elle ne reprend aucune question du test officiel. Chaque question renvoie à une source officielle que le candidat peut ouvrir.

## Où en est le projet

| Étape | Période | Contenu | État |
| --- | --- | --- | --- |
| Cadrage | 28/12/2026 au 3/1/2027 | Dépôt, CI, format du contenu, deux thèmes pilotes, maquettes du lot 1 | Livré le 24/12/2026. Reste : relecture de Mohamed, premier run du CI |
| Lot 1 | 4/1 au 10/1/2027 | Quiz par thème | À faire |
| Lot 2 | 11/1 au 24/1/2027 | Simulation d'examen | À faire |
| Lot 3 | 25/1 au 7/2/2027 | Achat unique et arabe | À faire |
| Lot 4 | 8/2 au 14/2/2027 | Fiche Google Play | À faire |
| Sortie | 15/2/2027 | Mise en production | À faire |

Le détail de chaque lot est dans le plan (lien en bas de page).

Au 24/12/2026, lint, tests, validation et build passent en local. Sur GitHub, les jobs Actions ne démarrent pas : le compte signale un paiement échoué ou un plafond de dépenses atteint. Tant que ce n'est pas réglé, le CI et le contrôle des liens ne tournent pas.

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
python -m mo_content build             # écrit build/packs/<langue>.json et manifest.json
python -m mo_content links             # contrôle que les sources répondent encore (réseau requis)
python -m pytest                       # tests de l'outillage et du contenu
python -m ruff check . && python -m ruff format --check .
```

## Contenu livré aujourd'hui

Deux thèmes pilotes, en néerlandais et en français : Wonen (4 fiches, 20 questions) et Gezondheid (5 fiches, 20 questions). Chaque fait a été contrôlé le 24/12/2026 sur la source citée. Les règles de rédaction sont dans [content/README.md](content/README.md).

## Liens

- Plan de l'app : https://claude.ai/artifact/M4W6JCoW2sMwADr9NqCAEZ
- Maquettes du lot 1 et icône : https://claude.ai/artifact/3RS75MZBi9mgZfzU8kpTYs
- Objectifs officiels du cours MO (Agentschap Integratie en Inburgering) : https://www.integratie-inburgering.be/sites/default/files/2024-06/20240617_Onderwijsdoelen%20MO.pdf
