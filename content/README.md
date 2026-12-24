# Contenu de MO Trainer

Ce dossier est la source de vérité de tout ce que l'app affiche : thèmes, fiches, questions, explications et sources.

## Fichiers

- `catalog.json` : les 11 thèmes du cours MO, les langues et `contentVersion`.
- `themes/<slug>.json` : un fichier par thème. Tous les textes y sont écrits langue par langue, côte à côte.
- `sources-allowlist.json` : les domaines acceptés comme sources.
- `schema/` : la forme exacte des fichiers. `pack.schema.json` et `manifest.schema.json` décrivent ce que lit l'app.

L'app ne lit pas ces fichiers directement. `python -m mo_content build` produit un pack par langue (`nl.json`, `fr.json`) et un `manifest.json` avec l'empreinte de chaque pack.

## Une question

```json
{
  "id": "WO-006",
  "objective": "WO1",
  "kind": "practical",
  "scope": "VL",
  "prompt": {"nl": "…", "fr": "…"},
  "options": [
    {"id": "a", "text": {"nl": "…", "fr": "…"}},
    {"id": "b", "text": {"nl": "…", "fr": "…"}},
    {"id": "c", "text": {"nl": "…", "fr": "…"}}
  ],
  "answer": "b",
  "explanation": {"nl": "…", "fr": "…"},
  "sources": [{"title": "Vlaanderen.be: Huurwaarborg", "url": "https://www.vlaanderen.be/huurwaarborg"}],
  "verifiedOn": "2026-12-24",
  "status": "verified"
}
```

- `kind` : `practical` ou `values`. Le vrai test compte 11 questions de valeurs sur 41 ; la simulation tire ses questions de valeurs parmi celles marquées `values`. Ce classement est le nôtre, pas un classement officiel.
- `scope` : `BE` pour une règle valable dans toute la Belgique, `VL` pour une règle flamande, `BRU` pour une règle propre à Bruxelles.
- `status` : `draft` (rédigé, source non contrôlée), `verified` (fait contrôlé sur la source à la date `verifiedOn`), `reviewed` (relu en plus par un relecteur). Un brouillon n'est jamais livré.
- `note` : remarque interne pour les relecteurs, jamais livrée.

## Règles de rédaction

1. Un fait, une source officielle. On n'écrit rien de mémoire : on ouvre la page, on vérifie, on note l'URL et la date.
2. Aucune question n'est reprise du test officiel. Les questions sont écrites à partir des objectifs publics du cours MO et des pages des autorités.
3. Phrases courtes, mots simples, niveau A2 à B1. Le néerlandais tutoie (`je`), le français vouvoie.
4. Trois options, rarement quatre. Une seule est juste, les autres sont plausibles et de longueur proche.
5. Une option ne renvoie jamais à une autre (« toutes les réponses », « A et B ») : l'app mélange l'ordre à l'affichage.
6. L'explication donne la règle et, quand il existe, le mot néerlandais entre parenthèses dans les autres langues.
7. Pas de montant qui change chaque année, sauf si la question porte sur ce montant. Dans ce cas, le signaler dans `note`.
8. Les sujets sensibles (questions de valeurs, intégrité physique) portent la mention « à relire par Mohamed » dans `note` et restent à `verified` tant qu'il ne les a pas relus.

## Typographie

Dans les sources, on écrit avec des espaces et des apostrophes ordinaires. En français, on met une espace avant `? ! ; :`. Le build pose lui-même les espaces insécables et les apostrophes typographiques.

## Ce que contrôle le validateur

Langues obligatoires, longueurs maximales, ponctuation, ids uniques et ordonnés, réponse présente parmi les options, options distinctes, sources en https sur un domaine autorisé, date de vérification valide et pas dans le futur, au moins 20 questions livrables par thème prêt et une question par objectif. Il alerte quand un fait a plus d'un an et quand la bonne réponse est trop souvent l'option la plus longue.

## Liens des sources

`python -m mo_content links` ouvre chaque source. Le workflow `liens.yml` le lance chaque lundi et à chaque changement du contenu. Une page disparue fait échouer le run : il faut alors retrouver la page, recontrôler le fait et mettre à jour `verifiedOn`.

## Ajouter un domaine de source

Un domaine n'entre dans `sources-allowlist.json` que s'il appartient à une autorité publique ou à un organisme qu'elle mandate. La ligne `owner` dit qui est derrière le domaine.

## Livrer une nouvelle version

1. Modifier les fichiers, lancer `python -m mo_content validate`.
2. Augmenter `contentVersion` de 1 dans `catalog.json`.
3. Pousser : le CI rejoue les contrôles et publie les packs en artefact.
