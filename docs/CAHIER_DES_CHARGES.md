# Retrofutur : cahier des charges

| | |
|---|---|
| **Projet** | Retrofutur, écran d'accueil Android |
| **Version du document** | **3.0** |
| **Date** | 30 décembre 2026 |
| **Autrice** | Suzanne Deloffre |
| **Branche de cette version** | `main` |
| **Version précédente** | 2, conservée dans la branche `version-2` |

![Maquette de la version 3 : accueil et écran de veille](maquettes/v3-laiton.png)

*Maquette, contenu inventé.*

## Ce qui change de la version 2 à la version 3

**En une phrase :** la version 2 était un tableau de bord où tout s'ajoutait ; la version 3 est un sas que l'on traverse.

| Sujet | Version 2 | Version 3 |
|---|---|---|
| **Rôle** | tout avoir sous la main | montrer l'essentiel, ne rien proposer d'autre |
| **Pages** | 3 : Accueil, Planning, Transport | 2 : Accueil, Transport |
| **Données** | ToDoToday et agenda du téléphone | **LifeQuest uniquement** |
| **Tâches** | cocher et ajouter | 5 tâches, à cocher ; l'ajout se fait dans LifeQuest |
| **Agenda** | 7 jours | la journée complète |
| **Heure** | horloge à aiguilles | heure entourée d'une jauge de la journée, avec la pie à la lanterne |
| **Notifications** | toutes les applications, « +N autres » si la place manque | messageries seulement, texte complet, **panneau qui défile avec un triangle ▼** |
| **Raccourcis** | SMS, Discord, WhatsApp, appel, photo, MP3 | appel et photo |
| **Autres applications** | aucun accès prévu | « autre chose… » : on tape le nom, rien n'est suggéré |
| **Écran de veille** | aucun | fond Laiton avec l'heure et le nom du prochain rendez-vous |
| **Style** | terminal vert et noir | Laiton : prune, crème, filets dorés, logo suki bird |

**Retiré :** ToDoToday, lecture de l'agenda du téléphone, MP3, page Planning, horloge à aiguilles, ajout de tâche et d'événement,
et les autorisations Android qui ne servent plus.

**Inchangé :** les horaires de train et de bus, l'enveloppe The Suzette Time, le respect du mode « Ne pas déranger », le verrouillage.

---

## 1. Pourquoi une version 3

La version 2 n'était plus utilisée, pour trois raisons :

1. aucun lien avec LifeQuest, qui contient maintenant toute l'organisation ;
2. des applications utiles restaient hors d'atteinte ;
3. surtout, chaque ajout lui faisait perdre son sens.

L'objectif est un usage **délibéré** du téléphone : il sert dehors et pour communiquer, puis on le repose.
Le loisir reste possible, mais il faut l'avoir décidé.

## 2. Principes

- **Rien n'entre sans que quelque chose sorte.** Un nouvel élément sur l'accueil en remplace un autre.
- **Un sas, pas une pièce.** LifeQuest sait, Retrofutur laisse passer.
- **L'utile est immédiat, le loisir se demande.** Rien n'est interdit, rien ne fait signe.
- **La page ne grandit jamais.** Quand il y a plus de contenu, il défile dans son panneau.
- **Une seule couleur vive**, le corail : ce qui se passe maintenant, ce qui vient, qui écrit.

## 3. Exigences

Chaque exigence `R-xx` est vérifiée par un ou plusieurs scénarios `A-xx` de [tests/ACCEPTATION.md](tests/ACCEPTATION.md).
Les numéros de la version 2 sont conservés ; les nouvelles exigences commencent à R-20.

### Accueil

| ID | Exigence |
|---|---|
| R-01 | L'écran d'accueil a 2 pages, ACCUEIL et TRANSPORT, que l'on fait glisser. La page ne défile pas ; seul le contenu des panneaux défile. |
| R-02 | L'accueil montre, de haut en bas : l'heure et sa jauge, les messages, la journée et les tâches côte à côte, puis Appel et Photo. |
| R-20 | La jauge entoure l'heure et se remplit pendant la journée éveillée (R-33). La lanterne de la pie marque l'instant présent. Le prochain réveil est écrit sous l'heure. Un appui ouvre l'horloge du téléphone (réveils). |
| R-15 | Le panneau « messages » affiche les notifications des SMS, de WhatsApp et de Discord, avec leur **texte complet** tel que la notification le fournit, les plus récentes d'abord, en respectant « Ne pas déranger ». |
| R-16 | Un appui sur un message ouvre la conversation, ou à défaut l'application. |
| R-21 | Un panneau garde sa taille quel que soit le nombre d'éléments. S'il y en a trop, son contenu défile et **un petit triangle ▼** signale qu'il reste quelque chose plus bas. Il disparaît une fois tout en bas. Règle commune aux messages, à la journée et aux tâches. |
| R-22 | « autre chose… » (appui, ou glissement vers le haut) ouvre un champ où taper le nom d'une application. Rien n'est affiché avant la saisie, puis 6 résultats au plus. |
| R-19 | Si l'édition du jour de The Suzette Time n'est pas lue, une petite enveloppe apparaît près de la jauge et ouvre la lettre. Rien sinon. |

### Données LifeQuest

