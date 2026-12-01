# Récapitulatif des évolutions (30 novembre – 1er décembre 2026)

Vue d'ensemble de tout ce qui a changé dans mes projets : Retrofutur, ToDoToday, LifeQuest, Farkle
et le portfolio. Chaque dépôt garde le détail dans son historique Git.

## Retrofutur (écran d'accueil Android)

### Disposition
- Écran découpé en **3 pages sans défilement**, que l'on fait glisser : `ACCUEIL`, `PLANNING`, `TRANSPORT`.
- Accueil : horloge, réglages ⚙ et verrouillage 🔒 à côté de l'horloge, applications rapides, médias, alertes.
- Bouton 🏠 et barre du bas supprimés (⚙ ouvre le choix de l'écran d'accueil par défaut).
- Raccourcis natifs : horloge → Horloge Samsung, `[ AGENDA ]` → Samsung Calendar, `MP3` → Spotify.

### Transports (refonte de l'architecture)
- **Plusieurs réseaux** : trains SNCF Besançon ↔ Belfort, bus Optymo (Belfort), **bus et tram Ginko (Besançon)**.
- **Filtres** par boutons icônes (🚆 TRAIN / 🚌 BELFORT / 🚋 BESANÇON) et puces par arrêt ; arrêts suivis choisis
  dans l'application (recherche, les deux sens d'un arrêt regroupés), choix mémorisés.
- Bus et tram : une ligne par départ, **arrêt - heure - dans X min - ligne → destination** (l'arrêt et le bus aux
  deux extrémités) ; les longues destinations Ginko sont raccourcies (« par … » retiré), seules les lignes entières
  sont affichées.
- Trains : **compte à rebours**, **prochain train mis en évidence**, **couleur selon la gare de départ**
  (bleu = depuis Belfort, jaune = depuis Besançon).
- **Temps réel SNCF** (flux GTFS-RT gratuit de transport.data.gouv.fr) : retard, « à l'heure », SUPPRIMÉ.
- Appui sur un train : ouvre **SNCF Connect** (le bon nom d'application ; aucun lien public ne permet d'ouvrir un
  train précis, l'application s'ouvre sur son accueil).
- Bugs corrigés : aucun train affiché (ordre des fichiers dans l'archive SNCF), bus Optymo disparus (adresse du
  fichier changée, remplacée par le lien permanent data.gouv.fr).
- Non disponible : temps réel Optymo (non publié) et Ginko (API à clé, à demander à Ginko).

### Planning
- Tâches ToDoToday à cocher / ajouter, **rafraîchies en direct** quand ToDoToday change.
- Agenda du téléphone sur 7 jours, **couleur de chaque agenda**, **compte à rebours** (« dans 25 min »),
  **échéances ToDoToday** affichées le jour dit (« ÉCHÉANCE », « EN RETARD »).

### Notifications
- Lecture **du texte complet** depuis l'accueil (`[+]` pour déplier), derniers messages des conversations.
- **Appui = ouvrir la notification** dans son application (pour répondre).
- **Mode « Ne pas déranger » respecté** : quand il est actif, seules les notifications qu'il autorise apparaissent ;
  agenda, transports et tâches restent affichés.
- Aucune application masquée.

### Corrections
- Verrouillage 🔒 réparé (mode de lancement `singleTask`), verrouillage immédiat après l'autorisation.
- Boutons qui ne faisaient rien depuis Android 11 (vérification `resolveActivity`) réparés ; icône MP3 réparée.

## ToDoToday (tâches Android)
- **Récurrence refaite** : moteur commun avec LifeQuest (jours, semaines, mois, années, « 2e mardi », dernier jour,
  calendrier fixe ou à partir de la réalisation), plus de doublons, plus de dérive des dates, sous-tâches
  décochées à chaque nouvelle occurrence.
- Bouton **Supprimer** avec confirmation (« Sauter cette fois » / « Supprimer la série » pour une tâche récurrente),
  y compris sur la petite icône corbeille.
- Base de données v3 avec migrations (plus d'effacement silencieux lors des mises à jour).
- Pour Retrofutur : liste des **échéances à 7 jours** et **notification des changements** en direct.

## LifeQuest
- Moteur de récurrence TypeScript identique à celui de ToDoToday, spécification et 25 cas de test partagés
  (`shared/recurrence/`).

## Optimisations
1. **Démarrage des transports** : les résultats du jour sont gardés en cache (quelques Ko) au lieu de relire
   les archives (jusqu'à 90 Mo d'horaires) à chaque lancement ; archives téléchargées une fois par jour.
2. **Batterie** : les horaires ne sont recalculés que lorsque la page TRANSPORT est visible et l'écran allumé ;
   l'aiguille des secondes s'arrête écran éteint ; le temps réel n'est téléchargé qu'au plus toutes les 2 minutes.
3. **Tâches toujours à jour** sur la page PLANNING (observation des changements de ToDoToday).
4. **Clé de signature personnelle** pour Retrofutur et ToDoToday, rangée hors des dépôts : les mises à jour
   s'installent sans désinstaller, depuis n'importe quel ordinateur qui a la clé.

## Tests automatisés
- Retrofutur : agenda (13), notifications (13), transports (9 + 1 sur données réelles, optionnel).
- ToDoToday : moteur de récurrence (25 cas partagés), scénarios cocher / décocher / sauter / supprimer,
  requêtes du ContentProvider.
- LifeQuest : les 25 mêmes cas de récurrence (Vitest), vérifiés dans trois fuseaux horaires.

## Portfolio
- En ligne : https://suzdeloffre.github.io/portfolio-BUT3/ (déploiement automatique à chaque push).
- Formulaire de contact relié à Formspree, CV FR / EN avec liens, polices et palette unifiées, accessibilité,
  captures de Retrofutur et Farkle (données fictives), chiffres PlazaTango retirés en attendant l'accord.
