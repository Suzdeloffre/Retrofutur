# Retrofutur

Application mobile écrite en **Kotlin** (Jetpack Compose) qui remplace l'écran d'accueil du téléphone par quelques éléments seulement, pour limiter la distraction.

## Fonctionnalités

L'écran est découpé en **3 pages**, sans défilement, que l'on fait glisser de gauche à droite :
`ACCUEIL` (horloge, applications, alertes), `PLANNING` (tâches et agenda), `TRANSPORT` (trains puis bus).
À côté de l'horloge : ⚙ ouvre le choix de l'écran d'accueil par défaut (pour revenir au lanceur du téléphone),
🔒 verrouille l'écran (autorisation « administrateur de l'appareil » demandée au premier appui).

- **Horloge et tâches du jour** : les tâches de mon application [ToDoToday](https://github.com/Suzdeloffre/ToDoToday), à cocher ou à ajouter directement depuis l'écran d'accueil.
- **Agenda** : les événements des 7 prochains jours de l'agenda du téléphone (Samsung Calendar, Google Agenda…), regroupés par jour (`AUJOURD'HUI`, `DEMAIN`, `VEN 04/12`).
  - Appui sur un événement : il s'ouvre dans l'application d'agenda ; `+ AJOUTER` : création d'un nouvel événement.
  - Événements sur la journée entière en tête, événements en cours affichés aujourd'hui, invitations refusées et calendriers masqués exclus.
  - Mise à jour automatique quand l'agenda change ou au retour sur l'écran d'accueil.
- Raccourcis vers les applications natives : appui sur l'**horloge** → Horloge Samsung, sur `[ AGENDA ]` → Samsung Calendar, `MP3` → Spotify.
- Notifications affichées dans un encadré (`[ AUTORISER ]` ouvre directement le réglage d'accès aux notifications).
- Icônes d'accès aux messages, aux appels, à WhatsApp et à d'autres applications.
- **Transports** : prochains trains entre Besançon Viotte et Belfort-Ville (dans les deux sens, y compris les trains
  qui ne font qu'y passer) et prochains bus Optymo à quatre arrêts, à partir des données ouvertes GTFS.

## Agenda : fonctionnement

Le panneau lit l'agenda **en lecture seule** via la base de calendriers partagée d'Android (`CalendarContract.Instances`),
celle qu'utilisent Samsung Calendar et Google Agenda : aucune donnée ne quitte le téléphone.
La permission `READ_CALENDAR` est demandée depuis le panneau (`> accès à l'agenda : [ AUTORISER ]`).

Les événements « journée entière » sont enregistrés par Android à minuit UTC : ils sont lus en UTC pour ne pas
glisser au jour précédent dans un fuseau en retard sur UTC.

```bash
./gradlew testDebugUnitTest   # tests de l'agenda et des horaires (GTFS)
./gradlew assembleDebug       # APK dans app/build/outputs/apk/debug/
```

## Transports : fonctionnement

Les horaires viennent des fichiers GTFS ouverts de la SNCF et d'Optymo (lien permanent data.gouv.fr).
Ils sont téléchargés **une fois par jour** dans le cache de l'application (la copie de la veille sert hors connexion),
puis lus dans l'ordre nécessaire quel que soit l'ordre des fichiers dans l'archive, en ne gardant en mémoire
que les trajets du jour et les arrêts affichés.

## Évolutions prévues

- Choisir les arrêts de bus depuis l'application.

## Statut

🚧 Projet personnel en cours.

---

Projet présenté sur mon portfolio : https://suzdeloffre.github.io/portfolio-BUT3/