| ID | Exigence |
|---|---|
| R-03 | Le panneau « à faire » montre au plus 5 tâches ouvertes de LifeQuest : en retard, puis du jour, puis les plus importantes. |
| R-04 | Cocher une tâche la termine dans LifeQuest. Si le serveur ne répond pas, la tâche revient avec un message : rien n'est perdu en silence. |
| R-05 | Le panneau « journée » montre tous les événements du jour de LifeQuest : passés atténués, en cours et suivant mis en évidence. |
| R-06 | Un appui sur le titre de l'un de ces panneaux ouvre LifeQuest. |
| R-23 | LifeQuest est la **seule** source des tâches et de la journée. |
| R-24 | Hors connexion, les dernières données reçues pour ce jour restent affichées avec la mention « hors ligne ». Une panne n'est jamais présentée comme une journée vide. |
| R-25 | Le téléphone est relié par un jeton d'appareil créé dans LifeQuest, par lien de jumelage ou à la main. La connexion est vérifiée avant d'être enregistrée, en https seulement. |
| R-26 | Le jeton reste dans l'espace privé de l'application : ni sauvegardé en ligne, ni écrit dans les journaux. |

### Écran de veille

| ID | Exigence |
|---|---|
| R-27 | Sur demande, Retrofutur dessine le fond de l'écran verrouillé : hublot, pie à la lanterne, puis l'heure et le nom du prochain rendez-vous, sans autre mention. |
| R-28 | L'option est coupée au départ, car elle remplace l'image actuelle. Elle ne change jamais le fond de l'écran d'accueil. Tant qu'elle est active, le fond se remet s'il a été remplacé. |
| R-29 | Un réglage permet de n'afficher que l'heure, car cet écran est visible de tous. |

### Transport

| ID | Exigence |
|---|---|
| R-10 | La page TRANSPORT affiche les prochains bus Optymo (Belfort) et Ginko (Besançon, bus et tram) : arrêt, heure, « dans X min », ligne, destination raccourcie. |
| R-11 | Les horaires viennent de fichiers GTFS téléchargés une fois par jour, avec la copie de la veille hors connexion. |
| R-12 | Les arrêts suivis se choisissent dans l'application, sans tenir compte des accents ni de la casse, et sont mémorisés. |
| R-13 | Les trains Besançon Viotte ↔ Belfort-Ville du jour sont listés dans les deux sens, avec compte à rebours. |
| R-14 | Le temps réel SNCF indique le retard, « à l'heure » ou la suppression. |
| R-18 | Un appui sur un train ouvre SNCF Connect. |
| R-30 | Les horaires restent dans cette page : jamais dans la journée, où ils se répéteraient partout. |

### Système

| ID | Exigence |
|---|---|
| R-17 | Le verrouillage et le choix de l'écran d'accueil par défaut sont dans « autre chose… ». |
| R-34 | Clins d'œil à Cowboy Bebop : « no problems » quand aucun message n'attend ; « whatever happens, happens… » quand rien n'est prévu, dans la journée et sur l'écran de veille. |
| R-35 | Le prochain réveil est le plus proche entre celui de Gargouille, même quand il sonne sur l'enceinte, et celui du téléphone. Un réveil du matin (de 4 h à midi) passe avant un réveil du soir, qui ne s'affiche que s'il est seul. |
| R-33 | La jauge commence à l'heure pleine du réveil du matin (8 h 30 donne 8 h) et finit 8 heures avant le réveil du lendemain matin ; sans réveil le lendemain, 8 heures avant l'horaire de celui de ce matin. Sans aucun réveil : de 6 h à 22 h. Si elle finit après minuit, la journée continue jusque-là. Le matin va de 4 h à midi ; le premier réveil sonné compte, pas ses répétitions. |
| R-32 | Un double appui sur le cadran ou sur un espace vide, dans les deux pages, verrouille l'écran, pour se passer du bouton du téléphone. Un appui sur un bouton, un message ou une tâche ne verrouille jamais. |
| R-31 | L'application ne demande que les autorisations dont elle se sert. |

### Exigences de la version 2 abandonnées

R-07, R-08 et R-09 (agenda du téléphone sur 7 jours) sont remplacées par R-05 et R-23.

## 4. Style

- **Couleurs** : encre prune `#1A132B`, panneaux `#241A3A`, crème `#F3E9D2`, laiton `#D9B36A`, corail `#FF9D86`.
- **Polices** : DotGothic16 pour les heures et les titres, IBM Plex Sans Condensed pour tout ce qui se lit (licences dans `licences/`).
- **Logo** : la pie à la lanterne de suki bird, sur la jauge, l'écran de veille et l'icône.
- **Panneaux** à onglet, double filet doré et rivets. Pas d'émojis.

## 5. Limites connues

- Retrofutur ne montre que ce que contient la notification : un message très long peut être coupé par l'application d'origine,
  et une photo n'est pas affichée.
- Sur Samsung, l'horloge de l'écran verrouillé est dessinée par le téléphone, par-dessus le fond.
- Le fond de veille est mis à jour en arrière-plan, à un moment choisi par Android : il peut avoir quelques minutes de retard.
- LifeQuest est joint par Tailscale : sans lui, les données affichées sont les dernières reçues.

## 6. Hors périmètre

Blocage d'applications, limite de temps, musique, ajout de tâches, notifications des autres applications,
et le pigeon messager matériel (projet à part).
