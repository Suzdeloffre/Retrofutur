# Retrofutur

Application mobile écrite en **Kotlin** (Jetpack Compose) qui remplace l'écran d'accueil du téléphone par quelques éléments seulement, pour limiter la distraction.

## Fonctionnalités

L'écran est découpé en **3 pages**, sans défilement, que l'on fait glisser de gauche à droite :
`ACCUEIL` (horloge, applications, alertes), `PLANNING` (tâches et agenda), `TRANSPORT` (trains puis bus).
Pour revenir au lanceur du système : **appui long** sur 🏠, puis confirmation.

- **Horloge et tâches du jour** : les tâches de mon application [ToDoToday](https://github.com/Suzdeloffre/ToDoToday), à cocher ou à ajouter directement depuis l'écran d'accueil.
- **Agenda** : les événements des 7 prochains jours de l'agenda du téléphone (Samsung Calendar, Google Agenda…), regroupés par jour (`AUJOURD'HUI`, `DEMAIN`, `VEN 04/12`).
  - Appui sur un événement : il s'ouvre dans l'application d'agenda ; `+ AJOUTER` : création d'un nouvel événement.
  - Événements sur la journée entière en tête, événements en cours affichés aujourd'hui, invitations refusées et calendriers masqués exclus.
  - Mise à jour automatique quand l'agenda change ou au retour sur l'écran d'accueil.
- Notifications affichées dans un encadré.
- Icônes d'accès aux messages, aux appels, à WhatsApp et à d'autres applications.
- Horaires de bus et de train à partir des données ouvertes de transport (SNCF, Optymo) — encore instable.

## Agenda : fonctionnement

Le panneau lit l'agenda **en lecture seule** via la base de calendriers partagée d'Android (`CalendarContract.Instances`),
celle qu'utilisent Samsung Calendar et Google Agenda : aucune donnée ne quitte le téléphone.
La permission `READ_CALENDAR` est demandée depuis le panneau (`> accès à l'agenda : [ AUTORISER ]`).

Les événements « journée entière » sont enregistrés par Android à minuit UTC : ils sont lus en UTC pour ne pas
glisser au jour précédent dans un fuseau en retard sur UTC.

```bash
./gradlew testDebugUnitTest   # tests du regroupement de l'agenda
./gradlew assembleDebug       # APK dans app/build/outputs/apk/debug/
```

## Évolutions prévues

- Stabiliser l'affichage des transports en commun.

## Statut

🚧 Projet personnel en cours.

---

Projet présenté sur mon portfolio : https://suzdeloffre.github.io/portfolio-BUT3/
