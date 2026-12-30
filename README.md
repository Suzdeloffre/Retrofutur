# Retrofutur

Écran d'accueil Android écrit en **Kotlin** (Jetpack Compose). Il montre l'essentiel et rien d'autre, pour utiliser
son téléphone de façon délibérée.

![Accueil et écran de veille de la version 3](docs/maquettes/v3-laiton.png)

*Maquette, données fictives. La pie à la lanterne est mon logo.*

## Pourquoi une version 3

La version 2 était devenue un tableau de bord : plus j'y ajoutais d'éléments, plus elle perdait son sens, et j'ai
cessé de l'utiliser. La version 3 revient à l'objectif de départ : un **sas** que l'on traverse, puis on repose le téléphone.
Le résumé des changements est en page de garde du [cahier des charges](docs/CAHIER_DES_CHARGES.md).
L'ancienne version est conservée dans la branche `version-2`.

## Fonctionnalités

- **Heure et jauge de la journée**, calée sur le réveil du matin et celui du lendemain : la lanterne de la pie marque l'instant présent ; un appui ouvre les réveils.
- **Messages** SMS, WhatsApp et Discord, en texte complet. Le panneau garde sa taille et défile ; un triangle ▼ signale la suite.
- **Journée** et **cinq tâches**, lues dans mon application LifeQuest ; une tâche se coche depuis l'accueil.
- **Appel** et **Photo**. Pour le reste, « autre chose… » : on tape le nom de l'application, rien n'est suggéré.
- **Transports**, sur une seconde page : trains Besançon ↔ Belfort en temps réel, bus Optymo et Ginko.
- **Double appui** sur le cadran ou un espace vide : verrouille l'écran, sans le bouton du téléphone.
- **Écran de veille** assorti, en option : l'heure et le nom du prochain rendez-vous.

## Relier LifeQuest

Dans LifeQuest, Réglages > Téléphone, créer un jeton d'appareil. Dans Retrofutur, « autre chose… » > Réglages, coller le
lien de jumelage, puis « Vérifier et relier ». L'adresse doit être en https. Le jeton reste dans l'espace privé de
l'application, qui est exclue des sauvegardes.

## Transports : fonctionnement

Les horaires viennent des fichiers GTFS ouverts de la SNCF, d'Optymo et de Ginko, téléchargés **une fois par jour**
(la copie de la veille sert hors connexion). Seuls les trajets du jour et les arrêts suivis sont gardés en mémoire.

## Construire et tester

```bash
scripts/tests.sh --build   # tests, APK de débogage, puis scénarios à vérifier à la main
```

Voir [docs/tests](docs/tests/README.md). Polices sous licence libre : [docs/licences](docs/licences).

## Statut

🚧 Projet personnel en cours : la version 3 est codée et testée, elle reste à éprouver au quotidien.

---

Projet présenté sur mon portfolio : https://suzdeloffre.github.io/portfolio/
