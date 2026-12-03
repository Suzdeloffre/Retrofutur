# Exigences de Retrofutur

Pas de cahier des charges formel : cette liste est déduite du README et du code (2 décembre 2026).
Chaque exigence `R-xx` est reliée à un scénario `A-xx` dans [ACCEPTATION.md](ACCEPTATION.md).

| ID | Exigence |
|---|---|
| R-01 | L'écran d'accueil est découpé en 3 pages sans défilement (ACCUEIL, PLANNING, TRANSPORT), que l'on fait glisser. |
| R-02 | La page ACCUEIL affiche une horloge (appui : ouvre l'horloge du téléphone), la batterie et le réseau, et des raccourcis (SMS, Discord, WhatsApp, appel, appareil photo, MP3 / Spotify). |
| R-03 | Le bloc `[ TODO ]` affiche les tâches du jour de ToDoToday lues via `content://com.example.todotoday.provider/tasks` : tâches non terminées, triées QUICK, IMPORTANT_URGENT, URGENT, IMPORTANT, OTHER, 5 au maximum. |
| R-04 | On peut cocher une tâche et en ajouter une depuis le bloc `[ TODO ]` (écriture dans le provider de ToDoToday). |
| R-05 | L'agenda affiche les échéances de ToDoToday (`?scope=deadlines`, non terminées, en retard ou dans les 7 jours) ; rien si ToDoToday est absente. |
| R-06 | Un appui sur `[ TODO ]` ouvre ToDoToday ; si elle n'est pas installée, un toast « ToDoToday n'est pas installée » s'affiche. |
| R-07 | Le panneau AGENDA regroupe les événements des 7 prochains jours par jour (`AUJOURD'HUI`, `DEMAIN`, `VEN 04/12`), journée entière en tête, événements en cours affichés aujourd'hui, passés masqués, limite de lignes, `(sans titre)`. |
| R-08 | L'agenda affiche un compte à rebours (« dans 25 min », « EN COURS ») ; les événements « journée entière » restent sur leur jour quel que soit le fuseau. |
| R-09 | L'agenda est lu en lecture seule (permission `READ_CALENDAR` demandée depuis le panneau), s'actualise quand l'agenda change ; appui sur un événement : ouvre l'agenda ; `+ AJOUTER` : crée un événement. |
| R-10 | La page TRANSPORT affiche les prochains bus Optymo (Belfort) et Ginko (Besançon, bus et tram) : arrêt, heure, « dans X min », ligne, destination ; destination Ginko raccourcie (« par … » retiré). |
| R-11 | Les horaires viennent de fichiers GTFS téléchargés une fois par jour, avec copie de la veille hors connexion ; lecture indépendante de l'ordre des fichiers de l'archive ; calendriers et jours supprimés respectés. |
| R-12 | Les arrêts de bus suivis se choisissent dans l'application (recherche sans accents ni casse) et sont mémorisés. |
| R-13 | Les trains Besançon Viotte ↔ Belfort-Ville sont listés dans les deux sens, y compris les trains qui ne font qu'y passer, seulement ceux du jour et à venir, avec compte à rebours. |
| R-14 | Le temps réel SNCF affiche le retard (« +7 min »), « à l'heure » ou « SUPPRIMÉ ». |
| R-15 | Le panneau ALERTES affiche les notifications (texte long prioritaire, messages groupés, expéditeur, exclusion de l'app et de l'interface système, filtre « Ne pas déranger »), les plus récentes d'abord ; `[ AUTORISER ]` ouvre le réglage d'accès aux notifications. |
| R-16 | Un appui sur une alerte ouvre la notification ou l'application d'origine. |
| R-17 | ⚙ ouvre le choix de l'écran d'accueil par défaut ; 🔒 verrouille l'écran (administrateur de l'appareil demandé au premier appui). |
| R-18 | Les raccourcis natifs ouvrent les bonnes applications (`[ AGENDA ]` : Samsung Calendar ; appui sur un train : SNCF Connect). |
| R-19 | Quand l'édition du jour de The Suzette Time est `non_lue` (lue via `content://com.example.thesuzettetime.provider/edition`, permission `READ_EDITION`), la page ACCUEIL affiche une petite enveloppe animée à sceau de cire, dans la rangée de l'horloge (la page garde sa hauteur, sans défilement) ; un appui ouvre The Suzette Time. Rien si l'édition est `lue` ou `absente`, si l'application est absente ou si la permission est refusée (pas de plantage). |
